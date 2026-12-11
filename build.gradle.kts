// The Gradle plugin is an included build (gradle-plugin): `./gradlew build` and `check` run its tests too.
for (name in listOf("build", "check")) {
    tasks.register(name) {
        group = "verification"
        dependsOn(gradle.includedBuild("gradle-plugin").task(":$name"))
    }
}
