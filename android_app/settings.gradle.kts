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

rootProject.name = "Vortex"
include(":app")
include(":liquid-glass-ui")
project(":liquid-glass-ui").projectDir = file("../../liquid-glass-ui-android")
