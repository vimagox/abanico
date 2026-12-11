package co.vimagox.abanico.samples;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import co.vimagox.abanico.VariantSet;
import co.vimagox.abanico.samples.badge.Badge;
import co.vimagox.abanico.samples.badge.BadgeLong;
import javafx.scene.control.Button;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * The samples' variants, registered in {@code META-INF/services/co.vimagox.abanico.VariantSet}. Lambdas for short variants (the Source tab
 * shows this file), a class for a longer one ({@link BadgeLong}).
 */
public final class SampleVariants implements VariantSet {

    @Override
    public void describe(Catalog catalog) {
        ComponentSpec badge = catalog.component("Samples", "Status", "Badge")
                .description("A word in a pill that says how something is: neutral, good, a warning or bad.");
        badge.variant("Tones", () -> {
            HBox row = new HBox(8);
            for (Badge.Tone t : Badge.Tone.values()) row.getChildren().add(new Badge(t.name().toLowerCase(java.util.Locale.ROOT), t));
            return row;
        }).description("One of each tone, side by side.").minHeight(60);
        badge.variant("On a button", () -> {
            Button b = new Button("Inbox");
            b.setGraphic(new Badge("3", Badge.Tone.BAD));
            b.setContentDisplay(javafx.scene.control.ContentDisplay.RIGHT);
            return b;
        }).minHeight(60);
        badge.variant(new BadgeLong());

        ComponentSpec field = catalog.component("Samples", "Input", "TextField")
                .description("JavaFX's own text field, under the samples' style sheet.");
        field.variant("Empty", () -> {
            TextField f = new TextField();
            f.setPromptText("Your name");
            return f;
        }).minHeight(60);
        field.variant("Filled", () -> new TextField("Ada Lovelace")).minHeight(60);
        field.variant("Disabled", () -> {
            TextField f = new TextField("Read only");
            f.setDisable(true);
            return f;
        }).description("Shown while there is nothing the person can change.").minHeight(60);

        ComponentSpec slider = catalog.component("Samples", "Input", "Slider");
        slider.variant("With ticks", () -> {
            Slider s = new Slider(0, 100, 40);
            s.setShowTickMarks(true);
            s.setShowTickLabels(true);
            s.setMajorTickUnit(25);
            return s;
        }).minHeight(80);

        ComponentSpec progress = catalog.component("Samples", "Status", "ProgressBar");
        progress.variant("Steps", () -> {
            VBox box = new VBox(8);
            for (double d : new double[] {0, 0.25, 0.5, 1}) {
                ProgressBar p = new ProgressBar(d);
                p.setMaxWidth(Double.MAX_VALUE);
                box.getChildren().add(p);
            }
            return box;
        }).minHeight(110);
        progress.variant("Indeterminate", () -> new ProgressBar(-1)).description("While the length of the work is not known.").minHeight(60);
        progress.variant("Broken", () -> {
            throw new IllegalStateException("A variant that throws shows what it threw, here and in the Console");
        }).description("Shows how Abanico reports a variant that fails to build.").minHeight(60);
    }
}
