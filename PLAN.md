# Abanico: proposals

What may come after the roadmap in the README. These are proposals, not decisions: each says the problem, a shape for it, and what is
still open. None of them lets an agent approve a picture, and none breaks the picture flow of an app repository (approve, compare,
promote).

## 1. Approve a whole component at once

**The problem.** Approval is one variant at a time: in the Checks tab, or `abanicoApprove -Pvariant=...`. A component with twelve
variants, or a style sheet change that moves forty pictures, means forty clicks, each on its own card. People then skim, which defeats the
point of a person looking.

**A shape.**

- A **Review** view per component (a button on the component's page, beside Fan and List): every variant's approved and received
  pictures in one scrolling list, changed ones first, each with its diff and its inputs. The person scrolls through all of them, and
  **Approve all shown** at the foot approves exactly the pictures that were on screen, with one record each (same who, same time, a shared
  review id).
- The button is there only after every picture of the list has been scrolled into view, so approving all means having seen all.
- From the command line, `abanicoApprove -Pcomponent=Status/Badge` for a person who reviewed the pictures elsewhere (CI's artifacts); it
  lists what it approved. No MCP tool, as for one variant.
- A changed picture and a new one are approved the same way, but the list says which is which, and a changed one shows its diff first.

**Open.** Whether "approve all" should leave out variants with accessibility errors (proposed: yes, they fail anyway). Whether a review
record should name the commit it was made on.

## 2. Make received pictures from inside the window

**The problem.** The Checks tab shows the received picture the last test run made. To see a fresh one after a change, a person runs Gradle
(`test` or `abanicoCheck`), then comes back. Pictures taken in the window would differ from headless ones (the screen's scale, the text
rasteriser), so they cannot simply be used as the received picture.

**A shape.**

- A **Check again** button in the Checks tab and on the component's page that runs the same check in a child JVM, headless, with the
  workbench's own classpath (the running app knows it: `java.class.path` and the JVM it runs on), and refreshes the tab when it ends. The
  picture is then made the way CI makes it, and the window never takes a picture itself.
- The window runs at most one such JVM at a time, shows its progress in the Console, and can cancel it.
- An app that wants it passes the same settings as its checks (`Abanico.create().checks(...).checkWith("/acme/acme.css", 640)`), or
  Abanico reads them from the build's `abanico { }` settings written to `build/abanico/settings.json` by the Gradle plugin.

**Open.** Whether to compile first (an IDE has usually compiled already; Gradle would be slow). The child JVM needs Monocle on the
classpath: the Gradle plugin can add it to the run task, an IDE run may not have it.

## 3. Keep the pictures of one platform only

**The problem.** Pictures are kept per platform (`mac-fx21`, `linux-fx8`...), and a platform with none skips the picture checks. A team
usually wants one source of truth: the platform CI runs on. Then a picture taken on a laptop is noise: it is "new" there, forever, and the
Checks tab offers to approve it for a platform nobody keeps.

**A shape.**

- A setting naming the platforms whose pictures are kept: `abanico { picturePlatforms.set(listOf("linux-fx21")) }`,
  `@AbanicoChecks(platforms = "linux-fx21")`, `Abanico.create().checks(...).platforms("linux-fx21")`.
- On any other platform, the picture checks are skipped **quietly**: no "waiting for approval" count, one line saying "pictures: kept
  for linux-fx21 only". Build and accessibility are still checked.
- The Checks tab on another platform shows the kept platform's approved picture (for reference, labelled with its platform), and no
  Approve button.
- Approving for the kept platform from another machine means approving CI's received picture: proposal 1's command, pointed at a
  downloaded `build/abanico` folder, for a person who looked at it.

**Open.** Several kept platforms (one per JavaFX version) should be allowed; the default stays "every platform", as today.

## 4. Read a node's resolved look, in tests, without pictures

**Built**: `ResolvedLook` in `abanico-test` (see [Checks](docs/checks.md#looks-without-pictures)). Still open from the proposal: a
variant declaring its expected look (`.look(l -> l.border("#C62828"))`), checked by `AbanicoRunner` with the other checks, so a library
gets a look check per variant without writing a test for it.

## 5. A starter for a new library: a template repository first, `abanico init` later

**The problem.** Starting a component library that is built with Abanico means the same afternoon each time: two modules, a build that
compiles to Java 8 and tests on 8, 17, 21 and 25 with the right JavaFX and Monocle for each, a workbench, checks, CI, and the rules for
agents. Each library gets it a little different, and a little wrong.

**When.** After Abanico 0.1.0 is on Maven Central: the starter depends on released versions, not on a clone beside it.

**First: a template repository, `vimagox/abanico-template`** (public, like Abanico). One template, not one per JavaFX version: the
version follows the Java one, as in Abanico's own build, so separate templates would only go stale. Starting a library is then:

```
gh repo create acme-ui --template vimagox/abanico-template --private --clone
```

`--private` is the new library's repository, not the template's (which is public, for anyone to start from): most start private
and open it later; `--public` from the start works too.

It holds:

```
settings.gradle.kts            library and workbench; pluginManagement { repositories { mavenCentral() } } (the plugin is on
                               Central, not the Plugin Portal); the JDK toolchain resolver
gradle.properties              Abanico's version, -P<name>.java (8 by default), an optional JavaFX override, Gradle's caching
gradle/wrapper/                Gradle 9 (it runs on Java 17 to 25; 8.14 does not start on 25, and a toolchain cannot help with that)
buildSrc/                      Java 8 bytecode (--release 8 on 9+), JavaFX compileOnly, OpenJFX and Monocle by JDK, headless tests
library/                       the components and their tests: JavaFX only, never Abanico
workbench/                     the plugin, a VariantSet per component (naming its library), a main, and src/test: the checks
                               (@AbanicoChecks(pictures = false)) and a ResolvedLook test per component
.github/workflows/build.yml    Java 8, 17, 21 and 25; abanicoCheck
.mcp.json                      build/abanico/mcp/abanico-mcp, written by ./gradlew abanicoMcp (a setup step: until then it is missing)
AGENTS.md (and CLAUDE.md)      Abanico as a third-party library: follow ./gradlew abanicoGuide and the MCP tools, never look for or
                               change Abanico's source, report what is missing or awkward as an issue on Abanico's repository; the
                               first step renames com.example (the template renames nothing itself)
README.md, LICENSE, .gitignore, .gitattributes (LF), Dependabot for its versions
```

The template keeps itself green: its own CI, and RELEASING.md gains a step, "bump abanico-template to the new version". A library
started from it may keep its own `ABANICO-FEEDBACK.md` to dogfood Abanico; the template does not ship one.

Only the library kind: an app that *uses* the library is easy to add by hand, but an app *grown* with Abanico (pictures on, approval,
`abanicoPromote`) is a different setup, left to `init --kind app` below.

**Gradle 9, tested** (Gradle 9.9.4 running on Java 25, Abanico from its sources): Ladrillo's build, its tests on Java 8 and 25
toolchains, and the plugin's tasks (`abanicoManifest`, `abanicoCheck` with pictures off, `abanicoMcp`, `abanicoGuide`) pass, and so do
Abanico's own build and its Java 25 tests, after two changes that still build on 8.14: `McpScript` says why it is not cached
(Gradle 9's plugin validation asks), and the site's task is registered without the property delegate Gradle 10 removes. Abanico itself
stays on the 8.14 wrapper, which runs on Java 8; moving it means running Gradle on 17+ with a Java 8 toolchain.

**Later, if renaming by hand proves a chore: `abanico init`** (and `./gradlew abanicoInit`), which writes the same files with the names
filled in and never overwrites:

```
abanico init --name acme-components --package com.acme --kind library    # or --kind app
```

- `--kind library` (the default): the template's layout, pictures off, the first component with a `ResolvedLook` test of its states.
- `--kind app`: one workbench module where components are grown, **pictures on**, with `src/test/abanico` for approved pictures and the
  Checks tab wired; `abanicoPromote` points at the library module it also creates.

**Open.** Whether the template carries a first component (proposed: yes, a small one, so the build, the checks and CI are green from the
first commit). Whether it shows the brand (`Abanico.create().brand(...)`) with a placeholder logo. Kotlin build scripts only.
