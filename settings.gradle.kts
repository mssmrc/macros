pluginManagement {
    repositories {
        google {
            // So o que e do Android sai daqui; o resto vem do Maven Central.
            content {
                includeGroupByRegex("androidx.*")
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google\\.(android|testing).*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            // So o que e do Android sai daqui; o resto vem do Maven Central.
            content {
                includeGroupByRegex("androidx.*")
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google\\.(android|testing).*")
            }
        }
        mavenCentral()
    }
}

rootProject.name = "macros"
include(":nucleo", ":app")
