package co.vimagox.abanico.cli;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import co.vimagox.abanico.VariantSet;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/** Variants the CLI's tests read: one with inputs and outputs, one that throws. */
public final class FixtureVariants implements VariantSet {
    public enum Tone { CALM, LOUD }

    @Override
    public void describe(Catalog catalog) {
        ComponentSpec field = catalog.component("Fixture", "Field").description("A labelled button.");
        field.variantWith("Live", ctx -> {
            Label label = new Label();
            label.textProperty().bind(ctx.text("Text", "Hello"));
            ctx.choice("Tone", Tone.CALM);
            label.prefWidthProperty().bind(ctx.number("Width", 120, 40, 400));
            label.disableProperty().bind(ctx.bool("Disabled", false));
            Button b = new Button("Go");
            b.setOnAction(ctx.handler("action"));
            return new VBox(4, label, b);
        }).description("Its inputs and outputs.");
        catalog.component("Fixture", "Broken").variant("Throws", () -> {
            throw new IllegalStateException("on purpose");
        });
    }
}
