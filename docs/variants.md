# Variants, inputs and outputs

A **component** is described by its **variants**: each is one named state or intent of it, made fresh each time it is shown. This page is
the API for describing them.

## A component and its variants

```java
public final class BadgeVariants implements VariantSet {
    @Override
    public void describe(Catalog catalog) {
        ComponentSpec badge = catalog.component("Status", "Badge")
                .description("A word in a pill that says how something is.");

        badge.variant("Tones", () -> new HBox(8, new Badge("ok", Tone.GOOD), new Badge("late", Tone.WARNING)))
             .description("One of each tone, side by side.");

        badge.variant("Disabled", () -> {
            Badge b = new Badge("off");
            b.setDisable(true);
            return b;
        });

        badge.variant(new BadgeLong());   // a variant that is a class of its own
    }
}
```

- A **component** has a path (its place in the tree; the last part is its name) and a description.
- A **variant** is a factory that makes a new node each time it is shown. A short one is a lambda; a longer one is a class that implements
  `Variant`. Its Source tab shows the code that makes it, the lambda's body or the class's `getComponent`, and the file it is in with
  **Whole file**. (The file alone when that code cannot be told apart, as when the variant's title is not written as a literal.)
- A **catalog** holds them all. Register each `VariantSet` in `META-INF/services/co.vimagox.abanico.VariantSet` (one class name a line),
  and `Catalog.discover()` finds them. `abanicoNew` does it for you.

Name a variant for what it shows ("Long label", "Disabled", "Right to left"), and say why it is there in its description.

## Inputs and outputs

A variant made with `variantWith` gets a `VariantContext`, where it declares what the component reads (its **inputs**) and what it puts
out (its **outputs**). A component whose inputs and outputs are all declared can be checked, rendered with any values, and moved to a
library on its own.

```java
button.variantWith("Clicks", ctx -> {
    Button b = new Button();
    b.textProperty().bind(ctx.text("Text", "Save"));         // an input Abanico makes
    b.disableProperty().bind(ctx.bool("Disabled", false));
    ctx.input("Default", b.defaultButtonProperty());           // a property of the node's own, as an input
    b.setOnAction(ctx.handler("action"));                      // each click, as an output
    return b;
});

slider.variantWith("Volume", ctx -> {
    Slider s = new Slider(0, 11, 5);
    ctx.input("Value", s.valueProperty(), 0, 11);              // a number in a range: a slider
    ctx.watch("value", s.valueProperty());                     // every change, as an output
    return s;
});
```

| Inputs | |
|---|---|
| `text`, `bool`, `integer`, `number` | a value of that kind; `integer` and `number` take a range too |
| `choice` | one of an enum's values, or of a list |
| `color` | a colour |
| `input(name, property)` | a property the node already has; its kind is its value's |

| Outputs | |
|---|---|
| `handler(name)` | an `EventHandler`: each event |
| `output(name)` | a `Consumer`: each value given to it |
| `watch(name, observable)` | each change of a value |
| `emit(name, value)` | one value, now |

In the window, each input is a control in the card's **Inputs** tab (**Reset** puts the values back; **Rebuild** makes the variant again
with them, for a value it reads only once), and the **Outputs** tab logs each output with the time since the variant was made. A class
variant overrides `getComponent(VariantContext)` instead of `getComponent()`.

## In tests

Make a variant with values of your own, and read what it put out:

```java
VariantSpec spec = new Catalog().add(new ButtonVariants()).findVariant("Input/Button/Clicks");
VariantContext ctx = new VariantContext(spec).preset("Text", "Delete").preset("Disabled", false);
Button b = FxStarter.call(() -> (Button) spec.create(ctx), 30);   // on the JavaFX thread
FxStarter.call(() -> { b.fire(); return null; }, 30);
assertEquals(1, ctx.outputs("action").size());
```

The command line and agents set the same values by name: `abanicoRender -Pvariant=... -Pset="Text=Delete,Disabled=true"`.

## Variants that are different

- A variant that **moves** (an animation, an indeterminate progress bar): `.picture(false)`. It is still checked, but not pictured.
- A variant that breaks an accessibility rule **on purpose** (it shows what not to do): `.allow("contrast")`, and say why in its
  description.
