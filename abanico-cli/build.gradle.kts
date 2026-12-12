plugins {
    id("abanico-java-library")
}

// published to Maven Central: see gradle/central.gradle.kts
apply(from = rootProject.file("gradle/central.gradle.kts"))

// a stable name for applications that use Java modules: the jar's root package
tasks.jar { manifest { attributes("Automatic-Module-Name" to "co.vimagox.abanico.cli") } }

description = "Abanico from a command line: list, manifest, render, check, approve, new, promote. What the Gradle plugin runs."

dependencies {
    api(project(":abanico-api"))
}

tasks.test {
    setForkEvery(1)
}
