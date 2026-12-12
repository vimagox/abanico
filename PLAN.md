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

## 5. A starter for a new library: `abanico init`

**The problem.** Starting a component library that is built with Abanico means the same afternoon each time: two modules, a build that
compiles to Java 8 and tests on 8, 17, 21 and 25 with the right JavaFX and Monocle for each, a workbench, checks, CI, and the rules for
agents. Each library gets it a little different, and a little wrong.

**When.** After Abanico is on Maven Central: the starter's build depends on released versions, not on a clone beside it.

**A shape.** `abanico init` (and `./gradlew abanicoInit` for a project that already has the plugin), asking or taking options:

```
abanico init --name acme-components --package com.acme --kind library    # or --kind app
```

It writes, and never overwrites:

```
settings.gradle.kts            the two modules; the Abanico plugin from Maven Central; the JDK toolchain resolver
gradle.properties              the version, -P<name>.java (8 by default), Gradle's caching
gradle/libs.versions.toml      Abanico's version, JUnit, TestFX, Monocle
buildSrc/                      one convention plugin: Java 8 bytecode (--release 8 on 9+), JavaFX compileOnly (the app brings its own),
                               OpenJFX 17/21/25 and the matching Monocle by JDK, headless tests, sources and javadoc jars
<name>/                        the library: its first component and its tests; no dependency on Abanico
<name>-workbench/              the variants (a VariantSet naming its library, registered in META-INF/services), a main that opens
                               Abanico, and the checks (@RunWith(AbanicoRunner.class))
.github/workflows/build.yml    build and test on Java 8 (a JDK with JavaFX), 17, 21 and 25; abanicoCheck; the workbench's catalog as
                               a site, kept as an artifact
AGENTS.md (and CLAUDE.md)      how the repository is laid out, the Java 8 rules, JavaFX compileOnly, "agents never approve a picture",
                               how to run the workbench and the checks
README.md, LICENSE, .gitignore, .gitattributes (LF)
```

**Library or app.** The kind decides the checks, and says why in the generated AGENTS.md:

- `--kind library` (the default): the components are written in the library, the workbench holds only variants, **pictures are off**
  (`abanico { pictures.set(false) }`, `@AbanicoChecks(pictures = false)`, the window opened without `.checks(...)`), and the first
  component comes with a `ResolvedLook` test of its states. The workbench is set up to publish as `<name>-variants`.
- `--kind app`: one workbench module where components are grown, **pictures on**, with `src/test/abanico` for approved pictures and the
  Checks tab wired; `abanicoPromote` points at the library module it also creates.

**Open.** Whether to write the first component at all (proposed: yes, a small one, so the build, the checks and CI are green from the
first commit). Whether `init` should also offer the brand (`Abanico.create().brand(...)`) with a placeholder logo. Kotlin or Groovy
build scripts (proposed: Kotlin only).
