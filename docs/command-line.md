# Command line and Gradle

Everything Abanico does without its window is a command of `abanico-cli`, and a task of the `co.vimagox.abanico` Gradle plugin, which
runs the command with your project's classes, headless.

## The Gradle plugin

```kotlin
plugins { id("co.vimagox.abanico") }

abanico {
    stylesheets.add("/com/acme/acme.css")     // the components' style sheets
    except.add("Status/Broken")               // variants abanicoCheck and abanicoExport leave out
    title.set("Acme components")              // the exported catalog's title
    pictures.set(false)                       // abanicoCheck (and check_variants) take no pictures: builds and accessibility only;
                                              // abanicoExport shows pictures but approves none
    themes.put("Dark", "/com/acme/dark.css")  // the accessibility rules in this theme too
    textScales.add(2.0)                       // and at twice the text size
    toAccept.put("1.0", "abanico/1.0.txt")    // a list of components to accept
    requireAccepted.add("1.0")                // what abanicoRequireAccepted requires
    // approved, received: src/test/abanico, build/abanico; accepted: abanico/accepted.txt; width: 640; headless: true;
    // variantSets: VariantSets to add
}
```

| Task | What it does |
|---|---|
| `abanicoList` | the components and their variants |
| `abanicoManifest` | the catalog as JSON, in `build/abanico/manifest.json`: components, variants, inputs (kind, starting value, choices, range), outputs, sources |
| `abanicoRender` | a variant as a picture: `-Pvariant="Status/Badge/Any text" -Pset="Text=Late,Tone=WARNING" [-Pout=file.png]` |
| `abanicoCheck` | every variant checked; fails when one fails: `[-Ponly=Status/Badge]`. Says `pictures: off` when `pictures` is false |
| `abanicoApprove` | keeps a variant's received picture as approved: `-Pvariant=... [-Papprover=name]` |
| `abanicoAccepted` | which components a person [accepted](accepting.md), which changed since, which are not yet; each list's too |
| `abanicoRequireAccepted` | fails unless `requireAccepted` (lists, or `all`) is accepted and unchanged: for a release to depend on |
| `abanicoNew` | a new component's files: `-Pcomponent=Status/Pill -Ppackage=com.acme.pill` |
| `abanicoPromote` | moves a done component, with its tests, to its library: `-Ppackage=com.acme.pill -Pto=../acme-components [-PdryRun=true] [-Pforce=true]` |
| `abanicoExport` | the catalog as a static web site, in `build/abanico/site`: `[-Ptitle=name]`; with `accepted.txt`, which components a person accepted |
| `abanicoMcp` | writes `build/abanico/mcp/abanico-mcp`, an MCP server for agents: see [With AI agents](agents.md) |
| `abanicoGuide` | [how to build a component](guide.md), step by step |

## The command line

Without Gradle, run `co.vimagox.abanico.cli.Main` with `abanico-cli`, JavaFX and your classes on the classpath. `help` lists the commands:

```text
abanico <command> [options]

  list [--only prefix]... [--json]
  manifest [--only prefix]... [--out file]
  render <variant id> --out f.png [--width 640] [--set Name=value]...
  check [--only prefix]... [--except prefix]... [--json]
  approve <variant id> [--by name]
  accepted [--accepted abanico/accepted.txt] [--list name=file]... [--require all|name,...] [--json]
  new <Section/Name> --package com.acme.name [--src dir] [--resources dir] [--test dir]
  promote --package com.acme.name --to <library module> [--from <workbench module>] [--dry-run] [--force]
  export [--out build/abanico/site] [--title name]
  mcp [--classpath dirs] [--compile command]
  guide

Options of every command that reads the catalog:
  --variants com.acme.AcmeVariants   a VariantSet to add (besides those registered)
  --stylesheet /acme/acme.css        the components' style sheet (repeat for more)
  --approved dir --received dir      the checks' folders (src/test/abanico, build/abanico)
  --width 640                        the width variants are laid out and pictured at
  --theme Dark=/acme/dark.css        check also checks the accessibility rules in this theme (repeat for more)
  --text-scale 2                     and at this text size, a scale of the system's; a text cut short there warns
  --accepted file --list name=file   where acceptances are kept, and a list to accept (accepted reads them)
```

It exits with 0 when done, 1 when checks fail or a command cannot do its work, and 2 for a mistake in the command line. `--json` on
`list` and `check` is for scripts.
