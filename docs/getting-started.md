# Getting started

Abanico shows your JavaFX components in their variants, checks them, and keeps the pictures a person approved. This page sets up a
**workbench**: a project where components are built and shown, before they move to your library.

Abanico is early (`0.1.0-SNAPSHOT`) and not on Maven Central yet, so for now you use it from its sources, as an included build.

## What you need

- **Java 8** with JavaFX in it (Liberica *Full*, Zulu *FX*), or **Java 11 to 25** with OpenJFX. Abanico's bytecode is Java 8, and it
  depends on JavaFX at compile time only: your project brings the JavaFX it runs with.
- **Gradle** 8 (the wrapper of your project).

## 1. Get Abanico

Clone it next to your project:

```sh
git clone https://github.com/vimagox/abanico.git
```

and include its build, and its Gradle plugin's, in your `settings.gradle.kts`:

```kotlin
pluginManagement {
    includeBuild("../abanico/gradle-plugin")    // the co.vimagox.abanico plugin
}
includeBuild("../abanico")                      // the libraries

rootProject.name = "acme-workbench"
```

## 2. Add it to your build

```kotlin
plugins {
    java
    id("co.vimagox.abanico")
}

repositories { mavenCentral() }

dependencies {
    implementation("co.vimagox.abanico:abanico-app:0.1.0-SNAPSHOT")
    testImplementation("co.vimagox.abanico:abanico-test:0.1.0-SNAPSHOT")

    // headless JavaFX for the checks: TestFX and Monocle (8u76-b04 on Java 8; 21.0.2 on Java 21)
    testRuntimeOnly("org.testfx:testfx-core:4.0.18")
    testRuntimeOnly("org.testfx:openjfx-monocle:8u76-b04")
}

tasks.test {
    systemProperty("testfx.headless", "true")
    systemProperty("glass.platform", "Monocle")
    systemProperty("monocle.platform", "Headless")
    systemProperty("prism.order", "sw")
    systemProperty("prism.text", "t2k")
}

abanico {
    stylesheets.add("/com/acme/acme.css")       // your components' style sheet, if they have one
}
```

On Java 11 and up, add OpenJFX to the dependencies too (`org.openjfx:javafx-controls`, with your platform's classifier), or use the
`org.openjfx.javafxplugin`.

## 3. Start a component

```sh
./gradlew abanicoNew -Pcomponent=Status/Pill -Ppackage=com.acme.pill
```

writes a component (`Pill.java`), its variants (`PillVariants.java`, registered in `META-INF/services`) and a test. Open
`PillVariants.java`: that is where the component's [variants](variants.md) are described.

## 4. Check it

Add one test class that checks every variant:

```java
@RunWith(AbanicoRunner.class)
@AbanicoChecks
public class AcmeChecksTest {}
```

```sh
./gradlew test            # or ./gradlew abanicoCheck
```

The first time, every picture is new: those tests are skipped, not failed, until a person approves the pictures. [Checks](checks.md) says
what is checked.

## 5. Look at it

A main class shows the workbench's components:

```java
public final class Workbench {
    public static void main(String[] args) {
        Abanico.create()
                .title("Acme workbench")
                .stylesheet("/com/acme/acme.css")
                .sourceRoot("src/main/java")
                .checks("src/test/abanico", "build/abanico")
                .launch(args);
    }
}
```

Run it, open the Pill, and in each variant's **Checks** tab look at its picture and **Approve** it. The approved pictures go in
`src/test/abanico`: commit them.

## Next

- [Workflows](workflows.md): how people and agents build components with Abanico, alone or together.
- [Building a component](guide.md), step by step.
- [With AI agents](agents.md): `./gradlew abanicoMcp`.
