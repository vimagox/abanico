plugins {
    id("abanico-java-library")
    application
    id("co.vimagox.abanico")
}

abanico {
    stylesheets.add("/co/vimagox/abanico/samples/samples.css")
    // fails on purpose: it shows how Abanico reports a variant that throws
    except.add("Samples/Status/ProgressBar/Broken")
    title.set("Abanico samples")
    // the accessibility rules in the dark theme too, and at twice the text size
    themes.put("Dark", "/co/vimagox/abanico/samples/samples-dark.css")
    textScales.add(2.0)
}

description = "A small component library shown with Abanico: the samples the README points to."

dependencies {
    implementation(project(":abanico-app"))
    testImplementation(libs.testfx.junit)
    testImplementation(project(":abanico-test"))
}

tasks.test {
    // each test class gets its own JavaFX toolkit
    setForkEvery(1)
}

val abanicoJava = (findProperty("abanico.java") as String? ?: "8").toInt()

application {
    mainClass.set("co.vimagox.abanico.samples.SamplesApp")
}

tasks.named<JavaExec>("run") {
    workingDir = projectDir
    javaLauncher.set(javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(abanicoJava)) })
    if (abanicoJava >= 9) {
        // OpenJFX is compileOnly in the library modules: the app brings it
        val platform = run {
            val os = System.getProperty("os.name").lowercase()
            val arm = System.getProperty("os.arch").let { it == "aarch64" || it == "arm64" }
            when {
                os.contains("win") -> "win"
                os.contains("mac") -> if (arm) "mac-aarch64" else "mac"
                else -> if (arm) "linux-aarch64" else "linux"
            }
        }
        val fx = if (abanicoJava >= 23) "25.0.5" else if (abanicoJava >= 17) "21.0.13" else "17.0.13"
        classpath += configurations.detachedConfiguration(
            *listOf("base", "graphics", "controls").map { dependencies.create("org.openjfx:javafx-$it:$fx:$platform") }.toTypedArray()
        )
    }
}
