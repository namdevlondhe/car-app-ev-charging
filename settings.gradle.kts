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
    }
}

rootProject.name = "car-app-ev-charging"

include(":charging-core")
include(":charging-data")
include(":car-app")
include(":app-mobile")
include(":app-automotive")
