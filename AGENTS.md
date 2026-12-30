# AGENTS.md

Guidance for AI agents (and people) working on Abanico itself.

## What it is

A JavaFX library to develop, showcase, document and test UI components and their variants. `abanico-api` is the model (a `Catalog` of
`ComponentSpec`s, each with `VariantSpec`s, filled by `VariantSet`s found with the `ServiceLoader`; a `VariantContext` holds a variant's
inputs and outputs; `check` has pictures, approvals and accessibility rules); `abanico-app` is the window (`Abanico` starts it, `AbanicoWindow` is its content, `Plugin`s add tools, stage changes
and panels; Abanico's own are in `co.vimagox.abanico.app.plugins`); `abanico-test` runs the checks as JUnit tests (`AbanicoRunner`);
`abanico-cli` is the command line (list, manifest, render, check, approve, new, promote, export, guide) and the MCP server (`mcp`), and
`gradle-plugin` (an included build, plugin id `co.vimagox.abanico`) runs it as tasks; `abanico-samples` is a small library that uses all of it.

## Two ways to use it

- **(a) An app repository with a workbench**: a component is built in the workbench, a person approves its pictures, and
  `abanicoPromote` moves it into a library. The approved pictures guard its look from then on.
- **(b) A library repository**: the components are written in place in the library; the workbench module holds only variants; nothing
  is promoted; pictures are optional or off (`abanico { pictures.set(false) }`, `@AbanicoChecks(pictures = false)`, and the app
  launched without `.checks(...)`). Such a library checks its looks in the workbench's tests (`ResolvedLook`), so the library itself
  depends on JavaFX alone, even in tests, and has a person look at the workbench live.

Abanico serves both: a change for one must not break the other (above all, the picture flow of (a): approve, compare, promote).

In both, a person can **accept** a whole component once they have tried it in the workbench (`Abanico.create().accepted(file)`, lists
to go through with `.toAccept(name, file)`; `Acceptances` in `abanico-api`). Accepting says the component is right as it is; what it
holds back (a release, a promote, nothing) is each repository's rule, and it has nothing to do with publishing. Each acceptance keeps the
look's fingerprint (`LookPrint`): the colours JavaFX resolved, the nodes' classes and states, the style sheets' content, never sizes or
fonts as drawn (they differ between systems), compared only on the same JavaFX. A different one is "changed since accepted", in the
workbench and in `abanico accepted` (`abanicoRequireAccepted`, the gate a release can depend on). The workbench and the command line
take it the same way: change one, change both.

Building a component *with* Abanico (not working on Abanico): follow [docs/guide.md](docs/guide.md) (`./gradlew abanicoGuide`). The guide
is the CLI's resource `guide.md`; keep the two the same.

## Build and test

```sh
./gradlew build                                   # Java 8 (a JDK 8 that bundles JavaFX), tests headless; the Gradle plugin's too
./gradlew test -Pabanico.java=17                  # or 21, 25: OpenJFX from Maven Central
./gradlew :abanico-samples:run                    # the samples in a window
./gradlew :abanico-samples:test                   # also writes the window as PNGs to abanico-samples/build/screenshots
./gradlew :abanico-samples:abanicoCheck            # the plugin's tasks, on the samples (abanicoManifest, abanicoRender...)
```

Look at the PNGs after a change to the app's look: they are the quickest way to see it.

## Rules

- **Java 8 source**: no `var`, records, text blocks, `List.of`, switch expressions or `String.repeat`. The bytecode must run on 8 and on 11+.
- **JavaFX API only**: no `com.sun.*`. Where JavaFX 8 and 9+ differ, use reflection in one small place and say why.
- **JavaFX is compileOnly** in the libraries: the application brings its own. Do not add it as an `api` or `implementation` dependency.
- **No other runtime dependencies** in `abanico-api` and `abanico-app`.
- **Isolation**: every rule in `abanico.css` names an `abanico-*` class, so none reaches a variant. Never style a bare `.button`, `.label` or
  `.root` there. Fonts go on the app's own nodes, as a face class (`Fonts.use`) an app's sheet can override, never as an inline style and never on
  `AbanicoWindow` itself (variants would inherit them).
- **Plugins** use the public API only (`Plugin`, `PluginHost`, `VariantStage`, `Tool`): Abanico's own plugins are in their own package to
  keep it so. A plugin's `apply` sets what it changes, also back, and adds nothing twice: it runs again on every refresh.
- **Overloads and lambdas**: no two public methods that a lambda or a constructor reference could both fit (that is why
  `variantWith(title, ctx -> ...)` is not an overload of `variant(title, () -> ...)`).
- **Radii**: no background radius larger than the shape (a 999 radius on a 4 px track draws wrong in the software pipeline).
- **Approval is a person's.** Never approve a picture for someone (no `-Dabanico.approve`, no Approve click in a test) except in a
  temporary folder; a new picture is left for a person to look at in the Checks tab. A changed picture is a failure to look into, not to
  approve away.
- **Accepting is a person's** too: only the workbench's Accept button writes the file of acceptances. No command, tool or test accepts a
  component for someone, except in a temporary folder; an agent may add ids to a list to accept, never a line to the acceptances.
- **Accessibility findings are fixed in the component or the variant** (a label, an accessible text, a colour), and only allowed
  (`.allow(rule)`) when the variant shows the broken state on purpose, said in its description.
- A test that runs JavaFX in a JVM of its own needs Gradle's `setForkEvery(1)`; hanging JavaFX tests: take a thread dump (`jstack`) of
  the test JVM before guessing.
- **Words**: Abanico (capital A in prose; the logo is lowercase), variant (not story), fan (the variants side by side), catalog, component,
  input and output (not arg, prop or action), plugin, tool (in the toolbar), panel (a plugin's tab under a variant), checks, approved and
  received pictures, approval, an accepted component (a person's, of the whole component; not "approved").
- **Brand**: colours, logo and rules in `brand/`. The fan has four blades, in this order: Sun, Orange, Pink, Plum.
- **Tests** run headless with Monocle; each test class of the app gets its own JVM. A test that uses Preferences uses its own state key and
  clears it.
- Comments say what the code does and why, in plain sentences; no ticket numbers or links to private documents.
- LF line endings.

- **Another library's variants** (a `VariantSet` whose `library()` names one, loaded from a jar; from the project's own classes it is the
  workbench's own) are for looking and trying: the checks, export, promote
  and the Checks tab's approval use `Catalog.ownComponents()`, never all of `components()`.
- **Looks without pictures** are read with `ResolvedLook` (`abanico-test`): public JavaFX API only, the same on JavaFX 8 and 9+.

## Maven Central

- `./gradlew stageForCentral -Pversion=x.y.z` stages and bundles without uploading (`build/central`); `publishToCentral` uploads. The
  published modules apply `gradle/central.gradle.kts`; a new published module does too, goes in the root `build.gradle.kts` list, and names its jar's module
  (`Automatic-Module-Name`, its root package).
- The user docs (README, `docs/`, the site) speak of the released artifacts from Central only; building from source, Maven local and
  releasing are for RELEASING.md. A version's docs wait on its `release-x.y.z` branch until it is on Central. `publishLocal` and
  `gradle/try-local.init.gradle.kts` rehearse it as a user would.
- **Never publish, and never create, read or move a signing key or Central credentials**: releasing is a person's ([RELEASING.md](RELEASING.md)).

## Templates

- `templates/library/` is a new component library's repository, as a person starts it (PLAN.md, proposal 5): a library on JavaFX
  alone, a workbench with its variants, the checks without pictures and a look test, Gradle 9, CI, `.mcp.json`. It is a build of its
  own, never part of Abanico's, and it names a released Abanico from Maven Central (`gradle/libs.versions.toml`).
- `templates/try.sh` builds it as a project made from it would be, against Abanico as it is now (published to Maven local under the
  template's version); CI runs it on Java 8, 21 and 25. A change to the API or the plugin that breaks it is fixed in the template too.
- `vimagox/abanico-template` is a copy of it, for people to start from. `.github/workflows/template.yml` writes it at each release's
  tag, or by hand from main, after building it with Abanico from Maven Central. Never edit it there: change `templates/library/`.
- Its `AGENTS.template.md` and `CLAUDE.template.md` are for that new repository, not for work here: they become `AGENTS.md` and
  `CLAUDE.md` when it is copied. Keep its words and rules the same as Abanico's.

## The MCP server

- A tool runs the command of the same name (`McpServer.call` builds its command line): add a command first, then its tool.
- Nothing but protocol on stdout: `Main.main` sends `System.out` to stderr while the server runs.
- No tool approves a picture, accepts a component or forces a promote. Keep it so: `acceptance` only reads.

## The site and the docs

- The docs are Markdown in `docs/`, read on GitHub and rendered for vimagox.dev/abanico by `abanico-site`. `site/docs.txt` lists the pages
  in order; a new page goes there too. Link between docs by file name (`workflows.md`); the site turns those into its pages, and any other
  file of the repository into a GitHub link.
- `site/` is the page template, `site.css`, the landing page (`index.html`) and the fonts (OFL, with their licences). The logos come from
  `brand/`: copy the brand's files, never redraw them.
- `./gradlew :abanico-site:site` writes the site to `abanico-site/build/site`, with the samples' catalog in `catalog/`. Every link is
  relative. CI publishes it: after every Java version passes on main, the `publish` job copies the Java 21 job's site to `abanico/`
  in the vimagox.co repository and pushes (with the deploy key `VIMAGOX_CO_DEPLOY_KEY`), and Vercel deploys that repository. Never edit
  `abanico/` there by hand: the next publish replaces it.
- The brand: the four fan colours appear together, in order, as solid steps (never a blend), and never mean success or error. Sora for
  headings, Inter for text, JetBrains Mono for code.
