# AGENTS.md

Guidance for AI agents (and people) working on Abanico itself.

## What it is

A JavaFX library to develop, showcase, document and test UI components and their variants. `abanico-api` is the model (a `Catalog` of
`ComponentSpec`s, each with `VariantSpec`s, filled by `VariantSet`s found with the `ServiceLoader`; a `VariantContext` holds a variant's
inputs and outputs); `abanico-app` is the window (`Abanico` starts it, `AbanicoWindow` is its content, `Plugin`s add tools, stage changes
and panels; Abanico's own are in `co.vimagox.abanico.app.plugins`); `abanico-samples` is a small library that uses it.

## Build and test

```sh
./gradlew build                                   # Java 8 (a JDK 8 that bundles JavaFX), tests headless
./gradlew test -Pabanico.java=17                  # or 21, 25: OpenJFX from Maven Central
./gradlew :abanico-samples:run                    # the samples in a window
./gradlew :abanico-samples:test                   # also writes the window as PNGs to abanico-samples/build/screenshots
```

Look at the PNGs after a change to the app's look: they are the quickest way to see it.

## Rules

- **Java 8 source**: no `var`, records, text blocks, `List.of`, switch expressions or `String.repeat`. The bytecode must run on 8 and on 11+.
- **JavaFX API only**: no `com.sun.*`. Where JavaFX 8 and 9+ differ, use reflection in one small place and say why.
- **JavaFX is compileOnly** in the libraries: the application brings its own. Do not add it as an `api` or `implementation` dependency.
- **No other runtime dependencies** in `abanico-api` and `abanico-app`.
- **Isolation**: every rule in `abanico.css` names an `abanico-*` class, so none reaches a variant. Never style a bare `.button`, `.label` or
  `.root` there. Fonts go on the app's own nodes, never on `AbanicoWindow` itself (variants would inherit them).
- **Plugins** use the public API only (`Plugin`, `PluginHost`, `VariantStage`, `Tool`): Abanico's own plugins are in their own package to
  keep it so. A plugin's `apply` sets what it changes, also back, and adds nothing twice: it runs again on every refresh.
- **Overloads and lambdas**: no two public methods that a lambda or a constructor reference could both fit (that is why
  `variantWith(title, ctx -> ...)` is not an overload of `variant(title, () -> ...)`).
- **Radii**: no background radius larger than the shape (a 999 radius on a 4 px track draws wrong in the software pipeline).
- **Words**: Abanico (capital A in prose; the logo is lowercase), variant (not story), fan (the variants side by side), catalog, component,
  input and output (not arg, prop or action), plugin, tool (in the toolbar), panel (a plugin's tab under a variant).
- **Brand**: colours, logo and rules in `brand/`. The fan has four blades, in this order: Sun, Orange, Pink, Plum.
- **Tests** run headless with Monocle; each test class of the app gets its own JVM. A test that uses Preferences uses its own state key and
  clears it.
- Comments say what the code does and why, in plain sentences; no ticket numbers or links to private documents.
- LF line endings.
