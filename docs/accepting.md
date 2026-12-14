# Accepting components

Checks say that every variant builds, keeps the accessibility rules and looks as it did. They cannot say that a component is *right*:
that it looks and behaves as it should, in light and dark, with the keyboard alone, with larger text. A person says that, by trying it
in the workbench and **accepting** it.

A whole component is accepted, never a variant alone. Accepting is a person's: an agent builds, checks and says what is left, and the
person decides.

## What accepting means, and what it does not

Accepting says "a person tried this component and it is right as it is". It is kept in the repository, next to the code, and reviewed
like any other change. It is not publishing, and it is not an approved picture:

| | What it says | Kept as |
|---|---|---|
| **An approved picture** | These exact pixels are right; any change fails a check | a picture and its record, per platform (`src/test/abanico`) |
| **An accepted component** | A person tried the whole component and it is right | a line in a text file (`abanico/accepted.txt`) |
| **A published version** | Builds outside this repository can depend on it | an artifact in a repository (Maven Central, a private one) |

What an acceptance holds back is your repository's rule, not Abanico's:

- **A library that is released**: a component goes into a release only once it is accepted.
- **An app repository with a workbench**: a component is promoted to its library once its pictures are approved and it is accepted.
- **A private library, in the same repository as its apps**: nothing is published; accepted says the component is ready to be depended on.
- **Nothing**: the workbench simply shows what is left to look at.

## Turning it on

Give the workbench the file it keeps acceptances in:

```java
Abanico.create()
        .title("Acme components")
        .accepted("abanico/accepted.txt")                 // Accept on every page, a check in the tree
        .toAccept("1.0", "abanico/1.0.txt")               // a list to go through: a release, a milestone
        .launch(args);
```

Paths are from where the workbench runs: with Gradle's `run`, the workbench module's folder. Only the workbench's own components are
accepted; another library's are there to look at.

## In the window

- **On a component's page**, under its description: **Accept as** your name, or who accepted it and when, with **Withdraw** to take it
  back. When its look changed since, the page says which variants changed (or that only its style sheets did), with **Accept again**,
  and each of those variants' cards says *changed since accepted*. **Next to accept** opens the next component to look at: one changed
  since first, then one not yet accepted; **Previous** goes back to where you pressed it.
- **In the tree**, an accepted component has a check after its name, and one whose look changed since says *changed*.
- **Show**, under the search, picks what the tree shows: all components, those not yet accepted (or changed since), a list's, or a
  list's not yet accepted. The foot of the sidebar says how far they are: `1.0: 12 of 27 accepted, 2 changed`.

**The name kept** is `-Dabanico.approver=...` when the workbench starts, else your system's user name: the same as for approving pictures.
It is written into `accepted.txt`, which you commit, and the exported catalog shows it (*Accepted by ...*), so in a public repository or
catalog it is public. Set it to the name you want seen: in `~/.gradle/gradle.properties`, `abanico.approver=your-handle`, given to the
workbench's `run` task (`systemProperty("abanico.approver", ...)`, as the library template does), or `-Dabanico.approver` in your IDE's
run configuration.

## The files

`abanico/accepted.txt`, written by Accept and Withdraw, one line a component, sorted, so a change is one line in a diff:

```
Controls/Buttons/AcmeButton = Ada, 2026-12-13T10:02:11Z, fx8:4f1c0a9e7d2b8c31/sheets=9a0c11e4/3b7d2a=51e0c9d2/c04f18=0f2a7b63
Controls/Fields/AcmeField = Ada, 2026-12-13T10:14:40Z, fx8:a07e55d21c9b0f42/sheets=9a0c11e4/77e1a0=c3d94f10
```

The last part is the component's look when it was accepted (below): the whole, then its style sheets, then each variant.

A list, written by hand (or by an agent): the components' ids, one a line, `#` for comments.

```
# abanico/1.0.txt: what goes into 1.0
Controls/Fields/AcmeField
Controls/Buttons/AcmeButton
Feedback/AcmeNotice
```

An id is the component's place in the tree, its path joined by `/` (`abanicoList` lists them). Commit both files: the acceptances are a
record of who looked at what, and a pull request shows them.

## Going through a list

1. Write the list of the components it holds.
2. Open the workbench, and **Show** the list, not yet accepted.
3. Open the first. Try every variant, in light and dark, with the keyboard alone, with larger text, at narrow widths and right to left.
   A variant's **Compare** tab shows it in each of those side by side (as it starts, each theme, twice the text, right to left), made
   again in each: a first look before you try them one by one.
4. **Accept** it, or note what is wrong and leave it. **Next to accept** opens the next.
5. When the foot says the list is done, commit `accepted.txt`.

## Changed since accepted

An acceptance keeps a fingerprint of the component's look. Every variant is built as it starts, and the fingerprint reads, for each of
its nodes, its class, style classes, id, inline style and states (pseudo-classes); the colours JavaFX resolved for its fills, borders,
text and shapes; and the content of every style sheet that applies (the components' own, a control's). When any of that is different,
the component **changed since accepted**: the workbench says so, and it is to be looked at again. The fingerprint keeps a part for each
variant and one for the style sheets, so it also says which variants look different now, or that only a sheet changed (a size, which is
not read, or a rule no variant shows).

Sizes, places, fonts as drawn and the text itself are not read: they differ from one system to another, and the same component on a Mac
and on Linux has the same fingerprint. Colours can differ between JavaFX versions (Modena changes), so a fingerprint names its version
(`fx8`) and is compared only with one taken on the same; one taken on another version is shown as accepted, *not compared here*.
Variants without a picture (`.picture(false)`, those that move) are left out.

A change that keeps the look (a fix in the behaviour, a refactoring) keeps the acceptance. A change of the look, even one rule in a style
sheet, asks for a person again.

## The report, and a gate for a release

`abanicoAccepted` says where each component stands, for every list too:

```text
1.0: 25 of 27 accepted, 1 changed since
  ✓ Controls/Fields/AcmeField        accepted by Ada on 2026-12-13
  ~ Controls/Buttons/AcmeButton      changed since Ada accepted it on 2026-12-13 (the variant Disabled): to look at again
  · Feedback/AcmeNotice              not accepted yet
```

`abanicoRequireAccepted` fails unless every component of the lists you name is accepted and unchanged: a release can depend on it.

```kotlin
// workbench/build.gradle.kts: the same files as the workbench's main
abanico {
    accepted.set("abanico/accepted.txt")            // the default
    toAccept.put("1.0", "abanico/1.0.txt")
    requireAccepted.add("1.0")                      // or "all": every one of the workbench's own
}

// the library's build: no release until 1.0 is accepted
tasks.named("publish") { dependsOn(":workbench:abanicoRequireAccepted") }
```

Without Gradle: `abanico accepted --accepted abanico/accepted.txt --list 1.0=abanico/1.0.txt [--require 1.0] [--json]`. With `--json`,
a component changed since has `changedVariants` and `sheetsChanged`.

The exported catalog (`abanicoExport`) says it too, when the file of acceptances is there: *Accepted* on each accepted component (by
whom and when, on hover), *Changed since accepted* or *Not accepted yet* on the others, and how many are accepted at the top.

## With an AI agent

An agent never accepts a component, and no command or MCP tool does. Its `acceptance` tool only reads: which components are accepted,
changed since or not yet, and how far each list is. An agent can write a list, say what is left, and make the components on it ready
for a person to try.
