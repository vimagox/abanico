# Building a component with Abanico

For people and AI agents. A component is built in a **workbench** (an app module that shows its variants in Abanico), checked there, looked
at by a person, and then **promoted** to its library. Commands are shown for Gradle (`./gradlew abanico<Command>`, with the
`co.vimagox.abanico` plugin) and for the command line (`abanico <command>`).

## 1. Start it

    ./gradlew abanicoNew -Pcomponent=Status/Badge -Ppackage=com.acme.badge

writes the component (`Badge.java`), its variants (`BadgeVariants.java`, listed in `META-INF/services`) and a test. One package per
component: what is in it is what is promoted.

In a library's own repository, where components are written in the library and the workbench holds only variants, name the library's
module once, in the workbench's build: `abanico { library.set("../library") }` (`--library` on the command line). Then the same command
writes the component, its style sheet and a test on JavaFX alone in the library, and its variants and a look test in the workbench.

## 2. Describe every variant

A variant is one state or intent the component has: empty, filled, disabled, an error, a long text, right to left. Name it for what it shows
and say why in its description. A variant that is used to check the component declares its **inputs** and **outputs**:

    badge.variantWith("Any text", ctx -> {
        Badge b = new Badge();
        b.textProperty().bind(ctx.text("Text", "in review"));      // an input
        ctx.input("Tone", b.toneProperty());                         // a property of its own, as an input
        b.setOnAction(ctx.handler("action"));                        // an output
        return b;
    });

- Every value the component reads is an input; every event it fires and value it gives is an output. A component whose inputs and outputs
  are all declared can be checked, and moved, on its own.
- A variant that moves (an animation): `.picture(false)`. One that shows a broken state on purpose: `.allow("contrast")`, and say why.
- `./gradlew abanicoManifest` writes every component, variant, input (kind, starting value, choices, range) and output as JSON
  (`build/abanico/manifest.json`): read it to know what is there.
- `./gradlew abanicoRender -Pvariant="Status/Badge/Any text" -Pset="Text=Late,Tone=WARNING"` writes the variant as a picture
  (`build/abanico/render.png`): look at it.

## 3. Test it

Tests make a variant with values of their own and read what it put out:

    VariantContext ctx = new VariantContext(spec).preset("Text", "Delete");
    Button b = (Button) FxStarter.call(() -> spec.create(ctx), 30);
    ...
    assertEquals(1, ctx.outputs("action").size());

## 4. Check it

    ./gradlew abanicoCheck          # or a test class with @RunWith(AbanicoRunner.class)

Every variant must build and lay out, keep the accessibility rules (a name for every button, a label for every field, contrast for text),
and be its approved picture. Fix what fails in the component or the variant: a label (`Label.setLabelFor`), an accessible text, a colour.
With `themes` and `textScales` set (`abanico { themes.put("Dark", ...); textScales.add(2.0) }`), the rules run again in each theme and at
each size: a finding says where (`[Dark] contrast`), and a text cut short at a larger size warns (`text-cut`).

## 5. A person looks at it

New pictures wait for a person: open the workbench in Abanico (with `.checks("src/test/abanico", "build/abanico")`), look at each variant
and its picture in the **Checks** tab, and **Approve** it. An agent does not approve pictures: it says which ones wait, and why they look
right. A picture that changed is a failure to understand, not to approve away.

A library that checks its looks in tests instead turns pictures off (`abanico { pictures.set(false) }`,
`@AbanicoChecks(pictures = false)`): then a person looks at the variants live in the workbench, and nothing waits for approval.
The workbench's tests then check each state's look from the styles JavaFX resolved, with `ResolvedLook` (`abanico-test`): the border,
fill and text colours of each state, and `ResolvedLook.assertLooksApart` so no two states look the same. They go in the workbench, not the
library, so the library depends on nothing but JavaFX.

Then the person accepts the whole component, when the workbench keeps acceptances (`.accepted("abanico/accepted.txt")`): its page has
**Accept**, and the tree marks it (a variant's **Compare** tab shows it in each theme, at twice the text and right to left, side by
side). The name kept is `-Dabanico.approver`, else the system's user name, and it is public with
`accepted.txt` and the exported catalog: set it to a name meant to be seen. An agent never accepts: it can write a list of the components to accept (`.toAccept(name, file)`, their
ids one a line) and say what is left (`acceptance`, or `./gradlew abanicoAccepted`). An acceptance keeps the look's fingerprint: a change
of the look makes it *changed since accepted* (the page names the variants that changed) until a person accepts it again, and `abanicoRequireAccepted` fails until then. Accepting is
not publishing; what it holds back is the repository's rule.

## 6. Promote it

In an app repository, the component moves from the workbench to its library. (In a library repository, where the component is already
written in the library and the workbench holds only variants, skip this step.)

    ./gradlew abanicoPromote -Ppackage=com.acme.badge -Pto=../acme-components -PdryRun=true

moves the component, its resources and tests to the library module once every variant passes and is approved; the variants stay in the
workbench, which then depends on the library. Without `dryRun`, it moves them. It refuses, and says why, when the component is not done.

A screen is built the same way: it is given its data and says what the user does, so each of its states is a variant on sample data.
It is promoted into the app's screens module, not into a library, unless several apps share it.

## With an AI agent

`./gradlew abanicoMcp` writes `build/abanico/mcp/abanico-mcp`, an MCP server for the project, and prints the lines to add to the agent's
MCP settings. Its tools are these steps: `guide`, `list_variants`, `manifest`, `render_variant` (a picture the agent can see),
`check_variants` (with pictures of what changed), `new_component`, `promote_component`, `acceptance` (it only reads) and `export_site`. It compiles the project before
each tool that reads it, and reads the classes again, so the agent sees its last edit. There is no tool to approve a picture or to accept a
component: a person does.

## Share it

    ./gradlew abanicoExport -Ptitle="Acme components"

writes the catalog as a static web site (`build/abanico/site`): every variant's picture, what its checks say, its inputs and outputs. Put it
anywhere that serves files.
