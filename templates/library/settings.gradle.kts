pluginManagement {
    repositories {
        mavenCentral()          // the co.vimagox.abanico plugin is on Maven Central, not the Plugin Portal
        gradlePluginPortal()
    }
}

plugins {
    // downloads the JDK of -Pjdk when none installed matches (not for 8: that one must bundle JavaFX, see README.md)
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "example-components"

include("library", "workbench")
