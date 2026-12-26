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

## In a dark theme, and with larger text

The accessibility rules can run again in each of your themes and at larger text sizes, where most of what breaks only shows: text that
reads in the light theme and not in the dark, a label that is cut short at twice the size.

```kotlin
abanico {
    themes.put("Dark", "/com/acme/acme-dark.css")   // its style sheets, after the components' own (comma between several)
    textScales.add(2.0)                              // the system's text size, times two
}
```

```java
@AbanicoChecks(stylesheets = "/com/acme/acme.css", themes = "Dark=/com/acme/acme-dark.css", textScales = 2)
```

On the command line, `--theme Dark=/com/acme/acme-dark.css` and `--text-scale 2`. A finding says where it was found
(`[Dark] contrast: ...`, `[200% text] text-cut: ...`) and is not said again when the variant already has it as it starts. With larger
text, one more rule warns: **`text-cut`**, a label, button or other labeled that shows only part of its text, ended by an ellipsis
(WCAG 1.4.4: text can grow to 200% without losing content). A variant that cuts its text on purpose says so, and allows it:
`.allow(Accessibility.TEXT_CUT)`. The variant is made again for each theme and size, in it from the start, as an app starts in its
theme. The picture is taken as the variant starts, never in a theme or at another size.

## Looks without pictures

With pictures off, check each state's look from the styles JavaFX resolved, with `ResolvedLook` (in `abanico-test`). In a library's
repository these tests go in the workbench's tests, so the library itself depends on nothing but JavaFX
([A library repository](workflows.md#a-library-repository) has a whole test):

```java
ResolvedLook rest = ResolvedLook.of(field, "/com/acme/acme.css");
ResolvedLook focused = ResolvedLook.read(field).stylesheets("/com/acme/acme.css").states("focused").look();
ResolvedLook box = ResolvedLook.read(checkBox).part(".box").look();      // a part of a control: a check box's box
// with .states("hover") too, the component is hovered, not the part: for the part's own, set the state on that node, then read it
assertEquals("#C62828", ResolvedLook.of(invalidField).border());
ResolvedLook.assertLooksApart(looksByState);                            // fails naming the two that look the same
```

It reads, once and on the JavaFX thread: `border()`, `fill()`, `fills()` (each with its insets, and a gradient's stops), `text()`,
`font()`, `cursor()`, `opacity()` and `pseudoClasses()`. Colours are `#RRGGBB`, or `#RRGGBBAA` when not opaque.

- **Border.** Modena draws most borders as background fills, one inside the other: a text field is a border-coloured fill with the inner
  colour one pixel in; a button and a check box's box have a highlight below, then the outer border, the inner border and the body. So
  `border()` is the region's border stroke when it has one, else the first fill drawn at the region's edge (not a highlight or a focus
  glow outside it). `borderFrom()` says which it read.
- **Gradients.** A gradient's colour is its last stop (Modena's end on the colour they are made from); `fills()` names every stop.
- **States.** `states("hover", "focused")` sets pseudo-classes while it reads and takes them off after. Set a state the component sets
  itself from a property (disabled, selected, a state of its own) through that property, as the component would.

It reads the same on every machine, and fails when a rule stops applying: a selector that loses, a colour not found, a pseudo-class never
set. That is what changes between JavaFX versions, so run these tests on each one the library supports.

## As JUnit tests

```java
@RunWith(AbanicoRunner.class)
@AbanicoChecks(stylesheets = "/com/acme/acme.css")
public class AcmeChecksTest {}
```

`@AbanicoChecks` takes the style sheets, the `width`, the folders (`approved`: `src/test/abanico`, `received`: `build/abanico`), whether
to check `pictures` and `accessibility`, the `themes` and `textScales` to check them in too, the picture `tolerance`, and `only` and
`except` (the starts of variant ids). Headless on Java 8
needs TestFX and Monocle on the test classpath; see [Getting started](getting-started.md).

## Approving

Open the workbench with the same folders:

```java
Abanico.create().checks("src/test/abanico", "build/abanico")...
```

Each variant's **Checks** tab says where it stands (approved, changed, new), shows the approved, received and diff pictures at full size,
and the rules it breaks as it is shown now. **Approve** keeps the received picture in `src/test/abanico`, with a record beside it: who,
when, the picture's hash and the input values. Commit both. The *who* is `-Dabanico.approver`, else your system's user name, and it is
public with the repository: set it as for [accepting](accepting.md).

`./gradlew abanicoApprove -Pvariant=... -Papprover=name` does the same from the command line, for a person who looked at the picture. To
start a library that already has many variants, `-Dabanico.approve=new` on the tests approves every picture that has none yet; a changed
picture is never approved that way.

## Platforms

Text is drawn a little differently on each system and JavaFX version, so pictures are kept per platform: `mac-fx21`, `linux-fx8`,
`windows-fx17`. On a platform with no approved pictures, the picture checks are skipped; approve on the platforms you check on, starting with
CI's.
