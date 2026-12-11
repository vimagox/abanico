plugins {
    id("abanico-java-library")
}

description = "Abanico checks as JUnit 4 tests: every variant builds, keeps the accessibility rules and is its approved picture."

dependencies {
    api(project(":abanico-api"))
    api(libs.junit4)
    // TestFX starts JavaFX when it is there (headless on Java 8 needs it); the application's tests bring it
    compileOnly(libs.testfx.core)
}

tasks.test {
    setForkEvery(1)
}

tasks.test {
    // the runner's fixtures are run by AbanicoRunnerTest, not on their own
    exclude("**/*Fixture*")
}
