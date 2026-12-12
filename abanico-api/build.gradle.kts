plugins {
    id("abanico-java-library")
}

// published to Maven Central: see gradle/central.gradle.kts
apply(from = rootProject.file("gradle/central.gradle.kts"))

description = "Abanico API: describe a component and its variants. Depends on JavaFX only."
