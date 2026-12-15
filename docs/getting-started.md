# Getting started

Abanico shows your JavaFX components in their variants, checks them, and keeps the pictures a person approved. This page sets up a
**workbench**: a project where components are built and shown, before they move to your library.

There are two ways to use Abanico, and this page is the first:

- **In an app's repository**: components are built in the workbench, a person approves their pictures, and `abanicoPromote` moves them
  into your library. Follow this page.
- **In a library's repository**: the components are written in place in the library, the workbench holds only their variants, nothing
  is promoted, and pictures can be off. Follow this page for steps 1, 2 and 5, then [A library repository](workflows.md#a-library-repository).

## What you need

- **Java 8** with JavaFX in it (Liberica *Full*, Zulu *FX*), or **Java 11 to 25** with OpenJFX. Abanico's bytecode is Java 8, and it
  depends on JavaFX at compile time only: your project brings the JavaFX it runs with.
- **Gradle** 8.14 or 9 (the wrapper of your project). Gradle runs on one Java and can build for another with a
  [toolchain](https://docs.gradle.org/current/userguide/toolchains.html): Gradle 9 runs on Java 17 to 25 (9.1 or later for 25), and
  8.14 on Java 8 to 24. So on Java 8 alone, use 8.14; on Java 25 alone, 9.1 or later.

Which JavaFX goes with which Java:

| Your Java | JavaFX                                  | Monocle, for headless checks |
|-----------|-----------------------------------------|------------------------------|
| 8         | the one in the JDK (Liberica Full, Zulu FX) | `8u76-b04`               |
| 11 to 16  | OpenJFX 17                              | `jdk-12.0.1+2`               |
| 17 to 22  | OpenJFX 21                              | `17.0.10` (17 to 20), `21.0.2` (21, 22) |
| 23 and up | OpenJFX 25                              | `21.0.2`                     |

The Gradle plugin's tasks pick these for you from your toolchain. Your own code can use any Java feature your Java has: Abanico being
Java 8 bytecode limits only Abanico.

An application that uses Java modules finds Abanico's jars by these names: `co.vimagox.abanico` (the API), `co.vimagox.abanico.app`,
`co.vimagox.abanico.test` and `co.vimagox.abanico.cli` (in `module-info.java`: `requires co.vimagox.abanico.app;`).

## 1. Get Abanico

Abanico is on Maven Central, group `co.vimagox.abanico`, its Gradle plugin too. The plugin is not on the Gradle Plugin Portal, so
your `settings.gradle.kts` asks Central for it, and names its version once for every module:

```kotlin
pluginManagement {
    repositories {
        mavenCentral()          // the co.vimagox.abanico plugin
        gradlePluginPortal()
    }
    plugins {
        id("co.vimagox.abanico") version "0.2.0"
    }
}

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
    implementation("co.vimagox.abanico:abanico-app:0.2.0")
    testImplementation("co.vimagox.abanico:abanico-test:0.2.0")

    // headless JavaFX for the checks: TestFX and Monocle (the table above: 8u76-b04 on Java 8, 21.0.2 on Java 21 and up)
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

Pictures off (a library's workbench, or while you start): `@AbanicoChecks(pictures = false)` and `abanico { pictures.set(false) }`. The
checks then say that every variant builds and keeps the accessibility rules, and `abanicoCheck` ends with `pictures: off`. Check looks
in your tests with [`ResolvedLook`](checks.md#looks-without-pictures) instead.

## 5. Look at it

A main class shows the workbench's components:

```java
public final class Workbench {
    public static void main(String[] args) {
        Abanico.create()
                .title("Acme workbench")
                .brand("Acme", "/com/acme/logo.png")    // optional: your name and logo (PNG), in place of Abanico's
                .stylesheet("/com/acme/acme.css")
                .sourceRoot("src/main/java")
                .checks("src/test/abanico", "build/abanico")
                .launch(args);
    }
}
```

Run it, open the Pill, and in each variant's **Checks** tab look at its picture and **Approve** it. The approved pictures go in
`src/test/abanico`: commit them. Give the workbench `.accepted("abanico/accepted.txt")` and, once you have tried the whole
component, you **Accept** it on its page: see [Accepting components](accepting.md).

The window follows the build while it runs. A style sheet saved under `src/main/resources` shows at once. New classes show once
compiled (`./gradlew -t classes` in another terminal, or the IDE's build): the components and variants are loaded again and the
page open is made again, folded and scrolled as it was, its inputs back to their first values. Plugins and the main class are not
reloaded. It acts only on classes and sheets from the build's folders; `.liveReload(false)` turns it off.

### The Console

The **Console** link at the foot of the sidebar opens a panel under the page. It holds a copy of everything the app prints
(`System.out`, `System.err`) and logs (`java.util.logging`, where JavaFX reports its warnings), from the moment the window opens, so
what was printed before you looked is there too. Everything still prints where it did: your terminal, your IDE. In it you find:

- **What a variant prints**: when a listener fires, in which order events come, what a value was.
- **A variant that fails to build**: its card shows what it threw; the Console has the whole trace, after what was printed before it.
- **An exception in an event handler or a listener**, which JavaFX prints and then carries on.
- **A style sheet's mistakes**: a value JavaFX cannot read, a looked-up colour it cannot find. The variant only looks wrong; the
  Console says why.
- **Binding errors**, such as a `select` binding on a property that is not there.
- **The live reload**: the sheet it reloaded, the code it reloaded, or why the new classes could not be loaded.

A line printed while a variant is built, or while an event goes through its card (a click, a key, a change to one of its inputs),
starts with the variant's name, once for a run of its lines. Click the name to see only that variant's lines; **Open** goes to its
component and **All lines** brings back the rest. Lines from elsewhere (a timer, an animation, another thread) have no name. Errors
are in red.

**Copy** copies the lines shown, or the ones selected (⌘C / Ctrl+C too), **Clear** empties it and **Hide** closes it. It keeps the last
5,000 lines, and the window remembers whether it was open and how tall. `.console(false)` leaves it out: nothing is copied and the
link goes.

To show something on purpose, use an output (`ctx.handler(...)`, `ctx.output(...)`, `ctx.emit(...)`) rather than a print: it belongs to
the variant, is listed under its card in the Outputs tab, and a test can check it. A print says which variant it came from only
when Abanico can tell.

## Next

- [Workflows](workflows.md): how people and agents build components with Abanico, alone or together, and a library's repository.
- [Accepting components](accepting.md): a person tries a whole component in the workbench and accepts it.
- [Another library's variants](libraries.md), in your workbench, and publishing your own.
- [Building a component](guide.md), step by step.
- [With AI agents](agents.md): `./gradlew abanicoMcp`.
