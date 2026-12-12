plugins {
    id("abanico-java-library")
}

// published to Maven Central: see gradle/central.gradle.kts
apply(from = rootProject.file("gradle/central.gradle.kts"))

// a stable name for applications that use Java modules: the jar's root package
tasks.jar { manifest { attributes("Automatic-Module-Name" to "co.vimagox.abanico") } }

description = "Abanico API: describe a component and its variants. Depends on JavaFX only."
