import java.util.Properties

// The co.vimagox.abanico Gradle plugin: Abanico's command line as tasks of a project. Java 8, like the rest.
plugins {
    `java-gradle-plugin`
}

group = "co.vimagox.abanico"
// the same version as Abanico's libraries: -Pversion=... on the command line, else the main build's gradle.properties
// (an included build has command-line properties of its own: the main build's are its parent's)
version = (gradle.parent?.startParameter ?: gradle.startParameter).projectProperties["version"] ?: Properties().run {
    file("../gradle.properties").inputStream().use { load(it) }
    getProperty("version")
}
description = "The co.vimagox.abanico Gradle plugin: Abanico's command line as tasks of a project."

java {
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
}

// published to Maven Central with Abanico's libraries: see ../gradle/central.gradle.kts
apply(from = file("../gradle/central.gradle.kts"))

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(listOf("-Xlint:all,-options,-processing"))
}

gradlePlugin {
    plugins {
        create("abanico") {
            id = "co.vimagox.abanico"
            implementationClass = "co.vimagox.abanico.gradle.AbanicoPlugin"
            displayName = "Abanico"
            description = "Abanico's command line as tasks: list, manifest, render, check, approve, new, promote, guide."
        }
    }
}

tasks.processResources {
    val v = project.version.toString()
    inputs.property("version", v)
    filesMatching("**/plugin.properties") { expand("version" to v) }
}

repositories {
    mavenCentral()
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
