<p align="center"><img src="brand/abanico-logo.svg" alt="abanico" width="320"></p>

<p align="center"><b>Every variant, side by side.</b><br>A JavaFX library to develop, showcase, document and test UI components and all their variants.</p>

---

*Abanico* is Spanish for "a hand fan", and *un abanico de opciones* means "a range of options". You describe a component and its **variants**
(every state, size and intent it has), and Abanico shows them in a window: a tree of your components, and for the one open, each variant
running, with its description and its source. It runs on **Java 8 and on Java 11 to 25**, with the JavaFX each one has.

![The Badge sample in Abanico](docs/badge.png)

## Status

Early: `0.1.0-SNAPSHOT`, not on Maven Central yet. The API may change before 1.0. What is here is phase 1 of the [roadmap](#roadmap).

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
  one is a class that implements `Variant`, and then its Source tab shows that class.
- A **catalog** holds them all. Register your `VariantSet`s in `META-INF/services/co.vimagox.abanico.VariantSet` (one class name a line), and
  `Catalog.discover()` finds them.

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
- **Source** under each variant, scrolled to where the variant is described.
- A variant that **throws** shows what it threw, in its card and in the Console.
- **Console**: what `System.out` and `System.err` print, without leaving the app.
- **Light and dark** for the app (your variants keep their own look).
- It remembers the component open, the recent ones, the toggles and the window's place.

Each variant runs on its own stage: a node with the style class `root` and **only your style sheets**. Your `.root` colours apply to it, and
nothing of Abanico's look reaches it. To put Abanico in a window of your own, `Abanico.create()...show(stage)` or `.window()`.

### Restyle the app

Abanico's colours are looked-up colours on `.abanico` (and `.abanico.dark`). Override them in a sheet of your own:

```java
Abanico.create().appStylesheet("/acme/abanico-acme.css")
```

```css
.abanico { -abanico-link: #0B5CAD; -abanico-ground: #F4F6F8; }
```

## Try it

```sh
./gradlew :abanico-samples:run          # the samples, on Java 8
./gradlew :abanico-samples:run -Pabanico.java=21
./gradlew test                          # headless (Monocle)
```

## Java versions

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
| `abanico-api`     | `Catalog`, `ComponentSpec`, `VariantSpec`, `Variant`, `VariantSet`. JavaFX only.   |
| `abanico-app`     | The window: `Abanico` to start it, `AbanicoWindow` to drive it.                     |
| `abanico-samples` | A small component library shown with Abanico.                                      |

## Roadmap

1. **The window and the API** (this release).
2. **Inputs and outputs**: a component's typed inputs (with the controls to change them, made from JavaFX properties) and outputs (the events
   it fires, in a log). Plugins: themes, sizes, right to left, font scale, reduced motion, layout outlines, a scene inspector.
3. **Checks**: every variant as a JUnit test, headless; pictures compared with approved ones; accessibility checks; a person's approval of
   a variant, kept with its picture.
4. **A command line and a Gradle plugin**: `list`, `render` (a variant to PNG), `check`, `export` (a static site), `new` (a component's files)
   and `promote` (from the workbench to your library, once checked and approved). A manifest of the catalog in JSON.
5. **For AI agents**: an MCP server with the same commands, and the conventions an agent needs to build a component the way a person would.
6. A site, at vimagox.co/abanico.

## License

[MIT](LICENSE)
