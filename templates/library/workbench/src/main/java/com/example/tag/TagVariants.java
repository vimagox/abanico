package com.example.tag;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import co.vimagox.abanico.VariantSet;
import javafx.scene.layout.HBox;

/** Tag's variants: every tone, and any text in any tone. Listed in META-INF/services. */
public final class TagVariants implements VariantSet {

    /** The library's name: another workbench that has these variants from a jar shows them in a group of that name. */
    @Override
    public String library() {
        return "Example components";
    }

    @Override
    public void describe(Catalog catalog) {
        ComponentSpec tag = catalog.component("Status", "Tag")
                .description("A short word about the state of something, in a coloured box. The tone says how much it matters; "
                        + "the word says what it is.");

        tag.variant("Tones", () -> new HBox(8,
                new Tag("Draft"),
                new Tag("New", Tag.Tone.INFO),
                new Tag("Late", Tag.Tone.WARNING),
                new Tag("Failed", Tag.Tone.ERROR)))
                .description("Every tone side by side: neutral, info, warning and error.");

        tag.variantWith("Any text", ctx -> {
            Tag node = new Tag();
            node.textProperty().bind(ctx.text("Text", "Waiting for review"));
            node.toneProperty().bind(ctx.choice("Tone", Tag.Tone.INFO));
            return node;
        }).description("A longer text, in the tone chosen: the box grows with its word.");
    }
}
