package co.vimagox.abanico.app;

import javafx.scene.control.MenuButton;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;

import java.util.List;
import java.util.function.Consumer;

/** Controls in Abanico's look for a {@link Plugin}'s toolbar tool. */
public final class Tool {
    private Tool() {}

    /** A button that shows {@code label: chosen} and opens [options]; [picked] is told the one picked. */
    public static MenuButton choice(String label, List<String> options, String chosen, Consumer<String> picked) {
        MenuButton button = new MenuButton();
        button.getStyleClass().add("abanico-tool");
        button.setStyle(Fonts.style(Fonts.TEXT));
        ToggleGroup group = new ToggleGroup();
        String start = options.contains(chosen) ? chosen : options.get(0);
        for (String option : options) {
            RadioMenuItem item = new RadioMenuItem(option);
            item.setToggleGroup(group);
            item.setSelected(option.equals(start));
            item.setOnAction(e -> {
                button.setText(label + ": " + option);
                picked.accept(option);
            });
            button.getItems().add(item);
        }
        button.setText(label + ": " + start);
        return button;
    }

    /** A button that is on or off; [changed] is told each change. */
    public static ToggleButton toggle(String label, boolean on, Consumer<Boolean> changed) {
        ToggleButton button = new ToggleButton(label);
        button.getStyleClass().add("abanico-toggle");
        button.setStyle(Fonts.style(Fonts.TEXT));
        button.setSelected(on);
        button.selectedProperty().addListener((o, was, now) -> changed.accept(now));
        return button;
    }
}
