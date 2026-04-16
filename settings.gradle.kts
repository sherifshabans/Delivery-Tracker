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
        // ▼ ADD THIS BLOCK ▼
             maven {
                 url = uri("https://api.mapbox.com/downloads/v2/releases/maven")
                 credentials {
                     username = "mapbox"

                     password = providers.gradleProperty("MAPBOX_DOWNLOADS_TOKEN")
                                        .orElse("").get()
                 }
                 authentication {
                     create<BasicAuthentication>("basic")
                 }
             }

    }
}

rootProject.name = "DeliveryTracker"
include(":app")
 