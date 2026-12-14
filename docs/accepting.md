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
  back. **Next to accept** opens the next component that is not yet accepted.
- **In the tree**, an accepted component has a check after its name.
- **Show**, under the search, picks what the tree shows: all components, those not yet accepted, a list's, or a list's not yet accepted.
  The foot of the sidebar says how far they are: `1.0: 12 of 27 accepted`.

The name is your system's user name, or `-Dabanico.approver=...` when the workbench starts, the same as for approving pictures.

## The files

`abanico/accepted.txt`, written by Accept and Withdraw, one line a component, sorted, so a change is one line in a diff:

```
Controls/Buttons/AcmeButton = Ada, 2026-12-13T10:02:11Z
Controls/Fields/AcmeField = Ada, 2026-12-13T10:14:40Z
```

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
4. **Accept** it, or note what is wrong and leave it. **Next to accept** opens the next.
5. When the foot says the list is done, commit `accepted.txt`.

A component changed after it was accepted is to be looked at again: **Withdraw** it, or ask for that in the review of the change.

## With an AI agent

An agent never accepts a component, and no command or MCP tool does. It can write a list, read `accepted.txt` to say what is left, and
make the components on it ready for a person to try.
