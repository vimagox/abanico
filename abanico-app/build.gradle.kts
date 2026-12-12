plugins {
    id("abanico-java-library")
}

// published to Maven Central: see gradle/central.gradle.kts
apply(from = rootProject.file("gradle/central.gradle.kts"))

description = "Abanico app: the window that shows a catalog's components and every variant, side by side."

dependencies {
    api(project(":abanico-api"))
    testImplementation(libs.testfx.junit)
}

tasks.test {
    // each test class gets its own JavaFX toolkit
    setForkEvery(1)
}
