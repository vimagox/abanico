# Workflows

Abanico is used in two ways:

- **An app repository with a workbench**: each component is built **on its own, in a workbench**, shown in all its variants, checked,
  looked at by a person, its pictures approved, and only then **moved to your library**. Most of this page describes that way, for a
  person working alone, for an AI agent with a person reviewing, and for a team with continuous integration (CI).
- **A library repository**: the components are written in the library itself, and a workbench holds only their variants. See
  [A library repository](#a-library-repository), at the end.

Take what fits.

## The parts and who does what

| Part | What it is |
|------|------------|
| **Workbench** | A project (or module) where components are built: Abanico's window runs there, and the checks. |
| **Library** | Where finished components live, and what your applications depend on. |
| **Variants** | The states a component has, each with the inputs it reads and the outputs it gives. Written by the author. |
| **Checks** | Run by machines: each variant builds, keeps the accessibility rules, and looks like its approved picture. |
| **Approval** | A person's decision that a picture is right. Kept in version control with who, when and with what inputs. |
| **Acceptance** | A person's decision that a whole component is right, after trying it in the workbench. A line in a file, in version control. |

An **author** writes the component, its variants and its tests: a person or an agent. A **reviewer** looks at the pictures and approves
them, and accepts the component: always a person. The checks hold the line in between.

Two rules make this work:

1. **A picture is approved by a person who looked at it.** An agent never approves, and a changed picture is never approved to make a
   check pass: a change is either a bug to fix or a decision a person makes.
2. **A component is promoted only when it is done**: every variant passes and every picture is approved. `abanicoPromote` refuses before
   then, and says why.

## A person, alone

1. **Start it**: `./gradlew abanicoNew -Pcomponent=Status/Pill -Ppackage=com.acme.pill`.
2. **Describe its variants** in `PillVariants.java`: one for each state (empty, filled, disabled, an error, a long text, right to left),
   each with its inputs and outputs. See [Variants, inputs and outputs](variants.md).
3. **Build it in the window.** Run the workbench and keep the Pill open. Try the inputs in each variant's Inputs tab, watch the Outputs
   tab, switch the Width, Text size, RTL and Theme tools: the states you did not think of show up here, and each is a new variant.
4. **Test what it does**: tests that make a variant with values of their own and read its outputs.
5. **Check it**: `./gradlew test` (or `abanicoCheck`). Fix what fails in the component: a label for a field, a name for a button, a
   colour with enough contrast.
6. **Approve it**: in the window, each variant's Checks tab shows its picture. Look at it at full size; approve what is right.
7. **Accept it**: try the whole component in the window, in light and dark, with the keyboard alone, with larger text, and accept it on
   its page. A line goes into `abanico/accepted.txt`. See [Accepting components](accepting.md).
8. **Promote it**: `./gradlew abanicoPromote -Ppackage=com.acme.pill -Pto=../acme-components -PdryRun=true` says what will move; without
   `dryRun`, it moves the component and its tests. The variants stay in the workbench, which now depends on the library to show it.
9. **Commit** the component, its tests, its approved pictures (`src/test/abanico`) and `abanico/accepted.txt` together.

## An agent, with a person reviewing

The agent does the author's work; the person decides what is right and approves.

**Set it up once.** `./gradlew abanicoMcp` writes an MCP server for the workbench and prints the lines for the agent's settings
(`.mcp.json` for Claude Code, and most agents take the same). See [With AI agents](agents.md).

**Ask for a component** the way you would ask a person: what it is for, the states it has, what it reads and what it gives, and the
component it is like. For example:

> Build a Pill in Status: a short word in a rounded box, in four tones (neutral, good, warning, bad), that can be dismissed with a small
> close button. Its inputs are the text, the tone and whether it can be dismissed; its output is the dismissal. Follow Abanico's guide.

**The agent then works in a loop**, with the server's tools:

1. `guide`, once: the steps and the rules.
2. `new_component`, then it writes the component and its variants.
3. `render_variant` for each variant, with input values of its own (a long text, each tone, disabled): it sees each picture and fixes
   what looks wrong. The server compiles first, so it sees its last edit; a compile error comes back as the answer.
4. `check_variants` after each change, until every variant builds and keeps the rules. New pictures are not failures: they wait for you.
5. It tells you which pictures wait for approval, and why it thinks they are right.

**You review**: open the workbench, look at each variant and its Checks tab, try the inputs, and either approve or ask for changes. Once
the whole component is right, you [accept](accepting.md) it on its page. The agent never approves or accepts, and the server has no tool
for either.

**Then promote**: you, or the agent with `promote_component` (which refuses until every picture is approved). Review the move as you would
any change, and commit.

Agents work best with small, concrete components and with the states named up front. Ask for variants of the states that go wrong (an
empty list, a very long name, an error): they are what reviewers look for.

## Changing a component

A change to a component changes its pictures. The checks say which:

- **Changed** pictures fail, with the approved picture, the received one and their difference, in pink. In the window, the Checks tab
  shows the three side by side.
- If the change is a **bug**, fix it until the picture is the approved one again.
- If the change is **wanted** (a new colour, a new spacing), a person looks at each changed picture and approves it. The approval record
  says who and when, and the diff in version control shows the old picture and the new.

A change to a shared style sheet can change many pictures at once. Look at each: that is the review.

## With pull requests and CI

- Run `./gradlew test` (or `abanicoCheck`) in CI. A changed picture fails the build; a new one is skipped until it is approved.
- Keep the received and diff pictures as build artifacts (`build/abanico`), so a reviewer sees what changed without running anything.
- Approve locally, in the window, and push the approved pictures with the change. A reviewer of the pull request sees them in the diff.
- Pictures are kept **per platform** (`mac-fx21`, `linux-fx8`...), because text is drawn a little differently on each. Approve on the
  platform CI runs on (a person on that platform, or from CI's received pictures after looking at them), or CI skips the picture checks.

## Share the catalog

`./gradlew abanicoExport -Ptitle="Acme components"` writes the catalog as a static web site: every variant's picture, what its checks say,
its inputs and outputs. Publish it from CI on every change to your main branch, and designers, reviewers and other teams see the
components as they are, without running anything. [The samples' catalog](https://vimagox.dev/abanico/catalog/) is one.

## A library repository

When the repository is the component library itself, there is nothing to promote: each component is written in place, in its final
package, with its tests, and a workbench module beside it holds the variants, the Abanico checks and the look tests.

```
settings.gradle.kts    include("library", "workbench")
library/               the components and their tests: JavaFX only
workbench/             a VariantSet per component, a main
workbench/src/test/    the checks, and a look test per component
```

Only the workbench depends on Abanico, so the library ships, and is tested, without it. Each part is checked where it fits:

| What                                                        | Where                                         | By                          |
|-------------------------------------------------------------|-----------------------------------------------|-----------------------------|
| Behaviour: properties, events, keys                         | the library's tests                           | the tests                   |
| Every variant builds and keeps the accessibility rules      | the workbench, `@AbanicoChecks(pictures = false)` | the checks, from the variants |
| Each state looks as it should, and no two look the same     | the workbench's tests, with `ResolvedLook`    | the tests, the same on every machine |
| It looks right                                              | the workbench open, on each JavaFX it supports, before a release | a person, who [accepts](accepting.md) it |
| Pictures                                                    | only a component that is drawn rather than styled (a chart) | a person approves |

Pictures are optional here. An approved picture proves a look is unchanged, not that it is right, and pictures differ from one machine to
the next. A look test reads the styles JavaFX resolved instead (the border, fill and text colour of each state) and reads the same
everywhere. It sits in the workbench, next to the component's variants, which already name its states:

```java
// workbench/src/test/java/com/acme/FieldLookTest.java
public class FieldLookTest {
    private static final String CSS = "/com/acme/acme.css";

    private static AcmeField field() throws Exception {
        return FxStarter.call(AcmeField::new, 30);      // on the JavaFX thread
    }

    private static ResolvedLook look(AcmeField field, String... states) {
        return ResolvedLook.read(field).stylesheets(CSS).states(states).look();
    }

    @Test public void statesLookApart() throws Exception {
        AcmeField field = field();
        Map<String, ResolvedLook> states = new LinkedHashMap<>();
        states.put("rest", look(field));
        states.put("hover", look(field, "hover"));
        states.put("focused", look(field, "focused"));
        ResolvedLook.assertLooksApart(states);          // names the two that look the same
    }

    @Test public void anInvalidFieldHasTheErrorBorder() throws Exception {
        AcmeField field = field();
        field.setInvalid(true);
        assertEquals("#C62828", look(field).border());
    }
}
```

Run them on each JavaFX version the library supports: a rule that stops applying there is what they catch. [Checks](checks.md#looks-without-pictures)
says what `ResolvedLook` reads. Then turn pictures off:

```kotlin
// workbench/build.gradle.kts
plugins { id("co.vimagox.abanico") }
dependencies {
    implementation(project(":library"))
    implementation("co.vimagox.abanico:abanico-app:0.2.2")
    testImplementation("co.vimagox.abanico:abanico-test:0.2.2")  // and ResolvedLook
}
abanico {
    pictures.set(false)
    library.set("../library")       // where abanicoNew writes a component
}
```

```java
@RunWith(AbanicoRunner.class)
@AbanicoChecks(pictures = false)
public class WorkbenchChecksTest {}
```

and open the workbench without `.checks(...)`: its Checks tab shows the accessibility rules only. `abanicoCheck` says `pictures: off`, and
checks that every variant builds and keeps the accessibility rules; so does an agent's `check_variants`. Keep pictures where they are the
best proof (a component that is drawn rather than styled, such as a chart), in a workbench of its own with pictures on.

`./gradlew :workbench:abanicoNew -Pcomponent=Status/Pill -Ppackage=com.acme.pill` then writes `Pill`, its style sheet and its test (JUnit
and TestFX, no Abanico) in the library, and its variants and look test in the workbench, listed in `META-INF/services`.

The rest of this page still holds: variants for every state, an agent that never approves a look for a person, the catalog shared as a site.

## An app's screens

A screen is a component too: an app's repository can grow its screens in a workbench, from its own components and its libraries', the
way it grows a component. Each state of a screen is a variant, on sample data, and an agent builds and changes them with a person
looking on: the open workbench follows the build, so each change shows once it is compiled.

**A screen is given its data.** A screen that fetches its data, calls a service or opens the next screen itself cannot be a variant. One
that is given plain values (or a view model) and says what the user does can, and is easier to test:

```java
/** An order: shows the one it is given, and says when the user saves it. Fetching and saving are the app's. */
public final class OrderScreen extends BorderPane {
    public OrderScreen(Order order) { ... }
    public void setOnSave(EventHandler<ActionEvent> handler) { ... }
}
```

```java
ComponentSpec order = catalog.component("Screens", "Order").description("An order, to read and change.");
order.variantWith("Loaded", ctx -> {
    OrderScreen s = new OrderScreen(SampleOrders.usual());
    s.setOnSave(ctx.handler("save"));            // the Outputs tab shows each save
    return s;
});
order.variant("No lines yet", () -> new OrderScreen(SampleOrders.empty()));
order.variant("A long customer name", () -> new OrderScreen(SampleOrders.longName()));
order.variant("Could not load", () -> OrderScreen.failed("The server did not answer."));
```

**Where screens go.** Keep them in a module of their own that the app depends on, so the workbench shows them without the app's
services:

```
settings.gradle.kts    include("app", "screens", "workbench")
app/                   the main class, services, navigation: depends on screens
screens/               the screens, given their data: depends on the components
workbench/             a VariantSet per screen and the sample data: depends on screens
```

A screen grown in the workbench is promoted into `screens` (`abanicoPromote -Pto=../screens`), and its variants stay in the workbench.
Only a screen several apps share (sign in, settings) goes to a library.

**What the workbench does not show**: the way from one screen to the next, real data and its volumes. Try those in the running app.

**Pictures of a whole screen** change with any of its parts. Pin the sample data and the width, or turn pictures off and keep look
tests for the states that matter. A person looking at the screen in the workbench is the review either way.

## More to come

These are the workflows Abanico is built for today. Next: designers in the review, a library with many workbenches, and moving a component
that already exists into Abanico. [Tell us](https://github.com/vimagox/abanico/issues) how you work.
