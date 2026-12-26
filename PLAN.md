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

## 5. A starter for a new library: a template first, `abanico init` later

**The problem.** Starting a component library that is built with Abanico means the same afternoon each time: two modules, a build that
compiles to Java 8 and tests on 8, 17, 21 and 25 with the right JavaFX and Monocle for each, a workbench, checks, CI, and the rules for
agents. Each library gets it a little different, and a little wrong.

**When.** The template is built (`templates/library/`, checked by CI); people get it after Abanico 0.1.0 is on Maven Central, since it
depends on released versions, not on a clone beside it.

**First: a template, in Abanico, at `templates/library/`.** One template, not one per JavaFX version: the version follows the Java
one, so separate templates would only go stale. Its source lives here so Abanico's build checks it: `templates/try.sh` makes a project
from it, publishes Abanico as it is now to Maven local under the template's version, and builds the copy with
`gradle/try-local.init.gradle.kts`; CI runs it on Java 8, 21 and 25. It names a released Abanico from Central alone, so nothing in it
changes when it is copied but `AGENTS.template.md` and `CLAUDE.template.md`, which become `AGENTS.md` and `CLAUDE.md` (stored so
they do not tell an agent working on Abanico to treat it as third-party).

```
settings.gradle.kts            library and workbench; Central for the plugin (it is not on the Plugin Portal); the toolchain resolver
gradle.properties              jdk=21 (the Java it builds and tests with; 8 must bundle JavaFX); -Popenjfx=... to choose another
gradle/libs.versions.toml      Abanico's version (the plugin's too), JUnit, TestFX: what Dependabot keeps current
gradle/wrapper/                Gradle 9 (runs on Java 17 to 25)
buildSrc/                      java8-javafx: Java 8 bytecode, JavaFX compileOnly, OpenJFX and Monocle by JDK, headless tests
library/                       Tag, an example component, and its test: JavaFX only
workbench/                     TagVariants (naming its library), the workbench's main, the checks (pictures off), TagLookTest
.github/                       CI on Java 8, 17, 21 and 25; Dependabot
.mcp.json                      the MCP server, once ./gradlew :workbench:abanicoMcp has written it
AGENTS.template.md, CLAUDE.template.md, README.md (first steps: rename, a licence, build), .gitignore, .gitattributes
```

**After 0.1.0 is on Central: how a person gets it.** A copy at each release in `vimagox/abanico-template` (public, a GitHub template;
a CI step pushes `templates/library` with the two files renamed, once Central has the version; nobody edits it by hand), so that:

```
gh repo create acme-ui --template vimagox/abanico-template --private --clone
```

`--private` is the new library's repository, not the template's (which is public, for anyone to start from): most start private
and open it later; `--public` from the start works too. Without the copy, a sparse clone of `templates/library` at the release's tag
works too (and degit), with the two files renamed by hand. Neither is in the user docs until 0.1.0 is out.

The template keeps itself green: its own CI and Dependabot in a project made from it, and on each release branch its Abanico version
is set to the release (RELEASING.md). Only the library kind: an app that *uses* the library is easy to add by hand, but an app
*grown* with Abanico (pictures on, approval, `abanicoPromote`) is a different setup, left to `init --kind app` below.

**Gradle 9, tested** (Gradle 9.9.4 running on Java 25, Abanico from its sources): Ladrillo's build, its tests on Java 8 and 25
toolchains, and the plugin's tasks (`abanicoManifest`, `abanicoCheck` with pictures off, `abanicoMcp`, `abanicoGuide`) pass, and so do
Abanico's own build and its Java 25 tests, after two changes that still build on 8.14: `McpScript` says why it is not cached
(Gradle 9's plugin validation asks), and the site's task is registered without the property delegate Gradle 10 removes. Abanico itself
stays on the 8.14 wrapper, which runs on Java 8; moving it means running Gradle on 17+ with a Java 8 toolchain.

**Later, if renaming by hand proves a chore: `abanico init`** (and `./gradlew abanicoInit`), which carries `templates/` in the CLI's jar
(as it carries `guide.md`) and writes the same files with the names and its own version filled in, never overwriting:

```
abanico init --name acme-components --package com.acme --kind library    # or --kind app
```

- `--kind library` (the default): the template's layout, pictures off, the first component with a `ResolvedLook` test of its states.
- `--kind app`: one workbench module where components are grown, **pictures on**, with `src/test/abanico` for approved pictures and the
  Checks tab wired; `abanicoPromote` points at the library module it also creates.

**Open.** Whether the template shows the brand (`Abanico.create().brand(...)`) with a placeholder logo. Kotlin build scripts only.

## 6. An app's screens in the workbench; live reload of a running app later

**The problem.** The workbench follows the build (style sheets as saved, classes once compiled), but an app built from the
components does not: a change to a screen means restarting the app and finding the screen again.

**A shape, now: screens are variants.** An app's repository has a workbench module, as in an app grown with Abanico. A screen is
given its data (plain values or a view model) and reports what the user does as outputs; it never fetches its data or navigates by
itself. Then each state of a screen (empty, loaded, an error, a long name, right to left) is a variant on sample data, with live
reload, the checks, and pictures or look tests, and a person reviews an agent's screens there as they would a component. Once right,
a screen is promoted into the app's module, and its variants stay in the workbench. Screens shared by several apps go to a library;
the others stay in their app.

**Later, only if the running app still needs it: a restart in the same JVM.** A dev-only launcher (a `runLive` task, never in the
app's build) that, when classes change, calls `stop()` on the app's `Application`, loads its classes again from the build's folders
and calls `start()` on the same stage, with the style sheets reloaded as in the workbench. A second mode rebuilds only a named root
view. It would share its reload with the workbench, and be named and documented for any JavaFX app, not for Abanico's users only;
its own repository only if people outside these projects want it.

**Open.** Whether the restart is needed at all once screens live in the workbench. The tool's name. Handing `getParameters()` and
`getHostServices()` to the new instance.

## 7. Which components no look test covers

**The problem.** A library that checks its looks without pictures (`ResolvedLook` in its workbench's tests) has no way to see which
components no such test reads: a component added without one passes every check.

**A shape.**

- `ResolvedLook` notes each node it reads (its class, and the component it belongs to when the node was made by a variant) in
  `build/abanico/looks-read.txt` while the tests run.
- `abanicoAccepted`, or a report of its own, lists the workbench's own components that the file does not name, after the tests: the gap.
- A component is matched by the classes its variants make (the node a variant returns, and its children's classes from the same
  package), so a test that builds a component without its variants still counts.

**Open.** How to match a test's node to a component when a variant wraps it in a pane of the app's. Whether the gap should fail a build
(proposed: a warning, with a setting to fail).
