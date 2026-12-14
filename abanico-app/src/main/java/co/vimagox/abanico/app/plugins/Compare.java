package co.vimagox.abanico.app.plugins;

import co.vimagox.abanico.VariantContext;
import co.vimagox.abanico.VariantSpec;
import co.vimagox.abanico.app.Plugin;
import co.vimagox.abanico.app.VariantStage;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The variant side by side in the conditions a person looks at before accepting it: as it starts, in each theme, with twice the text
 * and right to left. Each is the variant made again, with the inputs' values of the moment, in its condition from the start, as an app
 * starts in it. Its tiles are made when the panel is first shown, and again with Again.
 */
public final class Compare implements Plugin {
    private final Map<String, List<String>> themes;

    /** [themes]: each theme's name and its style sheets' URLs, as {@link Themes} takes them. */
    public Compare(Map<String, List<String>> themes) {
        this.themes = Collections.unmodifiableMap(new LinkedHashMap<>(themes));
    }

    @Override
    public String name() {
        return "Compare";
    }

    @Override
    public Node panel(VariantStage stage) {
        FlowPane tiles = new FlowPane(12, 12);
        tiles.getStyleClass().add("abanico-compare-tiles");
        Button again = new Button("Again");
        again.getStyleClass().add("abanico-link");
        again.setTooltip(new Tooltip("Make each again, with the inputs' values now"));
        again.setOnAction(e -> fill(tiles, stage));
        Label about = new Label("As it starts, in each theme, with twice the text and right to left: each made again in it");
        about.getStyleClass().add("abanico-muted");
        about.setWrapText(true);
        HBox head = new HBox(8, about, again);
        head.setAlignment(Pos.CENTER_LEFT);
        VBox panel = new VBox(8, head, tiles);
        panel.getStyleClass().add("abanico-compare");
        // made when first shown: a variant made four more times only for a person who looks
        panel.sceneProperty().addListener((o, was, now) -> {
            if (now != null && tiles.getChildren().isEmpty()) fill(tiles, stage);
        });
        return panel;
    }

    /** The conditions, in order: their names, and the sheets added, the text size and the direction of each. */
    List<Condition> conditions() {
        List<Condition> all = new ArrayList<>();
        all.add(new Condition("As it starts", Collections.<String>emptyList(), null, false));
        for (Map.Entry<String, List<String>> t : themes.entrySet()) all.add(new Condition(t.getKey(), t.getValue(), null, false));
        String twice = String.format(Locale.ROOT, "-fx-font-size: %.1fpx", Font.getDefault().getSize() * 2);
        all.add(new Condition("200% text", Collections.<String>emptyList(), twice, false));
        all.add(new Condition("Right to left", Collections.<String>emptyList(), null, true));
        return all;
    }

    private void fill(FlowPane tiles, VariantStage stage) {
        tiles.getChildren().clear();
        VariantSpec v = stage.variant();
        Map<String, Object> values = stage.context().values();
        for (Condition c : conditions()) {
            StackPane shown = new StackPane();
            shown.getStyleClass().addAll("root", "abanico-stage", "abanico-compare-stage");
            List<String> sheets = new ArrayList<>(stage.stylesheets());
            sheets.addAll(c.sheets);
            shown.getStylesheets().setAll(sheets);
            if (c.style != null) shown.setStyle(c.style);
            if (c.rtl) shown.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            shown.setAlignment(Pos.TOP_LEFT);
            try {
                shown.getChildren().add(v.create(new VariantContext(v).preset(values)));
            } catch (Throwable t) {
                Label failed = new Label("Does not build: " + t);
                failed.setWrapText(true);
                shown.getChildren().add(failed);
            }
            Label name = new Label(c.name);
            name.getStyleClass().add("abanico-compare-name");
            VBox tile = new VBox(4, name, shown);
            tile.getStyleClass().add("abanico-compare-tile");
            tile.setUserData(c.name);
            tiles.getChildren().add(tile);
        }
    }

    /** A condition a variant is compared in. */
    static final class Condition {
        final String name;
        final List<String> sheets;
        final String style;
        final boolean rtl;

        Condition(String name, List<String> sheets, String style, boolean rtl) {
            this.name = name;
            this.sheets = sheets;
            this.style = style;
            this.rtl = rtl;
        }
    }
}
