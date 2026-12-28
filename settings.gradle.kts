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

rootProject.name = "OpenStrap"
include(":app", ":core", ":protocol", ":straps:heartrate", ":straps:testing", ":baselineprofile", ":bluetooth-test")
