// Every module: Java 8 bytecode whatever JDK builds it; JavaFX from the JDK on 8, from OpenJFX on 11+, never shipped
// (compileOnly: the application brings its own); tests headless, with Monocle.
plugins {
    `java-library`
}

val jdk = (findProperty("jdk") as String? ?: "21").toInt()
// OpenJFX N needs about JDK N-4: 17 runs on 11+, 21 on 17+, 25 on 23+
val openjfx = findProperty("openjfx") as String? ?: when {
    jdk >= 23 -> "25.0.5"
    jdk >= 17 -> "21.0.13"
    else -> "17.0.13"
}
// the headless Monocle that matches that JavaFX (tests only)
val monocle = when {
    jdk <= 8 -> "8u76-b04"
    jdk < 17 -> "jdk-12.0.1+2"
    jdk < 21 -> "17.0.10"
    else -> "21.0.2"
}
val platform: String = run {
    val os = System.getProperty("os.name").lowercase()
    val arm = System.getProperty("os.arch").let { it == "aarch64" || it == "arm64" }
    when {
        os.contains("win") -> "win"
        os.contains("mac") -> if (arm) "mac-aarch64" else "mac"
        else -> if (arm) "linux-aarch64" else "linux"
    }
}

java {
    toolchain { languageVersion.set(JavaLanguageVersion.of(jdk)) }
    withSourcesJar()
}

repositories {
    mavenCentral()
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

dependencies {
    if (jdk >= 9) {
        for (m in listOf("base", "graphics", "controls")) {
            "compileOnly"("org.openjfx:javafx-$m:$openjfx:$platform")
            "testImplementation"("org.openjfx:javafx-$m:$openjfx:$platform")
        }
    }
    "testImplementation"(libs.findLibrary("junit4").get())
    "testImplementation"(libs.findLibrary("testfx-core").get())
    "testRuntimeOnly"("org.testfx:openjfx-monocle:$monocle")
}

// a module that runs (the workbench) brings the JavaFX it runs with
pluginManager.withPlugin("application") {
    if (jdk >= 9) dependencies {
        for (m in listOf("base", "graphics", "controls")) "runtimeOnly"("org.openjfx:javafx-$m:$openjfx:$platform")
    }
    tasks.named<JavaExec>("run") {
        javaLauncher.set(javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(jdk)) })
    }
}

tasks {
    withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.compilerArgs.addAll(listOf("-Xlint:all", "-Xlint:-options", "-Xlint:-serial", "-Xlint:-processing", "-Xlint:-classfile"))
        if (jdk >= 9) options.release.set(8) else {
            sourceCompatibility = "1.8"
            targetCompatibility = "1.8"
        }
    }
    withType<Javadoc>().configureEach {
        options.encoding = "UTF-8"
    }
    withType<Test>().configureEach {
        // each test class gets its own JavaFX toolkit
        setForkEvery(1)
        systemProperty("java.awt.headless", "true")
        systemProperty("testfx.robot", "glass")
        systemProperty("testfx.headless", "true")
        systemProperty("prism.order", "sw")
        systemProperty("prism.text", "t2k")
        systemProperty("glass.platform", "Monocle")
        systemProperty("monocle.platform", "Headless")
    }
}
