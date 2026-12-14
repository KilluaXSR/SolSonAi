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

rootProject.name = "SolSon"

include(":app")
include(":core:model")
include(":core:ui")
include(":core:database")
include(":core:settings")
include(":core:localization")
include(":inference:api")
include(":inference:native")
include(":feature:model-manager")
include(":feature:web-search")
include(":feature:chat")
include(":feature:memory")
include(":feature:media")
include(":feature:settings")

project(":inference:api").projectDir = file("inference-api")
project(":inference:native").projectDir = file("inference-native")
project(":core:model").projectDir = file("core-model")
project(":core:ui").projectDir = file("core-ui")
project(":core:database").projectDir = file("core-database")
project(":core:settings").projectDir = file("core-settings")
project(":core:localization").projectDir = file("core-localization")
project(":feature:model-manager").projectDir = file("feature-model-manager")
project(":feature:web-search").projectDir = file("feature-web-search")
project(":feature:chat").projectDir = file("feature-chat")
project(":feature:memory").projectDir = file("feature-memory")
project(":feature:media").projectDir = file("feature-media")
project(":feature:settings").projectDir = file("feature-settings")
