import java.io.File
import java.time.LocalDate
import java.util.Properties
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.file.StandardOpenOption
import org.gradle.api.artifacts.ProjectDependency

val versionsFile: File = rootProject.file("versions.properties")
val versionsDocFile: File = rootProject.file("VERSIONS.md")
val versioningLockFile: File = rootProject.file(".gradle/versioning.lock")

val semVerRegex = Regex("""^\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?(?:\+[0-9A-Za-z.-]+)?$""")
val tableStartMarker = "<!-- VERSIONS_TABLE_START -->"
val tableEndMarker = "<!-- VERSIONS_TABLE_END -->"

fun normalizeModuleKey(raw: String): String =
    raw.trim().removePrefix(":").removePrefix("/").replace(":", ".").replace("/", ".")

fun keyToGradlePath(key: String): String =
    ":" + key.replace(".", ":")

fun moduleCategory(gradlePath: String): String = when {
    gradlePath.startsWith(":apps:") -> "App"
    gradlePath.startsWith(":games:") -> "Tracker"
    else -> "Platform"
}

fun moduleTag(gradlePath: String, versionName: String): String = when {
    gradlePath.startsWith(":apps:") -> "${gradlePath.removePrefix(":apps:")}/v$versionName"
    gradlePath.startsWith(":games:") -> "games/${gradlePath.removePrefix(":games:")}/v$versionName"
    else -> "${gradlePath.removePrefix(":")}/v$versionName"
}

fun loadVersionsProperties(file: File): Properties {
    if (!file.exists()) {
        throw GradleException("Missing versions.properties at ${file.absolutePath}")
    }
    return Properties().apply {
        file.inputStream().use { load(it) }
    }
}

fun leafModuleProjects(): List<Project> =
    rootProject.subprojects
        .filter { it.buildFile.exists() }
        .sortedWith(
            compareBy<Project>(
                {
                    when {
                        it.path.startsWith(":apps:") -> 0
                        it.path.startsWith(":games:") -> 1
                        else -> 2
                    }
                },
                { it.path }
            )
        )

fun buildVersionsMarkdownTable(props: Properties): String {
    val sb = StringBuilder()
    sb.appendLine("| Module | Type | Version | Code | Release Tag |")
    sb.appendLine("| :--- | :--- | :--- | :--- | :--- |")
    leafModuleProjects().forEach { mod ->
        val key = normalizeModuleKey(mod.path)
        val type = moduleCategory(mod.path)
        val versionName = props.getProperty("$key.versionName")
            ?: throw GradleException("Missing '$key.versionName' in versions.properties")
        val versionCode = if (mod.path.startsWith(":apps:")) {
            props.getProperty("$key.versionCode")
                ?: throw GradleException("Missing '$key.versionCode' in versions.properties")
        } else {
            "—"
        }
        val tag = moduleTag(mod.path, versionName)
        sb.appendLine("| `${mod.path}` | $type | `$versionName` | $versionCode | `$tag` |")
    }
    return sb.toString().trimEnd()
}

fun updateVersionsDocTable(docFile: File, props: Properties) {
    val tableBlock = "$tableStartMarker\n${buildVersionsMarkdownTable(props)}\n$tableEndMarker"
    if (!docFile.exists()) {
        docFile.writeText(
            buildString {
                appendLine("# ScoreDeck Versions")
                appendLine()
                appendLine("Current versions for every app module, game tracker, and shared platform module.")
                appendLine()
                appendLine(tableBlock)
                appendLine()
                appendLine("## Version History")
            }
        )
        return
    }
    val content = docFile.readText()
    val startIdx = content.indexOf(tableStartMarker)
    val endIdx = content.indexOf(tableEndMarker)
    if (startIdx == -1 || endIdx == -1 || endIdx < startIdx) {
        throw GradleException(
            "VERSIONS.md is missing $tableStartMarker / $tableEndMarker markers."
        )
    }
    val updated = content.substring(0, startIdx) +
        tableBlock +
        content.substring(endIdx + tableEndMarker.length)
    docFile.writeText(updated)
}

fun appendHistoryEntry(
    docFile: File,
    gradlePath: String,
    versionName: String,
    versionCode: Int?,
    date: String,
    note: String
) {
    val heading = "### `$gradlePath`"
    val versionDisplay = if (versionCode != null) "`v$versionName` (code `$versionCode`)" else "`v$versionName`"
    val entryLine = "- **$date** — $versionDisplay: $note"

    val content = docFile.readText()
    val headingIdx = content.indexOf(heading)
    val updated = if (headingIdx != -1) {
        val lineEndIdx = content.indexOf('\n', headingIdx)
        if (lineEndIdx == -1) {
            "$content\n$entryLine\n"
        } else {
            content.substring(0, lineEndIdx + 1) +
                "$entryLine\n" +
                content.substring(lineEndIdx + 1)
        }
    } else {
        val trimmed = content.trimEnd()
        "$trimmed\n\n$heading\n$entryLine\n"
    }
    docFile.writeText(updated)
}

fun updatePropertyInPlace(file: File, propKey: String, newValue: String) {
    val lines = file.readLines().toMutableList()
    var replaced = false
    for (i in lines.indices) {
        val line = lines[i]
        if (!line.trimStart().startsWith("#") && line.startsWith("$propKey=")) {
            lines[i] = "$propKey=$newValue"
            replaced = true
            break
        }
    }
    if (!replaced) {
        lines.add("$propKey=$newValue")
    }
    file.writeText(lines.joinToString("\n") + "\n")
}

fun changelogTitle(gradlePath: String): String {
    val name = when (gradlePath) {
        ":apps:hub" -> "Hub"
        ":apps:flipseven" -> "Flip 7"
        ":apps:wizard" -> "Wizard"
        ":apps:template" -> "Template"
        else -> gradlePath.removePrefix(":apps:").replaceFirstChar { it.uppercase() }
    }
    return "$name changelog"
}

fun changelogIntro(gradlePath: String): String =
    "# ${changelogTitle(gradlePath)}\n\nUser-visible changes for `$gradlePath`. Updated by `bumpVersion`.\n"

fun changelogVersionHeading(versionName: String): String = "## [$versionName]"

fun isChangelogHeading(line: String, versionName: String): Boolean {
    val trimmed = line.trim()
    val heading = changelogVersionHeading(versionName)
    return trimmed == heading || trimmed.startsWith("$heading ")
}

fun appChangelogFile(mod: Project): File = mod.projectDir.resolve("CHANGELOG.md")

/** Drops the `## [version]` section. Used when a pending bump is replaced. */
fun removeChangelogVersion(file: File, versionName: String): Boolean {
    if (!file.exists()) return false
    val lines = file.readLines().toMutableList()
    val start = lines.indexOfFirst { isChangelogHeading(it, versionName) }
    if (start == -1) return false
    var end = start + 1
    while (end < lines.size && !lines[end].startsWith("## ")) end++
    lines.subList(start, end).clear()
    file.writeText(lines.joinToString("\n").replace(Regex("\n{3,}"), "\n\n").trimEnd() + "\n")
    return true
}

/** Inserts the newest app release at the top of the changelog. The note is one user-facing bullet. */
fun prependChangelogEntry(file: File, gradlePath: String, versionName: String, date: String, note: String) {
    if (!file.exists()) {
        file.writeText(changelogIntro(gradlePath).trimEnd() + "\n")
    }
    removeChangelogVersion(file, versionName)
    val lines = file.readLines().toMutableList()
    val at = lines.indexOfFirst { it.startsWith("## ") }.let { if (it == -1) lines.size else it }
    val entry = mutableListOf<String>()
    if (at > 0 && lines[at - 1].isNotBlank()) entry.add("")
    entry.addAll(listOf(changelogVersionHeading(versionName) + " - $date", "", "- $note", ""))
    lines.addAll(at, entry)
    file.writeText(lines.joinToString("\n").trimEnd() + "\n")
}

fun removeHistoryEntry(docFile: File, gradlePath: String, versionName: String): Boolean {
    if (!docFile.exists()) return false
    val lines = docFile.readLines().toMutableList()
    val headingIdx = lines.indexOfFirst { it.trim() == "### `$gradlePath`" }
    if (headingIdx == -1) return false
    var i = headingIdx + 1
    while (i < lines.size && !lines[i].startsWith("#")) {
        if (lines[i].startsWith("- ") && lines[i].contains("`v$versionName`")) {
            lines.removeAt(i)
            docFile.writeText(lines.joinToString("\n") + "\n")
            return true
        }
        i++
    }
    return false
}

// ---------------------------------------------------------------------------
// Git helpers (used by versionImpact and the bumpVersion double-bump guard)
// ---------------------------------------------------------------------------

data class GitResult(val exitCode: Int, val stdout: String)

data class VersionImpactRow(
    val mod: Project,
    val version: String,
    val status: String,
    val action: String,
    val baseline: String?,
    val details: String,
    val files: List<String>
)

fun git(vararg args: String): GitResult = try {
    val process = ProcessBuilder(listOf("git", "-c", "core.quotepath=off") + args.toList())
        .directory(rootProject.projectDir)
        .redirectError(ProcessBuilder.Redirect.DISCARD)
        .start()
    val out = process.inputStream.bufferedReader().readText()
    GitResult(process.waitFor(), out)
} catch (e: Exception) {
    GitResult(-1, "")
}

fun isGitWorkTree(): Boolean =
    git("rev-parse", "--is-inside-work-tree").let { it.exitCode == 0 && it.stdout.trim() == "true" }

/** versions.properties as committed in HEAD, or null if it is not committed yet. */
fun headVersionsProperties(): Properties? {
    val res = git("show", "HEAD:versions.properties")
    if (res.exitCode != 0) return null
    return Properties().apply { load(res.stdout.reader()) }
}

/** Last commit that changed `<key>.versionName` in versions.properties (= the module's last release baseline). */
fun lastVersionChangeCommit(key: String): String? {
    // git log -G matches added/removed line text without the diff's +/- prefix.
    val pattern = "^" + "$key.versionName=".replace(".", "\\.")
    val res = git("log", "-1", "--format=%H", "-G", pattern, "--", "versions.properties")
    return res.stdout.trim().takeIf { res.exitCode == 0 && it.isNotEmpty() }
}

fun gradleWrapperCommand(): String =
    if (System.getProperty("os.name").orEmpty().contains("windows", ignoreCase = true)) {
        ".\\gradlew.bat"
    } else {
        "./gradlew"
    }

/** Remembered pre-bump versions for modules whose bump is not visible in HEAD (new key, or untracked file). */
val pendingBaselineFile: File = rootProject.file(".gradle/pending-version-baselines.properties")

fun readPendingBaselines(): Properties {
    if (!pendingBaselineFile.exists()) return Properties()
    return Properties().apply { pendingBaselineFile.inputStream().use { load(it) } }
}

fun writePendingBaselines(props: Properties) {
    pendingBaselineFile.parentFile?.mkdirs()
    pendingBaselineFile.outputStream().use { out ->
        props.store(out, "Pre-bump versions for the uncommitted change set. Gitignored. Do not edit.")
    }
}

fun rememberUntrackedBaseline(key: String, baseName: String, baseCode: Int?, bumpedName: String) {
    val props = readPendingBaselines()
    props.setProperty("$key.baseVersionName", baseName)
    props.setProperty("$key.bumpedVersionName", bumpedName)
    if (baseCode != null) {
        props.setProperty("$key.baseVersionCode", baseCode.toString())
    } else {
        props.remove("$key.baseVersionCode")
    }
    writePendingBaselines(props)
}

fun clearUntrackedBaseline(key: String) {
    if (!pendingBaselineFile.exists()) return
    val props = readPendingBaselines()
    val removed = listOf("$key.baseVersionName", "$key.bumpedVersionName", "$key.baseVersionCode")
        .map { props.remove(it) }
        .any { it != null }
    if (removed) writePendingBaselines(props)
}

fun withVersioningLock(actionName: String, body: () -> Unit) {
    versioningLockFile.parentFile?.mkdirs()
    val timeoutSec = (project.findProperty("versionLockTimeoutSec") as String?)
        ?.toLongOrNull()
        ?.coerceAtLeast(1L)
        ?: 120L
    val deadlineMs = System.currentTimeMillis() + timeoutSec * 1000L
    FileChannel.open(
        versioningLockFile.toPath(),
        StandardOpenOption.CREATE,
        StandardOpenOption.WRITE
    ).use { channel ->
        var lock: FileLock? = null
        while (lock == null && System.currentTimeMillis() < deadlineMs) {
            lock = runCatching { channel.tryLock() }.getOrNull()
            if (lock == null) Thread.sleep(250)
        }
        if (lock == null) {
            throw GradleException(
                "$actionName timed out waiting for versioning lock (${versioningLockFile.invariantSeparatorsPath}) " +
                    "after ${timeoutSec}s. Another version task is likely running."
            )
        }
        lock.use { body() }
    }
}

/** Files changed since [commit] (committed + uncommitted + untracked) under [paths]. */
fun changedFilesSince(commit: String, paths: List<String>): Set<String> {
    if (paths.isEmpty()) return emptySet()
    val pathArgs = paths.toTypedArray()
    val tracked = git("diff", "--name-only", commit, "--", *pathArgs)
    if (tracked.exitCode != 0) {
        throw GradleException("git diff --name-only $commit failed (exit ${tracked.exitCode}) for ${paths.joinToString()}")
    }
    val untracked = git("ls-files", "--others", "--exclude-standard", "--", *pathArgs)
    if (untracked.exitCode != 0) {
        throw GradleException("git ls-files failed (exit ${untracked.exitCode}) for ${paths.joinToString()}")
    }
    return (tracked.stdout.lines() + untracked.stdout.lines())
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()
}

/** Changes that never ship inside an APK and therefore never require a version bump on their own. */
fun isNonShippingFile(path: String): Boolean =
    path.contains("/src/test/") ||
        path.contains("/src/androidTest/") ||
        path.endsWith(".md", ignoreCase = true)

/** Root build files whose changes (dependency upgrades, toolchain changes) alter every shipped artifact. */
val sharedBuildConfigFiles = listOf(
    "gradle/libs.versions.toml",
    "build.gradle.kts",
    "gradle.properties",
    "gradle/wrapper/gradle-wrapper.properties"
)

fun projectDependencyPath(dep: ProjectDependency): String? {
    // Gradle 8.11+ exposes ProjectDependency.getPath(); older versions only have getDependencyProject().
    runCatching { return ProjectDependency::class.java.getMethod("getPath").invoke(dep) as String }
    runCatching { return (dep.javaClass.getMethod("getDependencyProject").invoke(dep) as Project).path }
    return null
}

fun directProjectDependencies(p: Project): Set<Project> =
    p.configurations
        .flatMap { cfg -> cfg.dependencies.withType(ProjectDependency::class.java).toList() }
        .mapNotNull { dep -> projectDependencyPath(dep)?.let { rootProject.findProject(it) } }
        .filter { it != p }
        .toSet()

fun transitiveProjectDependencies(p: Project): Set<Project> {
    val result = linkedSetOf<Project>()
    val queue = kotlin.collections.ArrayDeque(directProjectDependencies(p).toList())
    while (queue.isNotEmpty()) {
        val next = queue.removeFirst()
        if (result.add(next)) queue.addAll(directProjectDependencies(next))
    }
    return result
}

fun Project.relativeDir(): String =
    projectDir.relativeTo(rootProject.projectDir).invariantSeparatorsPath

// Expose version lookup helpers to every subproject
val cachedProps = loadVersionsProperties(versionsFile)

val moduleVersionNameProvider: (String) -> String = { moduleRef ->
    val key = normalizeModuleKey(moduleRef)
    val value = cachedProps.getProperty("$key.versionName")?.trim()
        ?: throw GradleException(
            "Missing '$key.versionName' in versions.properties. Add it to track this module's version."
        )
    if (!semVerRegex.matches(value)) {
        throw GradleException(
            "Invalid SemVer '$value' for '$key.versionName' in versions.properties."
        )
    }
    value
}

val appVersionCodeProvider: (String) -> Int = { moduleRef ->
    val key = normalizeModuleKey(moduleRef)
    val raw = cachedProps.getProperty("$key.versionCode")?.trim()
        ?: throw GradleException(
            "Missing '$key.versionCode' in versions.properties. Add it to track this app's versionCode."
        )
    raw.toIntOrNull()?.takeIf { it > 0 }
        ?: throw GradleException(
            "Invalid versionCode '$raw' for '$key.versionCode' in versions.properties (must be > 0)."
        )
}

rootProject.extra["moduleVersionName"] = moduleVersionNameProvider
rootProject.extra["appVersionCode"] = appVersionCodeProvider

subprojects {
    if (buildFile.exists()) {
        val verName = moduleVersionNameProvider(path)
        version = verName
        extra["moduleVersionName"] = verName
        if (path.startsWith(":apps:")) {
            extra["appVersionCode"] = appVersionCodeProvider(path)
        }
    }
}

tasks.register("printVersions") {
    group = "versioning"
    description = "Prints tracked versions for all app modules, game trackers, and platform modules."
    notCompatibleWithConfigurationCache("Inspects the root project graph and reads versions.properties directly at execution time.")
    doLast {
        val props = loadVersionsProperties(versionsFile)
        val rows = leafModuleProjects().map { mod ->
            val key = normalizeModuleKey(mod.path)
            val ver = props.getProperty("$key.versionName") ?: "MISSING"
            val code = if (mod.path.startsWith(":apps:")) {
                props.getProperty("$key.versionCode") ?: "MISSING"
            } else {
                "-"
            }
            listOf(mod.path, moduleCategory(mod.path), ver, code, moduleTag(mod.path, ver))
        }
        val headers = listOf("MODULE", "TYPE", "VERSION", "CODE", "TAG")
        val widths = headers.indices.map { col ->
            maxOf(headers[col].length, rows.maxOfOrNull { it[col].length } ?: 0)
        }
        fun formatRow(cols: List<String>): String =
            cols.indices.joinToString("  ") { i -> cols[i].padEnd(widths[i]) }

        println()
        println(formatRow(headers))
        println(widths.joinToString("  ") { "-".repeat(it) })
        rows.forEach { println(formatRow(it)) }
        println()
    }
}

tasks.register("syncVersionsDoc") {
    group = "versioning"
    description = "Synchronizes the Current Versions table in VERSIONS.md from versions.properties."
    notCompatibleWithConfigurationCache("Inspects the root project graph and updates VERSIONS.md directly at execution time.")
    doLast {
        withVersioningLock("syncVersionsDoc") {
            val props = loadVersionsProperties(versionsFile)
            updateVersionsDocTable(versionsDocFile, props)
            println("Updated ${versionsDocFile.name} from ${versionsFile.name}.")
        }
    }
}

tasks.register("checkVersions") {
    group = "versioning"
    description = "Validates versions.properties coverage, SemVer syntax, VERSIONS.md alignment, and app changelogs."
    notCompatibleWithConfigurationCache("Inspects the root project graph and validates versions.properties, VERSIONS.md, and changelogs directly at execution time.")
    doLast {
        val props = loadVersionsProperties(versionsFile)
        val errors = mutableListOf<String>()
        val expectedKeys = mutableSetOf<String>()

        leafModuleProjects().forEach { mod ->
            val key = normalizeModuleKey(mod.path)
            expectedKeys.add("$key.versionName")
            val versionName = props.getProperty("$key.versionName")?.trim()
            if (versionName.isNullOrEmpty()) {
                errors.add("Missing '$key.versionName' in versions.properties for module ${mod.path}")
            } else if (!semVerRegex.matches(versionName)) {
                errors.add("Invalid SemVer '$versionName' for '$key.versionName'")
            }

            if (mod.path.startsWith(":apps:")) {
                expectedKeys.add("$key.versionCode")
                val versionCode = props.getProperty("$key.versionCode")?.trim()
                val parsed = versionCode?.toIntOrNull()
                if (parsed == null || parsed <= 0) {
                    errors.add("Invalid or missing positive integer '$key.versionCode' for app ${mod.path}")
                }
                if (!versionName.isNullOrEmpty() && semVerRegex.matches(versionName)) {
                    val changelog = appChangelogFile(mod)
                    val rel = "${mod.relativeDir()}/CHANGELOG.md"
                    if (!changelog.exists()) {
                        errors.add("Missing $rel for ${mod.path}. bumpVersion writes this changelog.")
                    } else if (changelog.readLines().none { isChangelogHeading(it, versionName) }) {
                        errors.add("$rel is missing a section for v$versionName.")
                    }
                }
            }
        }

        props.stringPropertyNames().forEach { propKey ->
            if (propKey !in expectedKeys) {
                errors.add("Orphan property '$propKey' in versions.properties (no matching module in settings.gradle.kts)")
            }
        }

        if (!versionsDocFile.exists()) {
            errors.add("Missing VERSIONS.md. Run './gradlew syncVersionsDoc' to generate it.")
        } else if (errors.isEmpty()) {
            val content = versionsDocFile.readText()
            val startIdx = content.indexOf(tableStartMarker)
            val endIdx = content.indexOf(tableEndMarker)
            if (startIdx == -1 || endIdx == -1 || endIdx < startIdx) {
                errors.add("VERSIONS.md is missing $tableStartMarker / $tableEndMarker markers.")
            } else {
                val actualTable = content
                    .substring(startIdx + tableStartMarker.length, endIdx)
                    .trim()
                    .replace("\r\n", "\n")
                val expectedTable = buildVersionsMarkdownTable(props)
                    .trim()
                    .replace("\r\n", "\n")
                if (actualTable != expectedTable) {
                    errors.add("VERSIONS.md table is out of sync with versions.properties. Run './gradlew syncVersionsDoc'.")
                }
            }
        }

        if (errors.isNotEmpty()) {
            throw GradleException(
                "Version check failed:\n" + errors.joinToString("\n") { "  - $it" }
            )
        }
        println("All ${leafModuleProjects().size} module/tracker versions are valid and in sync with VERSIONS.md.")
    }
}

tasks.register("versionImpact") {
    group = "versioning"
    description = "Reports which modules changed since their last version bump (own sources, project " +
        "dependencies, shared build config) and which ones need a bump. " +
        "Options: -Pverbose=true (list every file), -PfailOnPending=true (fail if any bump is still required)."
    notCompatibleWithConfigurationCache("Inspects the project dependency graph and runs git commands directly at execution time.")
    doLast {
        if (!isGitWorkTree()) {
            throw GradleException("versionImpact requires a git work tree (git must be on PATH).")
        }
        val verbose = (project.findProperty("verbose") as String?)?.toBoolean() == true
        val failOnPending = (project.findProperty("failOnPending") as String?)?.toBoolean() == true
        val workProps = loadVersionsProperties(versionsFile)
        val headProps = headVersionsProperties()
        val pendingBaselines = readPendingBaselines()
        val gradlew = gradleWrapperCommand()

        val impacts = leafModuleProjects().map { mod ->
            val key = normalizeModuleKey(mod.path)
            val isApp = mod.path.startsWith(":apps:")
            val workVersion = workProps.getProperty("$key.versionName")?.trim() ?: "MISSING"
            val headVersion = headProps?.getProperty("$key.versionName")?.trim()
            val baseline = if (headVersion != null) lastVersionChangeCommit(key) else null

            val pendingBump = pendingBaselines.getProperty("$key.bumpedVersionName")?.trim()
            when {
                headVersion == null && pendingBump != null && pendingBump == workVersion -> VersionImpactRow(
                    mod, workVersion, "BUMPED", "COMMIT", null,
                    "already bumped to v$workVersion in this working tree", emptyList()
                )
                headVersion != null && headVersion != workVersion -> VersionImpactRow(
                    mod, workVersion, "BUMPED", "COMMIT", baseline,
                    "already bumped v$headVersion -> v$workVersion in the working tree", emptyList()
                )
                headVersion == null || baseline == null -> VersionImpactRow(
                    mod, workVersion, "NEW", "NONE", null,
                    "no committed version baseline yet; v$workVersion is the initial version", emptyList()
                )
                else -> {
                    val releaseBaseline = baseline
                        ?: throw GradleException("Missing version baseline for ${mod.path}")
                    val own = changedFilesSince(releaseBaseline, listOf(mod.relativeDir()))
                        .filterNot { isNonShippingFile(it) }.sorted()
                    val deps = transitiveProjectDependencies(mod)
                    val depChanges = deps.associateWith { dep ->
                        changedFilesSince(releaseBaseline, listOf(dep.relativeDir())).filterNot { isNonShippingFile(it) }.sorted()
                    }.filterValues { it.isNotEmpty() }
                    val buildConfig = changedFilesSince(releaseBaseline, sharedBuildConfigFiles).sorted()
                    val shortBase = releaseBaseline.take(7)
                    when {
                        own.isNotEmpty() -> VersionImpactRow(
                            mod, workVersion, "CHANGED", "BUMP", releaseBaseline,
                            "${own.size} shipping file(s) changed since $shortBase" +
                                (if (depChanges.isNotEmpty()) "; deps changed: ${depChanges.keys.joinToString { it.path }}" else ""),
                            own + depChanges.values.flatten() + buildConfig
                        )
                        depChanges.isNotEmpty() -> VersionImpactRow(
                            mod, workVersion, "DEPENDENCY", if (isApp) "BUMP" else "REVIEW", releaseBaseline,
                            "project dependencies changed since $shortBase: ${depChanges.keys.joinToString { it.path }}",
                            depChanges.values.flatten() + buildConfig
                        )
                        buildConfig.isNotEmpty() -> VersionImpactRow(
                            mod, workVersion, "BUILD_CONFIG", if (isApp) "BUMP" else "REVIEW", releaseBaseline,
                            "shared build config changed since $shortBase: ${buildConfig.joinToString()}",
                            buildConfig
                        )
                        else -> VersionImpactRow(mod, workVersion, "CLEAN", "NONE", releaseBaseline, "no shipping changes since $shortBase", emptyList())
                    }
                }
            }
        }

        val headers = listOf("MODULE", "TYPE", "VERSION", "STATUS", "ACTION", "DETAILS")
        val rows = impacts.map { listOf(it.mod.path, moduleCategory(it.mod.path), it.version, it.status, it.action, it.details) }
        val widths = headers.indices.map { col ->
            if (col == headers.lastIndex) 0 else maxOf(headers[col].length, rows.maxOfOrNull { it[col].length } ?: 0)
        }
        fun formatRow(cols: List<String>): String =
            cols.indices.joinToString("  ") { i -> cols[i].padEnd(widths[i]) }.trimEnd()

        println()
        println("Version impact (baseline = last commit that changed each module's versionName)")
        println()
        println(formatRow(headers))
        println(widths.mapIndexed { i, w -> "-".repeat(if (i == headers.lastIndex) 7 else w) }.joinToString("  "))
        rows.forEach { println(formatRow(it)) }

        val withFiles = impacts.filter { it.files.isNotEmpty() }
        if (withFiles.isNotEmpty()) {
            println()
            println("Changed files:")
            withFiles.forEach { impact ->
                println("  ${impact.mod.path}")
                val shown = if (verbose) impact.files else impact.files.take(15)
                shown.forEach { println("    $it") }
                if (shown.size < impact.files.size) {
                    println("    ... ${impact.files.size - shown.size} more (use -Pverbose=true)")
                }
            }
        }

        val toBump = impacts.filter { it.action == "BUMP" }
        val toReview = impacts.filter { it.action == "REVIEW" }
        println()
        if (toBump.isEmpty() && toReview.isEmpty()) {
            println("No version bumps required.")
        } else {
            if (toBump.isNotEmpty()) {
                println("Bump required (choose the SemVer part per module; apps need at least patch):")
                toBump.forEach {
                    val moduleKey = normalizeModuleKey(it.mod.path).replace(".", "/")
                    println("  $gradlew bumpVersion -Pmodule=$moduleKey -Ppart=<major|minor|patch> -Pnote=\"...\"")
                }
            }
            if (toReview.isNotEmpty()) {
                println("Review (library only affected indirectly; bump only if its own behavior/API changed):")
                toReview.forEach { println("  ${it.mod.path}: ${it.details}") }
            }
        }
        val pending = impacts.filter { it.action == "COMMIT" }
        if (pending.isNotEmpty()) {
            println("Pending bumps (commit together with the change): ${pending.joinToString { "${it.mod.path} v${it.version}" }}")
        }
        println()

        if (headProps == null) {
            println("versions.properties is not in HEAD yet. Current numbers are the initial baseline; do not bump them until that baseline is committed.")
        }
        println()

        if (failOnPending && toBump.isNotEmpty()) {
            throw GradleException(
                "Version bump required for: ${toBump.joinToString { it.mod.path }}. Run bumpVersion for each module."
            )
        }
    }
}

tasks.register("bumpVersion") {
    group = "versioning"
    description = "Bumps a module or tracker version in versions.properties and logs the change in VERSIONS.md. " +
        "Usage: ./gradlew bumpVersion -Pmodule=apps.hub -Ppart=patch [-Pnote=\"...\"] [-PsetVersion=x.y.z] [-Pstack=true]"
    notCompatibleWithConfigurationCache("Inspects the project graph, runs git commands, and mutates version files directly at execution time.")
    doLast {
        withVersioningLock("bumpVersion") {
            val rawModule = (project.findProperty("module") as String?)?.trim()
                ?: throw GradleException(
                    "Missing -Pmodule=<key>. Example: ./gradlew bumpVersion -Pmodule=apps.hub -Ppart=patch -Pnote=\"Fix bug\""
                )
            val key = normalizeModuleKey(rawModule)
            val gradlePath = keyToGradlePath(key)
            val matchedProject = leafModuleProjects().firstOrNull { it.path == gradlePath }
                ?: throw GradleException(
                    "Unknown module '$rawModule' (resolved to '$gradlePath'). Available: " +
                        leafModuleProjects().joinToString(", ") { it.path }
                )

            val props = loadVersionsProperties(versionsFile)
            val workingName = props.getProperty("$key.versionName")?.trim()
                ?: throw GradleException("Missing '$key.versionName' in versions.properties")
            val isApp = matchedProject.path.startsWith(":apps:")
            val workingCode = if (isApp) props.getProperty("$key.versionCode")?.trim()?.toIntOrNull() ?: 0 else null

            // Double-bump guard: one uncommitted change set = at most one bump per module. A second call
            // recomputes from the committed version (or from the remembered pre-bump version when the key
            // is not in HEAD) and replaces the pending bump. Pass -Pstack=true to stack a second release.
            val stack = (project.findProperty("stack") as String?)?.toBoolean() == true
            val inGit = isGitWorkTree()
            val headProps = if (inGit) headVersionsProperties() else null
            val headName = headProps?.getProperty("$key.versionName")?.trim()
            val baselines = if (inGit && headName == null) readPendingBaselines() else null
            val sideBase = baselines?.getProperty("$key.baseVersionName")?.trim()
            val sideBumped = baselines?.getProperty("$key.bumpedVersionName")?.trim()
            val replacingFromHead = !stack && headName != null && headName != workingName
            val replacingFromSide = !stack && headName == null &&
                sideBase != null && sideBumped == workingName && sideBase != workingName
            val replacingPending = replacingFromHead || replacingFromSide
            val currentName = when {
                replacingFromHead -> headName!!
                replacingFromSide -> sideBase!!
                else -> workingName
            }
            val currentCode = if (!isApp) {
                null
            } else when {
                replacingFromHead -> headProps?.getProperty("$key.versionCode")?.trim()?.toIntOrNull() ?: workingCode
                replacingFromSide -> baselines?.getProperty("$key.baseVersionCode")?.trim()?.toIntOrNull() ?: workingCode
                else -> workingCode
            }
            if (replacingPending) {
                removeHistoryEntry(versionsDocFile, gradlePath, workingName)
                if (isApp) removeChangelogVersion(appChangelogFile(matchedProject), workingName)
                println("Replacing pending uncommitted bump v$currentName -> v$workingName (recomputing from v$currentName).")
            }

            val explicitVersion = (project.findProperty("setVersion") as String?)?.trim()
            val part = (project.findProperty("part") as String?)?.trim()?.lowercase()

            val nextName = when {
                !explicitVersion.isNullOrEmpty() -> {
                    if (!semVerRegex.matches(explicitVersion)) {
                        throw GradleException("Invalid SemVer in -PsetVersion=$explicitVersion")
                    }
                    explicitVersion
                }
                else -> {
                    val base = currentName.substringBefore("-").substringBefore("+")
                    val nums = base.split(".").map { it.toInt() }
                    if (nums.size != 3) {
                        throw GradleException("Cannot bump non-triple version '$currentName'")
                    }
                    when (part ?: "patch") {
                        "major" -> "${nums[0] + 1}.0.0"
                        "minor" -> "${nums[0]}.${nums[1] + 1}.0"
                        "patch" -> "${nums[0]}.${nums[1]}.${nums[2] + 1}"
                        else -> throw GradleException("Invalid -Ppart=$part (expected major, minor, or patch)")
                    }
                }
            }

            val nextCode = if (isApp) (currentCode ?: 0) + 1 else null

            updatePropertyInPlace(versionsFile, "$key.versionName", nextName)
            if (nextCode != null) {
                updatePropertyInPlace(versionsFile, "$key.versionCode", nextCode.toString())
            }

            val updatedProps = loadVersionsProperties(versionsFile)
            updateVersionsDocTable(versionsDocFile, updatedProps)

            val date = (project.findProperty("date") as String?)?.trim()?.ifEmpty { null }
                ?: LocalDate.now().toString()
            val note = (project.findProperty("note") as String?)?.trim()?.ifEmpty { null }
                ?: "Version bump from v$currentName to v$nextName"
            appendHistoryEntry(
                docFile = versionsDocFile,
                gradlePath = gradlePath,
                versionName = nextName,
                versionCode = nextCode,
                date = date,
                note = note
            )
            if (isApp) {
                prependChangelogEntry(
                    file = appChangelogFile(matchedProject),
                    gradlePath = gradlePath,
                    versionName = nextName,
                    date = date,
                    note = note
                )
            }

            if (inGit && headName == null) {
                val baseName = if (stack) workingName else currentName
                val baseCode = if (stack) workingCode else currentCode
                rememberUntrackedBaseline(key, baseName, baseCode, nextName)
            } else if (inGit) {
                clearUntrackedBaseline(key)
            }

            val codeSummary = if (nextCode != null) " (versionCode $currentCode -> $nextCode)" else ""
            val tag = moduleTag(gradlePath, nextName)
            println("Bumped $gradlePath: v$currentName -> v$nextName$codeSummary")
            if (isApp) {
                println("Updated versions.properties, VERSIONS.md, and ${matchedProject.relativeDir()}/CHANGELOG.md.")
            } else {
                println("Updated versions.properties and VERSIONS.md.")
            }
            println("Suggested git tag: git tag $tag")
        }
    }
}

// Release APKs for every installable app. `assembleRelease` on the root also builds library AARs.
val assembleAppsRelease = tasks.register("assembleAppsRelease") {
    group = "build"
    description = "Assembles the release (non-debug) APK for every :apps:* module."
}

val appReleaseTaskPaths = rootProject.subprojects
    .filter { it.path.startsWith(":apps:") && it.buildFile.exists() }
    .map { "${it.path}:assembleRelease" }

assembleAppsRelease.configure {
    dependsOn(appReleaseTaskPaths)
}
