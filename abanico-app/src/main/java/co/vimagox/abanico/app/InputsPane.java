package co.vimagox.abanico.app;

import co.vimagox.abanico.Input;
import co.vimagox.abanico.VariantContext;
import javafx.beans.binding.Bindings;
import javafx.beans.property.Property;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/** A variant's inputs as controls: change one and the variant changes. Reset puts them back; Rebuild makes the variant again with them. */
final class InputsPane extends VBox {

    InputsPane(VariantContext context, Runnable rebuild) {
        super(8);
        getStyleClass().add("abanico-inputs");
        setStyle(Fonts.style(Fonts.TEXT));

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(6);
        ColumnConstraints names = new ColumnConstraints();
        names.setMinWidth(Region.USE_PREF_SIZE);
        ColumnConstraints controls = new ColumnConstraints();
        controls.setHgrow(Priority.ALWAYS);
        controls.setFillWidth(true);
        grid.getColumnConstraints().addAll(names, controls);
        int row = 0;
        for (Input<?> input : context.inputs()) {
            Label name = new Label(input.name());
            name.getStyleClass().add("abanico-input-name");
            Node control = control(input);
            control.getStyleClass().add("abanico-input");
            control.setId(id(input.name()));
            if (input.description() != null) {
                Tooltip tip = new Tooltip(input.description());
                name.setTooltip(tip);
            }
            if (input.property().isBound()) control.setDisable(true);
            grid.addRow(row++, name, control);
            GridPane.setFillWidth(control, true);
        }

        Button reset = new Button("Reset");
        reset.getStyleClass().add("abanico-link");
        reset.setOnAction(e -> context.reset());
        Button again = new Button("Rebuild");
        again.getStyleClass().add("abanico-link");
        again.setTooltip(new Tooltip("Make the variant again with these values: for an input it reads only once"));
        again.setOnAction(e -> rebuild.run());
        HBox actions = new HBox(4, reset, again);
        actions.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(grid, actions);
    }

    /** The id of an input's control, to look it up: {@code input-} and its name in lower case, a dash for anything else ("Button text": {@code input-button-text}). */
    static String id(String name) {
        return "input-" + name.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Node control(Input<?> input) {
        Property p = input.property();
        switch (input.kind()) {
            case TEXT: {
                TextField field = new TextField();
                field.textProperty().bindBidirectional(p);
                field.setMaxWidth(Double.MAX_VALUE);
                return field;
            }
            case BOOLEAN: {
                CheckBox box = new CheckBox();
                box.selectedProperty().bindBidirectional(p);
                return box;
            }
            case INTEGER:
            case NUMBER:
                return input.bounded() ? slider(input) : numberField(input);
            case CHOICE: {
                ChoiceBox<Object> choice = new ChoiceBox<>();
                choice.getItems().setAll(input.options());
                choice.valueProperty().bindBidirectional(p);
                return choice;
            }
            case COLOR: {
                ColorPicker picker = new ColorPicker((Color) input.get());
                picker.valueProperty().bindBidirectional(p);
                return picker;
            }
            default: {
                Label value = new Label();
                value.textProperty().bind(Bindings.createStringBinding(input::text, input.property()));
                value.getStyleClass().add("abanico-input-value");
                return value;
            }
        }
    }

    /** A slider from the input's least to greatest value, and the value beside it. */
    private static Node slider(Input<?> input) {
        boolean whole = input.kind() == Input.Kind.INTEGER;
        Slider slider = new Slider(input.min(), input.max(), ((Number) input.get()).doubleValue());
        if (whole) {
            slider.setBlockIncrement(1);
            slider.setMajorTickUnit(1);
            slider.setMinorTickCount(0);
            slider.setSnapToTicks(true);
        }
        Label value = new Label(input.text());
        value.getStyleClass().add("abanico-input-value");
        value.setMinWidth(40);
        boolean[] busy = new boolean[1];
        slider.valueProperty().addListener((o, was, now) -> {
            if (busy[0]) return;
            busy[0] = true;
            try {
                input.setValue(whole ? (Object) (int) Math.round(now.doubleValue()) : (Object) now.doubleValue());
            } finally {
                busy[0] = false;
            }
        });
        input.property().addListener((o, was, now) -> {
            value.setText(input.text());
            if (busy[0] || now == null) return;
            busy[0] = true;
            try {
                slider.setValue(((Number) now).doubleValue());
            } finally {
                busy[0] = false;
            }
        });
        HBox.setHgrow(slider, Priority.ALWAYS);
        HBox box = new HBox(8, slider, value);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    /** A field for any number: Enter, or leaving it, sets the value; what is not a number is put back. */
    private static Node numberField(Input<?> input) {
        TextField field = new TextField(input.text());
        field.setPrefColumnCount(8);
        Runnable commit = () -> {
            try {
                input.setValue(field.getText());
                field.getStyleClass().remove("abanico-input-error");
            } catch (IllegalArgumentException e) {
                if (!field.getStyleClass().contains("abanico-input-error")) field.getStyleClass().add("abanico-input-error");
            }
            field.setText(input.text());
        };
        field.setOnAction(e -> commit.run());
        field.focusedProperty().addListener((o, was, now) -> {
            if (!now) commit.run();
        });
        input.property().addListener((o, was, now) -> {
            if (!field.isFocused()) field.setText(input.text());
        });
        return field;
    }
}
