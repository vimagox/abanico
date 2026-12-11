// Abanico's web site (vimagox.co/abanico): the landing page and the docs, rendered from site/ and docs/, and the samples' catalog.
// Not published. ./gradlew :abanico-site:site writes it to abanico-site/build/site.
plugins {
    id("abanico-java-library")
}

description = "Abanico's web site: the landing page, the docs and the samples' catalog."

dependencies {
    implementation(libs.commonmark)
    implementation(libs.commonmark.tables)
    implementation(libs.commonmark.anchors)
}

val catalog = layout.buildDirectory.dir("catalog")
val samplesExport = project(":abanico-samples").tasks.named("abanicoExport")

val site by tasks.registering(JavaExec::class) {
    group = "abanico"
    description = "Writes Abanico's web site to build/site: the landing page, the docs and the samples' catalog."
    dependsOn(samplesExport)
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("co.vimagox.abanico.site.SiteBuilder")
    val root = rootProject.layout.projectDirectory
    val out = layout.buildDirectory.dir("site")
    inputs.dir(root.dir("site"))
    inputs.dir(root.dir("docs"))
    inputs.dir(root.dir("brand"))
    outputs.dir(out)
    argumentProviders.add(CommandLineArgumentProvider {
        listOf(
            "--site", root.dir("site").asFile.path,
            "--docs", root.dir("docs").asFile.path,
            "--brand", root.dir("brand").asFile.path,
            "--catalog", project(":abanico-samples").layout.buildDirectory.dir("abanico/site").get().asFile.path,
            "--out", out.get().asFile.path,
        )
    })
}
