pluginManagement {
    // the co.vimagox.abanico Gradle plugin, from its sources (the samples apply it)
    includeBuild("gradle-plugin")
}

plugins {
    // Downloads the JDK of -Pabanico.java when no installed one matches.
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.9.0"
}

rootProject.name = "abanico"

include("abanico-api", "abanico-app", "abanico-test", "abanico-cli", "abanico-samples", "abanico-site")
