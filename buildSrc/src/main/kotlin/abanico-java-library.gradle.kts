// Every module: Java 8 bytecode whatever JDK builds it; JavaFX from the JDK on 8, from OpenJFX on 11+.
plugins {
    `java-library`
}

val abanicoJava = (findProperty("abanico.java") as String? ?: "8").toInt()
// OpenJFX N needs JDK N-2 or so: 17 runs on 11+, 21 on 17+, 25 on 23+.
val openjfxVersion = findProperty("abanico.openjfx") as String? ?: when {
    abanicoJava >= 23 -> "25.0.5"
    abanicoJava >= 17 -> "21.0.13"
    else -> "17.0.13"
}
// Headless Monocle matching the JavaFX in use (tests only).
val monocleVersion = when {
    abanicoJava <= 8 -> "8u76-b04"
    abanicoJava < 17 -> "jdk-12.0.1+2"
    abanicoJava < 21 -> "17.0.10"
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
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(abanicoJava))
    }
    withSourcesJar()
}

repositories {
    mavenCentral()
}

val catalog = extensions.getByType<VersionCatalogsExtension>().named("libs")

dependencies {
    if (abanicoJava >= 9) {
        // compileOnly + test: an application brings the JavaFX of its own choosing.
        for (m in listOf("base", "graphics", "controls")) {
            "compileOnly"("org.openjfx:javafx-$m:$openjfxVersion:$platform")
            "testImplementation"("org.openjfx:javafx-$m:$openjfxVersion:$platform")
        }
    }
    "testImplementation"(catalog.findLibrary("junit4").get())
    "testImplementation"(catalog.findLibrary("hamcrest").get())
    "testImplementation"(catalog.findLibrary("testfx-core").get())
    "testRuntimeOnly"("org.testfx:openjfx-monocle:$monocleVersion")
}

tasks {
    withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.compilerArgs.addAll(listOf("-Xlint:all", "-Xlint:-options", "-Xlint:-serial", "-Xlint:-processing"))
        if (abanicoJava >= 9) options.release.set(8) else {
            sourceCompatibility = "1.8"
            targetCompatibility = "1.8"
        }
    }
    withType<Javadoc>().configureEach {
        options.encoding = "UTF-8"
        (options as StandardJavadocDocletOptions).addStringOption("Xdoclint:none", "-quiet")
    }
    withType<Test>().configureEach {
        systemProperty("java.awt.headless", "true")
        systemProperty("testfx.robot", "glass")
        systemProperty("testfx.headless", "true")
        systemProperty("prism.order", "sw")
        systemProperty("prism.text", "t2k")
        systemProperty("glass.platform", "Monocle")
        systemProperty("monocle.platform", "Headless")
    }
}
