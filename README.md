<p>
  <img src="brand/abanico-mark.svg" alt="" height="64">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="brand/abanico-logo-reversed.svg">
    <img src="brand/abanico-logo.svg" alt="Abanico" height="64">
  </picture>
</p>

**The workbench for your JavaFX components.**<br>
**Every variant, side by side.**

A JavaFX library to develop, showcase, document and test UI components and all their variants.

[Site](https://vimagox.dev/abanico/) · [Getting started](https://vimagox.dev/abanico/docs/getting-started.html) · [Workflows](https://vimagox.dev/abanico/docs/workflows.html) · [A catalog](https://vimagox.dev/abanico/catalog/)

---

*Abanico* is Spanish for "a hand fan", and *un abanico de opciones* means "a range of options". You describe a component and its **variants**
(every state, size and intent it has), and Abanico shows them in a window: a tree of your components, and for the one open, each variant
running, with its description and its source. It runs on **Java 8 and on Java 11 to 25**, with the JavaFX each one has.

![The Badge sample in Abanico](docs/badge.png)

## Quick start

Start a component library of your own, with a workbench beside it. You need git and Java 17 to 25; the workbench runs on Java 21, and
Gradle downloads one if you have none.

```sh
git clone https://github.com/vimagox/abanico-template.git acme-ui
cd acme-ui
./gradlew :workbench:run
```

The first run downloads what it needs; then the workbench opens with an example component, `Tag`. Under its "Any text" variant, change
the text and the tone in the **Inputs** tab. Abanico comes from Maven Central: there is nothing of it to clone or build. The project's
README says what to rename to make it yours. To start with a history of your own, choose **Use this template** on
[GitHub](https://github.com/vimagox/abanico-template) and clone the repository it makes.

With an agent: in that folder, say this to your coding agent.

```text
Read AGENTS.md, then give Tag a SUCCESS tone: the component, its style, its variants, its test and its look test.
Run ./gradlew build :workbench:abanicoCheck and tell me what the checks say.
Do not accept the component: I will look at it in the workbench.
```

Other ways to start:

- **You have a project already**: [Getting started](docs/getting-started.md) adds a workbench to it.
- **You are starting a whole app**: [Cimiento](https://vimagox.dev/cimiento/) makes one with a workbench already in it.
- **You only want to look**: the samples' [catalog](https://vimagox.dev/abanico/catalog/), online.

## Status

`0.2.2`, on Maven Central. Early: the API may change before 1.0. What is here is phases 1 to 8 of the [roadmap](#roadmap). The docs are in [docs/](docs), and on [the site](https://vimagox.dev/abanico/docs/getting-started.html).

## Get it

On Maven Central, group `co.vimagox.abanico`; the Gradle plugin is there too, not on the Gradle Plugin Portal:

```kotlin
// settings.gradle.kts
pluginManagement {
    repositories { mavenCentral(); gradlePluginPortal() }
    plugins { id("co.vimagox.abanico") version "0.2.2" }
}

// build.gradle.kts
plugins { id("co.vimagox.abanico") }
repositories { mavenCentral() }
dependencies {
    implementation("co.vimagox.abanico:abanico-app:0.2.2")      // the window
    testImplementation("co.vimagox.abanico:abanico-test:0.2.2") // the checks as JUnit tests, ResolvedLook
}
```

JavaFX is not among its dependencies: your application brings its own. [Getting started](docs/getting-started.md) has the rest
(headless checks, which JavaFX for which Java).

## Two ways to use it

**(a) An app repository with a workbench.** Your application grows a component in a workbench module: you build it there in all its
variants, a person approves its pictures, and `abanicoPromote` moves it, with its tests, into your component library. The approved
pictures then guard its look. This is the way the [workflows](docs/workflows.md) describe step by step.

**(b) A library repository.** The repository *is* the component library: each component is written in place, in its final package, and
a workbench module beside it holds only the variants (and its Abanico checks). Nothing is promoted. Pictures are optional: a library that
checks each state's look in the workbench's tests (from the styles JavaFX resolved) and has a person look at the workbench live can turn
them off, and the checks are then that every variant builds and keeps the accessibility rules. Only the workbench depends on Abanico: the
library depends on JavaFX alone, even in its tests.

```kotlin
// workbench/build.gradle.kts: the variants, shown and checked; the components are in :library
plugins { id("co.vimagox.abanico") }
dependencies { implementation(project(":library")) }
abanico { pictures.set(false) }                       // abanicoCheck: builds and accessibility, "pictures: off"
```

```java
@RunWith(AbanicoRunner.class)
@AbanicoChecks(pictures = false)                      // the same checks as JUnit tests
public class WorkbenchChecksTest {}

Abanico.create().title("Acme components").sourceRoot("src/main/java").launch(args);   // no .checks(...): no pictures to approve
```

Both can mix: keep pictures for the components that are drawn rather than styled (a chart), with `pictures` on in a workbench of
their own, or `.picture(false)` on the variants that should not have one.

## A component and its variants

```java
public final class BadgeVariants implements VariantSet {
    @Override
    public void describe(Catalog catalog) {
        ComponentSpec badge = catalog.component("Status", "Badge")
                .description("A word in a pill that says how something is.");

        badge.variant("Tones", () -> new HBox(8, new Badge("ok", Tone.GOOD), new Badge("late", Tone.WARNING)))
             .description("One of each tone, side by side.");

        badge.variant("Disabled", () -> {
            Badge b = new Badge("off");
            b.setDisable(true);
            return b;
        });

        badge.variant(new BadgeLong());   // a variant that is a class of its own
    }
}
```

- A **component** has a path (its place in the tree; the last part is its name) and a description.
- A **variant** is one named intent or state of it: a factory that makes a new node each time it is shown. A short one is a lambda; a longer
  one is a class that implements `Variant`. Its Source tab shows the code that makes it: the lambda's body, or the class's `getComponent`.
- A **catalog** holds them all. Register your `VariantSet`s in `META-INF/services/co.vimagox.abanico.VariantSet` (one class name a line), and
  `Catalog.discover()` finds them.

## Inputs and outputs

A variant made with `variantWith` gets a `VariantContext`. It declares there what the component reads (its **inputs**) and what it puts out
(its **outputs**). A component whose inputs and outputs are all declared is one that can be checked, and moved to a library, on its own.

```java
button.variantWith("Clicks", ctx -> {
    Button b = new Button();
    b.textProperty().bind(ctx.text("Text", "Save"));         // an input Abanico makes
    b.disableProperty().bind(ctx.bool("Disabled", false));
    ctx.input("Default", b.defaultButtonProperty());           // a property of the node's own, as an input
    b.setOnAction(ctx.handler("action"));                      // each click, as an output
    return b;
});

slider.variantWith("Volume", ctx -> {
    Slider s = new Slider(0, 11, 5);
    ctx.input("Value", s.valueProperty(), 0, 11);              // a number in a range: a slider
    ctx.watch("value", s.valueProperty());                     // every change, as an output
    return s;
});
```

- **Inputs**: `text`, `bool`, `integer` and `number` (in a range or not), `choice` (an enum, or a list), `color`, or `input(name, property)`
  for a property the node already has (its kind is its value's). Each is a control in the card's **Inputs** tab. **Reset** puts the values
  back. **Rebuild** makes the variant again with them, for a value it reads only once.
- **Outputs**: `handler(name)` for events, `output(name)` for values (a `Consumer`), `watch(name, observable)` for changes, `emit(name, value)`.
  The **Outputs** tab logs them with the time since the variant was made, and its label counts them.
- In a test, make a variant with values of your own and read what it put out:

  ```java
  VariantContext ctx = new VariantContext(spec).preset("Text", "Delete").preset("Disabled", true);
  Button b = (Button) spec.create(ctx);
  ...
  assertEquals(1, ctx.outputs("action").size());
  ```

A class variant overrides `getComponent(VariantContext)` instead of `getComponent()`.

![A button's inputs and its clicks, in the dark app](docs/inputs-outputs.png)

## Checks

`abanico-test` checks every variant as a JUnit test of its own, headless:

```java
@RunWith(AbanicoRunner.class)
@AbanicoChecks(stylesheets = "/acme/acme.css")
public class AcmeVariantsTest {}
```

Each variant must:

1. **Build**, and take CSS and lay out at a width (640 by default).
2. **Keep the accessibility rules** (WCAG 2.2, as JavaFX can tell them): a button has a `name` (text, or an accessible text when it shows
   only a graphic); a field, combo box, slider or spinner has a `label` (a `Label` with `setLabelFor`, an accessible text, or a prompt);
   text has `contrast` 4.5:1 with what is behind it (3:1 when large). A control under 24×24 (`target-size`) is a warning. A variant that
   breaks a rule on purpose says so: `.allow("contrast")`.
3. **Be its approved picture.** The checks take a picture of it and compare it with the approved one, within a tolerance. A changed picture
   fails, with the approved, received and diff pictures named in the message. A variant that moves (an animation) has `.picture(false)`.

The rules can run again in your themes and at larger text sizes (`abanico { themes.put("Dark", "/acme/dark.css"); textScales.add(2.0) }`,
or `@AbanicoChecks(themes = ..., textScales = ...)`), where contrast fails in the dark and a label is cut short (`text-cut`, a warning).

A variant with no approved picture yet is **skipped**, not failed: a person approves it. Open Abanico with the same folders:

```java
Abanico.create().checks("src/test/abanico", "build/abanico")...
```

and the **Checks** tab of each variant shows where it stands (approved, changed, new), the approved, received and diff pictures side by
side, and the rules it breaks as it is shown now. **Approve** keeps the received picture in `src/test/abanico`, with a record next to it
(who, when, the picture's hash, the input values), for version control. Text is drawn a little differently on each system and JavaFX
version, so pictures are kept per platform (`mac-fx21`, `linux-fx8`...); on a platform with no approved pictures, the picture checks are
skipped.

Headless on Java 8 needs TestFX and Monocle on the test classpath (`org.testfx:testfx-core`, `org.testfx:openjfx-monocle`). To start a
library that already has many variants, `-Dabanico.approve=new` approves every picture that has no approval yet; a changed picture is
never approved that way.

![The Checks tab: an approved picture, and a changed one](docs/checks.png)

### Looks without pictures

With pictures off, check each state's look from the styles JavaFX resolved, in the workbench's tests. `ResolvedLook` (in `abanico-test`) applies the style sheets
to a node and reads back its border and fill colours, text colour and font, cursor, opacity and pseudo-classes. It reads the same on every
machine, and it fails when a rule stops applying (a selector that loses, a colour not found, a pseudo-class never set), which is what
changes between JavaFX versions:

```java
ResolvedLook rest = ResolvedLook.of(field, "/acme/acme.css");
assertEquals("#C62828", ResolvedLook.of(invalidField, "/acme/acme.css").border());
ResolvedLook focused = ResolvedLook.read(field).stylesheets("/acme/acme.css").states("focused").look();
ResolvedLook box = ResolvedLook.read(checkBox).part(".box").states("hover").look();   // a part of a control

Map<String, ResolvedLook> states = new LinkedHashMap<>();
states.put("rest", rest);
states.put("focused", focused);
ResolvedLook.assertLooksApart(states);                                                 // names the two that look the same
```

Colours are `#RRGGBB` (`#RRGGBBAA` when not opaque). Modena draws most borders as background fills, so `border()` is the region's border
stroke, or else the first fill drawn at its edge (`borderFrom()` says which); a gradient's colour is its last stop, and `fills()` names
every stop. It works the same on JavaFX 8 and on OpenJFX 17, 21 and 25.

## Accepting components

Checks say a variant builds, keeps the accessibility rules and looks as it did; a person says a component is *right*. Give the workbench a
file to keep acceptances in, and each component's page has **Accept**: you try every variant (light and dark, the keyboard alone, larger
text) and accept the whole component. The tree marks what is accepted, and a list (a release, a milestone) can be gone through one
component after the other:

```java
Abanico.create()
        .accepted("abanico/accepted.txt")      // one line a component: who accepted it (-Dabanico.approver, else your user name), and when; commit it
        .toAccept("1.0", "abanico/1.0.txt")    // the ids of the components to accept for 1.0, one a line
        ...
```

**Show** (under the search) picks all components, those not yet accepted, a list's, or a list's not yet accepted; the foot says how far
it is (`1.0: 12 of 27 accepted`), and each page has **Next to accept**. An acceptance keeps a fingerprint of the component's look (the
colours JavaFX resolved, the nodes' classes and states, the style sheets' content): when the look changes, the component is *changed
since accepted*, with the variants that changed, until a person accepts it again. `abanicoAccepted` reports it all, and `abanicoRequireAccepted` fails while a list is
not accepted, so a release can depend on it. Accepting is not publishing: what it holds back (a release, a promote, nothing) is your
repository's rule. No command or agent tool accepts a component. See [Accepting components](docs/accepting.md).

## From the command line and Gradle

The `co.vimagox.abanico` Gradle plugin runs Abanico's command line (`abanico-cli`) with your project's classes, headless:

```kotlin
plugins { id("co.vimagox.abanico") }

abanico {
    stylesheets.add("/acme/acme.css")
}
```

| Task                | What it does                                                                                                   |
|---------------------|----------------------------------------------------------------------------------------------------------------|
| `abanicoList`       | the components and their variants                                                                              |
| `abanicoManifest`   | the catalog as JSON (`build/abanico/manifest.json`): components, variants, inputs with kinds, choices and ranges, outputs, sources |
| `abanicoRender`     | a variant as a picture: `-Pvariant="Status/Badge/Any text" -Pset="Text=Late,Tone=WARNING" [-Pout=file.png]`    |
| `abanicoCheck`      | every variant checked, as the JUnit runner does; fails when one fails (`-Ponly=Status/Badge`). With `abanico { pictures.set(false) }`, no pictures: builds and accessibility only |
| `abanicoApprove`    | keeps a variant's received picture as approved: `-Pvariant=... [-Papprover=name]`                              |
| `abanicoAccepted`   | which components a person accepted, which changed since, which are not yet (below)                             |
| `abanicoRequireAccepted` | fails unless the components of `abanico { requireAccepted }` are accepted and unchanged: for a release to depend on |
| `abanicoNew`        | a new component's files (the component, its variants, their registration, a test): `-Pcomponent=Status/Badge -Ppackage=com.acme.badge`. In a library's own repository, set `library` and the component is written there |
| `abanicoPromote`    | moves a component that passes its checks and has its pictures approved, with its tests, from the workbench to its library; its variants stay: `-Ppackage=com.acme.badge -Pto=../acme-components [-PdryRun=true]` |
| `abanicoExport`     | the catalog as a static web site (`build/abanico/site`): every variant's picture, checks, inputs and outputs, and which components a person accepted: `[-Ptitle=name]` |
| `abanicoMcp`        | writes `build/abanico/mcp/abanico-mcp`, an MCP server for AI agents (below)                                    |
| `abanicoGuide`      | [how to build a component with Abanico](docs/guide.md), step by step                                           |

Without Gradle, `co.vimagox.abanico.cli.Main` takes the same commands (`help` lists them), with the catalog's classes on the classpath.

## With AI agents

`./gradlew abanicoMcp` writes an MCP server for your project and prints what to add to an agent's settings:

```json
{ "mcpServers": { "abanico": { "command": "/path/to/project/build/abanico/mcp/abanico-mcp" } } }
```

Its tools are the commands: `guide`, `list_variants`, `manifest`, `render_variant` (with input values; the agent sees the picture),
`check_variants` (with a picture of each change, pink where it differs), `new_component`, `promote_component`, `acceptance` (it only
reads) and `export_site`. Before each
tool that reads the project it compiles it, and it reads the classes again when they changed, so the agent sees its last edit without a
restart; a compile error is the tool's answer. There is no tool to approve a picture or accept a component, and promote cannot be forced
from it: a person approves and accepts.

## Show them

```java
public static void main(String[] args) {
    Abanico.create()
            .title("Acme components")
            .stylesheet("/acme/acme.css")      // your components' style sheet: for the variants only
            .sourceRoot("src/main/java")       // where the Source tab reads the variants' code
            .launch(args);
}
```

In the window:

- **The tree** of components, and a search that narrows it as you type (Enter opens the first match, Escape clears it, ⌘F / Ctrl+F gets
  there). The home page has your sections and the components you opened last.
- **Fan or List**: the variants side by side, as many to a row as fit, or one under the other at the full width.
- **Folding**: a card's title folds it. One icon folds every card to its title (and opens them again); the other keeps one variant open at
  a time, the others folded.
- Under each variant, the tabs **Inputs**, **Outputs**, **Source** (the code that makes the variant; **Whole file** shows the file it is in),
  **Checks** (see above),
  **Compare** (the variant side by side as it starts, in each theme, at twice the text and right to left, each made again in it with the
  inputs' values) and **Inspect** (what the pointer is over: its place in the variant, id, style classes, pseudo-classes, size). The Source button opens
  every card's source.
- **Tools** for every variant on the page: the components' **Theme**, the stage's **Width** (320 to 1024), **Text** size (to 200%),
  **RTL**, **Backdrop**, and **Outlines** around every region.
- A variant that **throws** shows what it threw, in its card and in the Console.
- **Console**: what the app prints and logs, without leaving it (see [The Console](#the-console)).
- **Light and dark** for the app (your variants keep their own look).
- It remembers the component open, the recent ones, the toggles, the window's place and size, and for each component which variants
  are folded and how far it is scrolled. It saves them as they change, so a reload of the code, or a window stopped without closing,
  comes back where you were.

Each variant runs on its own stage: a node with the style class `root` and **only your style sheets**. Your `.root` colours apply to it, and
nothing of Abanico's look reaches it. To put Abanico in a window of your own, `Abanico.create()...show(stage)` or `.window()`.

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

### Themes of your components

```java
Abanico.create().stylesheet("/acme/acme.css").theme("Dark", "/acme/acme-dark.css")
```

The Theme tool lists "Default" (your sheets alone) and each theme (its sheets added after yours).

### Plugins

Everything in the toolbar and the Compare and Inspect tabs is a plugin, and yours can do the same: a tool for the toolbar, a change to every variant's
stage, a panel under every variant.

```java
public final class Zoom implements Plugin {
    private PluginHost host;
    private String zoom;

    public String name() { return "Zoom"; }

    public void init(PluginHost host) {                    // once: read what was chosen last time
        this.host = host;
        zoom = host.get("zoom", "100%");
    }

    public Node toolbar(PluginHost host) {
        return Tool.choice("Zoom", Arrays.asList("100%", "200%"), zoom, picked -> {
            zoom = picked;
            host.put("zoom", picked);
            host.refresh();                                // apply() again to every variant
        });
    }

    public void apply(VariantStage stage) {                // set what you change, also back
        double scale = zoom.equals("200%") ? 2 : 1;
        if (stage.node() != null) { stage.node().setScaleX(scale); stage.node().setScaleY(scale); }
    }

    public Node panel(VariantStage stage) { return null; } // or a node: a tab named name() under each variant
}
```

`Abanico.create().plugin(new Zoom())`, or list it in `META-INF/services/co.vimagox.abanico.app.Plugin`. A `VariantStage` gives the
variant, its context (inputs and outputs), its node, the stage, a part of the stage's inline style of your own (`style(key, css)`) and a
layer above the variant to draw on (`overlay()`). `builtInPlugins(false)` leaves Abanico's out.

### Another library's variants

A library can publish its variants (a `<name>-variants` jar whose `VariantSet`s name their library: in the library's own workbench they are
its own, and checked), and a workbench that depends on it shows them, found by the `ServiceLoader` as its own are, in a group of the library's name after its own components: to look at and to try
next to yours. The checks, `export` and `promote` leave them alone: they are the library's to check. Their Source tab reads the library's
sources jar when it is on the classpath or beside the jar, and says so plainly when it is not. `Abanico.create().showLibraries(false)` hides
them. See [Sharing a library's variants](docs/libraries.md).

### Your brand, and your look

Put your own name and logo where Abanico's is (the sidebar's top left and the home page); a small "Built with Abanico", with the fan, stays at
the end of the sidebar's tree:

```java
Abanico.create().brand("Acme", "/acme/acme-logo.png", "/acme/acme-logo-reversed.png")   // the second for the dark app; optional
```

The logo is your file, shown as it is: a PNG (or JPEG, GIF), from the classpath, a URL or a path. JavaFX does not read SVG, and Abanico
adds no dependency to read it: export the PNG at twice the height it is shown at (52 pixels in the sidebar, 88 on the home page). With
no logo (`brand("Acme", null)`) the name is shown in text.

Abanico's colours are looked-up colours on `.abanico` (and `.abanico.dark`), and its faces are three classes. Override them in a sheet of
your own; none of it reaches the variants:

```java
Abanico.create().appStylesheet("/acme/abanico-acme.css")
```

```css
.abanico { -abanico-link: #0B5CAD; -abanico-selected: #DCE8F5; -abanico-ground: #F4F6F8; }   /* the accent, the chosen row, the ground */
.abanico.dark { -abanico-link: #7FB2E5; }
.abanico-font-display { -fx-font-family: "Acme Sans"; }                                      /* headings */
.abanico-font-text { -fx-font-family: "Acme Text"; }
.abanico-font-mono { -fx-font-family: "Acme Mono"; }
```

A font that is not installed must be loaded first (`Font.loadFont`).

## Building Abanico

The bytecode is Java 8 whichever JDK builds it (`--release 8` on 9+). `-Pabanico.java` picks the JDK the build compiles, tests and runs with:

| `-Pabanico.java=` | JDK                                                          | JavaFX        |
|-------------------|--------------------------------------------------------------|---------------|
| `8` (default)     | a JDK 8 that bundles JavaFX: Liberica *Full*, Zulu *FX*      | the JDK's     |
| `11` to `16`      | any                                                          | OpenJFX 17    |
| `17` to `22`      | any                                                          | OpenJFX 21    |
| `23` and up       | any                                                          | OpenJFX 25    |

Abanico depends on JavaFX at compile time only: your application brings the JavaFX it runs with.

## Modules

| Module            | What it is                                                                         |
|-------------------|------------------------------------------------------------------------------------|
| `abanico-api`     | `Catalog`, `ComponentSpec`, `VariantSpec`, `Variant`, `VariantSet`, `VariantContext` (inputs and outputs); `check`: pictures, approvals, accessibility rules. JavaFX only. |
| `abanico-app`     | The window: `Abanico` to start it, `AbanicoWindow` to drive it, `Plugin` to add to it, and the plugins it has. |
| `abanico-test`    | The checks as JUnit 4 tests: `AbanicoRunner` and `@AbanicoChecks`; `ResolvedLook`, a node's look as JavaFX resolved it. |
| `abanico-cli`     | The command line (list, manifest, render, check, approve, accepted, new, promote, export, guide) and the MCP server. |
| `gradle-plugin`   | The `co.vimagox.abanico` Gradle plugin: the command line as tasks.                 |
| `abanico-samples` | A small component library shown with Abanico.                                      |
| `abanico-site`    | Abanico's web site, from `site/` and `docs/`: `./gradlew :abanico-site:site`. Not published. |

Sibling libraries, also on Maven Central: [Ladrillo](https://vimagox.dev/ladrillo/), JavaFX components built and checked with Abanico;
[Huella](https://vimagox.dev/huella/), which records what a person does in a JavaFX app as readable steps and plays them back; and
[Cimiento](https://vimagox.dev/cimiento/), a command line that makes a JavaFX app with Ladrillo, Huella and Abanico wired together.

## Roadmap

1. **The window and the API**. Done.
2. **Inputs and outputs, plugins**: typed inputs with their controls, outputs in a log; themes, widths, text size, right to left, backdrops,
   layout outlines, an inspector, and plugins of your own. Done.
3. **Checks**: every variant as a JUnit test, headless; pictures compared with approved ones; accessibility rules; a person's approval of
   a variant, kept with its picture. Done.
4. **A command line and a Gradle plugin**: `list`, `manifest` (the catalog in JSON), `render` (a variant to PNG), `check`, `approve`, `new`
   (a component's files), `promote` (from the workbench to your library, once checked and approved), and a guide for people and agents.
   Done.
5. **For AI agents, and to share**: an MCP server with the same commands, and `export`, the catalog as a static web site. Done.
6. **A site**, at [vimagox.dev/abanico](https://vimagox.dev/abanico/): the docs (with [workflows](docs/workflows.md) for people and agents),
   and the samples' catalog. Done.

7. **For libraries**: checks without pictures (`pictures.set(false)`, `ResolvedLook` for each state's look), an app's own brand,
   another library's variants in a workbench, and on Maven Central (0.1.0). Done.
8. **Accepting components**: a person accepts a whole component in the workbench, the tree shows what is accepted, and lists (a release, a
   milestone) are gone through one component after the other (0.2.0). Done.

What may come next, as proposals: [PLAN.md](PLAN.md).

## License

[MIT](LICENSE)
