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

**The problem.** A library that checks each state's look from the styles JavaFX resolved (rather than from pictures) writes the same
helpers in every style test: apply the style sheets in a scene, read the background's fills and the border's strokes, take a gradient's
last stop as its colour, compare colours as `#RRGGBB`. It is exactly what breaks between JavaFX versions (a selector that loses, a
looked-up colour not found, a pseudo-class never set), so it is worth having right once.

**A shape.** A small class in `abanico-test`, say `ResolvedLook`, with no other dependency than JavaFX:

```java
ResolvedLook look = ResolvedLook.of(field, "/acme/acme.css");   // in a scene with these sheets, CSS applied
look.border();          // the outer fill or the border's stroke, as #RRGGBB
look.fill();            // the inner background, as #RRGGBB (a gradient: its last stop)
look.text();            // a Labeled's or a text input's text fill
look.fills();           // every background fill, outer to inner
look.cursor(); look.opacity(); look.font();

ResolvedLook.assertLooksApart(Map<String, Node> states);   // no two states resolve to the same look; names the two that do
ResolvedLook.inState(node, "hover", "focused");             // pseudo-classes set, CSS applied again, then read
```

- It runs on the JavaFX thread itself (as `FxStarter` does) and works on JavaFX 8 and 9+ alike.
- A variant could declare its expected look (`.look(l -> l.border("#C62828"))`), checked by `AbanicoRunner` with the other checks, so
  a library repository gets a look check per variant without pictures.

**Open.** How much of Modena's structure to assume (Modena's text field draws its border as the first of two fills, not as a border). The
helper should say what it read from, so a test failing on one JavaFX version is quick to understand.
