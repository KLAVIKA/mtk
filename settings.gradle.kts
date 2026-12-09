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
        maven("https://maven.aliyun.com/repository/public/")
        mavenCentral()
        maven("https://artifactory.appodeal.com/appodeal-public/")
        maven("https://api.xposed.info/")
    }
}

rootProject.name = "TMAP-Splash-Skip"
include(":app")
