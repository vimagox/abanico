plugins {
    id("abanico-java-library")
}

description = "Abanico from a command line: list, manifest, render, check, approve, new, promote. What the Gradle plugin runs."

dependencies {
    api(project(":abanico-api"))
}

tasks.test {
    setForkEvery(1)
}
