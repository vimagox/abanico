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
 * The samples' variants, registered in {@code META-INF/services/co.vimagox.abanico.VariantSet}. Lambdas for short variants, a class
 * for a longer one ({@link BadgeLong}): the Source tab shows the code that makes each.
 */
public final class SampleVariants implements VariantSet {

    /** [field] under a label for it: what a screen reader says it is. */
    private static VBox labelled(String text, javafx.scene.control.Control field) {
        javafx.scene.control.Label label = new javafx.scene.control.Label(text);
        label.setLabelFor(field);
        return new VBox(4, label, field);
    }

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
        // it cuts its text on purpose, so a text cut short at a larger size is no finding
        badge.variant(new BadgeLong()).allow(co.vimagox.abanico.check.Accessibility.TEXT_CUT);
        badge.variantWith("Any text", ctx -> {
            Badge b = new Badge("");
            b.textProperty().bind(ctx.text("Text", "in review"));
            ctx.input("Tone", b.toneProperty()).description("What the badge says about the thing it labels");
            return b;
        }).description("Its inputs as controls: change the text and the tone in the Inputs tab.").minHeight(60);

        ComponentSpec field = catalog.component("Samples", "Input", "TextField")
                .description("JavaFX's own text field, under the samples' style sheet.");
        field.variant("Empty", () -> {
            TextField f = new TextField();
            f.setPromptText("Your name");
            return f;
        }).description("The prompt names it while it is empty.").minHeight(60);
        field.variant("Filled", () -> labelled("Name", new TextField("Ada Lovelace")))
                .description("With a label for it, which a screen reader says.").minHeight(60);
        field.variant("Disabled", () -> {
            TextField f = new TextField("Read only");
            f.setDisable(true);
            return labelled("Account", f);
        }).description("Shown while there is nothing the person can change.").minHeight(60);

        ComponentSpec button = catalog.component("Samples", "Input", "Button")
                .description("JavaFX's own button. Its clicks are its output.");
        button.variantWith("Clicks", ctx -> {
            Button b = new Button();
            b.textProperty().bind(ctx.text("Text", "Save"));
            b.disableProperty().bind(ctx.bool("Disabled", false));
            b.defaultButtonProperty().bind(ctx.bool("Default", true));
            b.setOnAction(ctx.handler("action"));
            return b;
        }).description("Click it: each click is in the Outputs tab.").minHeight(60);

        ComponentSpec slider = catalog.component("Samples", "Input", "Slider");
        slider.variant("With ticks", () -> {
            Slider s = new Slider(0, 100, 40);
            s.setAccessibleText("Level");
            s.setShowTickMarks(true);
            s.setShowTickLabels(true);
            s.setMajorTickUnit(25);
            return s;
        }).minHeight(80);
        slider.variantWith("Volume", ctx -> {
            Slider s = new Slider(0, 11, 5);
            s.setAccessibleText("Volume");
            s.setShowTickMarks(true);
            s.setMajorTickUnit(1);
            s.setMinorTickCount(0);
            s.setSnapToTicks(true);
            ctx.input("Value", s.valueProperty(), 0, 11);
            s.disableProperty().bind(ctx.bool("Disabled", false));
            ctx.watch("value", s.valueProperty());
            return s;
        }).description("A property of the slider's own as an input, and its every change as an output.").minHeight(60);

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
        progress.variant("Indeterminate", () -> new ProgressBar(-1)).description("While the length of the work is not known.").minHeight(60)
                .picture(false);
        progress.variant("Broken", () -> {
            throw new IllegalStateException("A variant that throws shows what it threw, here and in the Console");
        }).description("Shows how Abanico reports a variant that fails to build.").minHeight(60);
    }
}
