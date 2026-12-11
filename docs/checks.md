# Checks and approvals

Every variant is checked, headless: as a JUnit test of its own, with `abanicoCheck`, or by an agent with `check_variants`.

## What is checked

1. **It builds**, takes CSS and lays out at a width (640 by default).
2. **It keeps the accessibility rules** (WCAG 2.2, as far as JavaFX can tell them):
   - `name`: a button has a name: its text, or an accessible text when it shows only a graphic.
   - `label`: a field, combo box, slider or spinner has a label: a `Label` with `setLabelFor`, an accessible text, or a prompt.
   - `contrast`: text has a contrast of 4.5:1 with what is behind it (3:1 when it is large).
   - `target-size`: a control smaller than 24×24 is a warning.
3. **It looks like its approved picture.** The checks take a picture and compare it with the approved one, within a small tolerance. A
   changed picture fails, with the approved, received and diff pictures named in the message.

A variant with **no approved picture** yet is skipped, not failed: a person approves it.

Pictures can be turned off, for a library that checks its looks another way (see [Workflows](workflows.md)): `@AbanicoChecks(pictures =
false)`, `abanico { pictures.set(false) }` for `abanicoCheck` and the MCP server, `--pictures false` on the command line. The checks are then
1 and 2, and `abanicoCheck` says `pictures: off`.

## As JUnit tests

```java
@RunWith(AbanicoRunner.class)
@AbanicoChecks(stylesheets = "/com/acme/acme.css")
public class AcmeChecksTest {}
```

`@AbanicoChecks` takes the style sheets, the `width`, the folders (`approved`: `src/test/abanico`, `received`: `build/abanico`), whether
to check `pictures` and `accessibility`, the picture `tolerance`, and `only` and `except` (the starts of variant ids). Headless on Java 8
needs TestFX and Monocle on the test classpath; see [Getting started](getting-started.md).

## Approving

Open the workbench with the same folders:

```java
Abanico.create().checks("src/test/abanico", "build/abanico")...
```

Each variant's **Checks** tab says where it stands (approved, changed, new), shows the approved, received and diff pictures at full size,
and the rules it breaks as it is shown now. **Approve** keeps the received picture in `src/test/abanico`, with a record beside it: who,
when, the picture's hash and the input values. Commit both.

`./gradlew abanicoApprove -Pvariant=... -Papprover=name` does the same from the command line, for a person who looked at the picture. To
start a library that already has many variants, `-Dabanico.approve=new` on the tests approves every picture that has none yet; a changed
picture is never approved that way.

## Platforms

Text is drawn a little differently on each system and JavaFX version, so pictures are kept per platform: `mac-fx21`, `linux-fx8`,
`windows-fx17`. On a platform with no approved pictures, the picture checks are skipped; approve on the platforms you check on, starting with
CI's.
