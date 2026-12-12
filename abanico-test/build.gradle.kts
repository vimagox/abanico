plugins {
    id("abanico-java-library")
}

// published to Maven Central: see gradle/central.gradle.kts
apply(from = rootProject.file("gradle/central.gradle.kts"))

description = "Abanico checks as JUnit 4 tests: every variant builds, keeps the accessibility rules and is its approved picture."

dependencies {
    api(project(":abanico-api"))
    api(libs.junit4)
}

tasks.test {
    setForkEvery(1)
}

tasks.test {
    // the runner's fixtures are run by AbanicoRunnerTest, not on their own
    exclude("**/*Fixture*")
}
