package com.scoredeck.core.model

import com.scoredeck.core.BuildConfig

enum class ComponentKind {
    TRACKER,
    MODULE
}

/**
 * Runtime version entry for a bundled game tracker or shared ScoreDeck module.
 */
data class ComponentVersion(
    val id: String,
    val displayName: String,
    val versionName: String,
    val kind: ComponentKind
)

object ScoreDeckCoreVersion {
    const val VERSION_NAME: String = BuildConfig.MODULE_VERSION
}
