pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven {
            url = uri("https://jitpack.io")
            content { includeGroupByRegex("com\\.github\\..*") }
        }
    }
}
rootProject.name = "Android-IMT"
include(":app")

val meshtasticCoreModules = listOf(
    "ble",
    "common",
    "data",
    "database",
    "datastore",
    "di",
    "domain",
    "model",
    "network",
    "prefs",
    "repository",
    "service",
    "takserver"
)

includeBuild("../Meshtastic-Android") {
    dependencySubstitution {
        meshtasticCoreModules.forEach { substitute(module("org.meshtastic.core:$it")).using(project(":core:$it")) }
    }
}
