// Gradle settings, project: paperTOK (LSPosed module)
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
        // Legacy Xposed API (de.robv.android.xposed:api:82), compileOnly only.
        maven { url = uri("https://api.xposed.info/") }
    }
}

rootProject.name = "paperTOK"
include(":app")
