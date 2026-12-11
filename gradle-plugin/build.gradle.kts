// The co.vimagox.abanico Gradle plugin: Abanico's command line as tasks of a project. Java 8, like the rest.
plugins {
    `java-gradle-plugin`
}

group = "co.vimagox.abanico"
version = "0.1.0-SNAPSHOT"

java {
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
}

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
