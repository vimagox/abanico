// The workbench: every component of :library in its variants, shown and checked with Abanico, and a look test per component.
// The components live in :library; nothing moves from here.
plugins {
    id("java8-javafx")
    application
    alias(libs.plugins.abanico)
}

dependencies {
    implementation(project(":library"))
    implementation(libs.abanico.app)
    testImplementation(libs.abanico.test)
}

abanico {
    title.set("Example components")
    // no pictures: a look is checked from its resolved styles (the look tests), and by a person in the workbench
    pictures.set(false)
}

application {
    mainClass.set("com.example.workbench.Workbench")
}

tasks.named<JavaExec>("run") {
    // the Source tab reads the variants from here
    workingDir = projectDir
}
