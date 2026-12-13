# Example components

A JavaFX component library, with a workbench that shows and checks every component in its variants with
[Abanico](https://vimagox.co/abanico/). Java 8 bytecode, for JavaFX 8 to 25.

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

`Tag` is an example: a component, its test, its variants and its look test. Replace it with your own.

## What you need

- **Gradle runs on Java 17 to 25** (the wrapper is Gradle 9).
- **The build compiles and tests with the Java of `-Pjdk`** (`gradle.properties`: 8): Java 8 must be a JDK that bundles JavaFX
  (Liberica *Full*, Zulu *FX*), installed; 11 and up get OpenJFX from Maven Central, and the JDK is downloaded when none matches.

| `-Pjdk=`   | JavaFX                     |
|------------|----------------------------|
| `8`        | the JDK's                  |
| `11`-`16`  | OpenJFX 17                 |
| `17`-`22`  | OpenJFX 21                 |
| `23` and up| OpenJFX 25                 |

## Checks

```sh
./gradlew build -Pjdk=25                # the library's tests and the workbench's (checks and look tests) on Java 25
./gradlew :workbench:abanicoCheck       # every variant builds and keeps the accessibility rules
```

CI (`.github/workflows/build.yml`) runs them on Java 8, 17, 21 and 25.
