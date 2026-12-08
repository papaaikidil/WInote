pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // Tesseract (pembaca teks Arab di perangkat) hanya ada di JitPack.
        maven {
            url = uri("https://jitpack.io")
            content {
                includeGroup("cz.adaptech.tesseract4android")
                includeGroupByRegex("com\\.github\\..*")
            }
        }
    }
}

rootProject.name = "HanaNote"
include(":app")
