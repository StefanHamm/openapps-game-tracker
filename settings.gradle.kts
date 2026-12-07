pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "ScoreDeck"

include(":core")
include(":cast")
include(":stats")
include(":sync")
include(":games:flipseven")
include(":games:wizard")
include(":games:scrabble")
include(":games:sushigo")
// Disabled: SpyNet
// include(":games:spynet")
include(":games:commander")
include(":games:kniffel")
// Disabled: Poker
// include(":games:poker")
include(":games:skyjo")
include(":games:skullking")
include(":games:sixnimmt")
include(":apps:hub")
include(":apps:flipseven")
include(":apps:wizard")
include(":apps:scrabble")
include(":apps:sushigo")
// Disabled: SpyNet
// include(":apps:spynet")
include(":apps:commander")
include(":apps:kniffel")
// Disabled: Poker
// include(":apps:poker")
include(":apps:skyjo")
include(":apps:skullking")
include(":apps:sixnimmt")
include(":apps:template")
