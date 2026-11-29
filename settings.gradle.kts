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
        // hCaptcha's Android SDK
        maven("https://jitpack.io") {
            content { includeGroupByRegex("com\\.github\\.hcaptcha.*") }
        }
    }
}

rootProject.name = "OpenCord"

include(":app")
include(":simpleast-compose")
