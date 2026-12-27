# AGENTS.md

Guidance for AI agents (and people) working on this component library.

## Layout

```
library/      the components and their tests. Depends on JavaFX alone, tests included: what applications depend on.
workbench/    each component's variants (a VariantSet, listed in META-INF/services), a main that shows them in Abanico, and
              in src/test the checks (@AbanicoChecks(pictures = false)) and a look test per component (ResolvedLook).
buildSrc/     java8-javafx: Java 8 bytecode whatever JDK builds it, JavaFX compileOnly (the app brings its own), headless tests.
```

A component is written in place in `library/`, in its final package, with its tests; its variants and its look test go in
`workbench/`, in the same package. Nothing is promoted: there are no pictures to approve.

To add one, start it with `./gradlew :workbench:abanicoNew -Pcomponent=Section/Name -Ppackage=com.example.name` (or the MCP tool
`new_component`): it writes the five files README.md lists under "A new component", each in its module, and the line in
`META-INF/services`. Then make them the component asked for: no `TODO` stays. Abanico's guide also describes repositories where a
component starts in the workbench; here, skip its step 6 and the approving of pictures, and never use `abanicoPromote` or
`promote_component`.
Its step 3 tests with Abanico's `VariantContext`: such a test goes in `workbench/`, as `library/` never sees Abanico.

If `com.example` has not been renamed yet, ask the person for the names before adding a component, or keep it if they say so.

## Build and test

```sh
./gradlew build                         # Java 21 (gradle.properties: jdk=21); -Pjdk=8 or 25 for another
./gradlew :workbench:run                # the workbench: every variant, live
./gradlew :workbench:abanicoCheck       # every variant builds and keeps the accessibility rules
./gradlew :workbench:abanicoRender -Pvariant="Status/Tag/Any text" -Pset="Text=Late,Tone=WARNING"
                                        # a variant as a picture (its path is printed): look at your work, with or without MCP
./gradlew :workbench:abanicoGuide       # how to build a component with Abanico: read it before the first one
./gradlew :workbench:abanicoMcp         # writes the MCP server .mcp.json names (once, and after Abanico's version changes)
```

## Rules

- **Abanico is a third-party library** (`co.vimagox.abanico`, from Maven Central). Follow `./gradlew :workbench:abanicoGuide` and
  use its MCP tools. Never look for, copy or change Abanico's source. What is missing or awkward in it is reported at
  https://github.com/vimagox/abanico/issues, not worked around in this repository.
- **The library depends on JavaFX alone**, even in tests: never Abanico there. Its tests check behaviour (properties, events,
  keys); looks are checked in the workbench.
- **Every state is a variant** (empty, filled, disabled, an error, a long text, right to left), named for what it shows, with a
  description that says why it is there.
- **Every look is a look test** in the workbench, read with `ResolvedLook`: the states look apart, and the colours are the ones
  meant. The default Java is enough while you work; before a release, on each JavaFX the library supports (`-Pjdk=8`, `17`, `21`,
  `25`), as CI does.
- **Accessibility findings are fixed in the component or the variant** (a label, an accessible text, a colour), not allowed away.
- **Java 8 source** in `library/` and `workbench/`, as long as the library supports Java 8: no `var`, records, text blocks,
  `List.of`, switch expressions or `String.repeat`. **JavaFX API only**: no `com.sun.*`. JavaFX stays `compileOnly`.
- A person looks at the workbench, on each JavaFX it supports, before a release, and **accepts** each component there (Accept, kept
  in `workbench/abanico/accepted.txt`): agents never decide a look is right, and never write that file. An agent may write a list of
  the components to accept (`.toAccept(name, file)`, their ids one a line) and say which are not yet accepted. The name an acceptance
  keeps is `abanico.approver` (in the person's `~/.gradle/gradle.properties`), else their system's user name; it is public with the
  file and the exported catalog.
- **The workbench a person has open follows your builds** (style sheets as saved, classes once compiled). It is for the person to
  see your change; it is not a check. What decides is `./gradlew build` and `:workbench:abanicoCheck`, each in a fresh JVM.

## First steps in a new repository

1. Rename: `com.example` to your package, `example-components` (settings.gradle.kts) to your library's name, the workbench's
   title, and `library()` in each VariantSet.
2. `./gradlew build :workbench:abanicoMcp`, then open the workbench: `./gradlew :workbench:run`.
3. Replace `Tag` with your first component, its variants and its look test; or keep it as a pattern until the first one is done.
