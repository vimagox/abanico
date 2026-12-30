# Example components

A JavaFX component library, with a workbench that shows and checks every component in its variants with
[Abanico](https://vimagox.dev/abanico/). Java 8 bytecode, for JavaFX 8 to 25.

| Module      | What it is                                                                                       |
|-------------|--------------------------------------------------------------------------------------------------|
| `library`   | the components and their tests: JavaFX only, what applications depend on                        |
| `workbench` | each component's variants, the workbench app, the Abanico checks and a look test per component   |

## Start here

This repository was made from Abanico's library template. First:

1. **Rename** `com.example`, `example-components` and the titles to your own (AGENTS.md lists them).
2. **Choose a licence** and add it as `LICENSE`.
3. **Build** it, and open the workbench:

   ```sh
   ./gradlew build
   ./gradlew :workbench:run
   ```

   The window follows the build: a saved style sheet shows at once, and new classes once compiled
   (`./gradlew -t classes` in another terminal).

4. **For an AI agent**, write its MCP server once: `./gradlew :workbench:abanicoMcp`. `.mcp.json` already names it, and
   `AGENTS.md` (read through `CLAUDE.md` too) says how to work here.

`Tag` is an example: a component, its test, its variants and its look test. Read it for your first component, then delete it.

## A new component

```sh
./gradlew :workbench:abanicoNew -Pcomponent=Status/Pill -Ppackage=com.example.pill
```

`Status/Pill` is its place in the workbench's tree. Each component has a package of its own, and the command writes its five files:

| File                                                        | What it holds                                                        |
|-------------------------------------------------------------|----------------------------------------------------------------------|
| `library/src/main/java/com/example/pill/Pill.java`          | the component: its properties, its events, its style class            |
| `library/src/main/resources/com/example/pill/pill.css`      | its style, every rule under `.pill`                                   |
| `library/src/test/java/com/example/pill/PillTest.java`      | what it does: properties, events, keys                               |
| `workbench/src/main/java/com/example/pill/PillVariants.java`| a variant for each state, with the inputs it reads and its outputs   |
| `workbench/src/test/java/com/example/pill/PillLookTest.java`| how each state looks, and that no two look the same                  |

It also lists `PillVariants` in `workbench/src/main/resources/META-INF/services/co.vimagox.abanico.VariantSet`: the workbench shows only
what is listed there. It never overwrites a file. What it writes builds and passes the checks: a text in a box, to make your own.

Then:

1. **Build it with the workbench open**: `./gradlew :workbench:run` in one terminal, `./gradlew -t classes` in another.
2. **Check it**: `./gradlew build :workbench:abanicoCheck`.
3. **Try it** in the workbench: each input, the keyboard alone, each theme, larger text. When it is right, **Accept** it on its page.

The new component only shows a text. One that people act on declares its outputs too, in its variants:

```java
pill.variantWith("Dismissible", ctx -> {
    Pill node = new Pill();
    node.textProperty().bind(ctx.text("Text", "Late"));
    node.dismissibleProperty().bind(ctx.bool("Dismissible", true));    // an input: a check box in the Inputs tab
    node.setOnDismiss(ctx.handler("dismiss"));                         // an output: each one is logged in the Outputs tab
    return node;
});
```

`abanicoPromote` is for a repository where components grow in the workbench and then move to a library. Here they are written in the
library from the start, so it is not used.

With an agent, say what the component is for, its states, what it reads and what it gives:

```text
Read AGENTS.md and the README's "A new component". Build a Pill in Status: a short word in a rounded box, in four tones (neutral,
good, warning, bad), that can be dismissed with a small close button. Its inputs are the text, the tone and whether it can be
dismissed; its output is the dismissal, which it only reports: the app takes the pill away. Run ./gradlew build :workbench:abanicoCheck and tell me what the checks say. Do not accept it:
I will look at it in the workbench.
```

More: [variants, inputs and outputs](https://vimagox.dev/abanico/docs/variants.html), [checks](https://vimagox.dev/abanico/docs/checks.html),
[a library's repository](https://vimagox.dev/abanico/docs/workflows.html#a-library-repository).

## What you need

- **Gradle runs on Java 17 to 25** (the wrapper is Gradle 9).
- **The build compiles and tests with the Java of `-Pjdk`** (`gradle.properties`: 21): Java 8 must be a JDK that bundles JavaFX
  (Liberica *Full*, Zulu *FX*), installed; 11 and up get OpenJFX from Maven Central, and the JDK is downloaded when none matches.

| `-Pjdk=`   | JavaFX                     |
|------------|----------------------------|
| `8`        | the JDK's                  |
| `11`-`16`  | OpenJFX 17                 |
| `17`-`22`  | OpenJFX 21                 |
| `23` and up| OpenJFX 25                 |

## Checks

```sh
./gradlew build                         # the library's tests and the workbench's (checks and look tests) on Java 21
./gradlew build -Pjdk=8                 # the same on Java 8: what shows a use of JavaFX that 8 does not have
./gradlew :workbench:abanicoCheck       # every variant builds and keeps the accessibility rules
```

CI (`.github/workflows/build.yml`) runs them on Java 8, 17, 21 and 25.
