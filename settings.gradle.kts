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

rootProject.name = "AsistenteMovilidad"

include(
    ":app",
    ":core-common",
    ":core-ble",
    ":core-ml",
    ":core-audio",
    ":core-data",
    ":feature-navigation",
    ":feature-sos",
    ":feature-settings",
)
