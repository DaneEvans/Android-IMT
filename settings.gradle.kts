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

includeBuild("../Meshtastic-Android") {
    dependencySubstitution {
        substitute(module("org.meshtastic.core:service")).using(project(":core:service"))
        substitute(module("org.meshtastic.core:model")).using(project(":core:model"))
        substitute(module("org.meshtastic.core:repository")).using(project(":core:repository"))
    }
}
