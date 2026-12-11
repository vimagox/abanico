package co.vimagox.abanico.app;

import co.vimagox.abanico.VariantContext;
import co.vimagox.abanico.VariantSpec;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Where a variant is shown, as a {@link Plugin} sees it: the stage (a {@code root} with the components' style sheets only), the variant's node
 * on it, the context it was made with, and a layer above it to draw on.
 */
public final class VariantStage {
    private final VariantCard card;
    private final StackPane stage;
    private final List<String> stylesheets;
    private final Map<String, String> styles = new LinkedHashMap<>();
    private Pane overlay;

    VariantStage(VariantCard card, StackPane stage, List<String> stylesheets) {
        this.card = card;
        this.stage = stage;
        this.stylesheets = Collections.unmodifiableList(stylesheets);
    }

    public VariantSpec variant() {
        return card.variant();
    }

    /** The context the variant's node was made with: its inputs and outputs. */
    public VariantContext context() {
        return card.context();
    }

    /** The variant's node, or {@code null} when it failed to build. */
    public Node node() {
        return card.component();
    }

    /** What the variant threw while being built, or {@code null}. */
    public Throwable failure() {
        return card.failure();
    }

    /** The stage: change its size, orientation or style sheets; its children are Abanico's. */
    public StackPane stage() {
        return stage;
    }

    /** The components' style sheets the stage starts with (a theme adds to them). */
    public List<String> stylesheets() {
        return stylesheets;
    }

    /**
     * Sets the part [key] of the stage's inline style to [css] ({@code null} removes it), so plugins that style the stage leave each other's
     * parts alone.
     */
    public void style(String key, String css) {
        if (css == null) styles.remove(key); else styles.put(key, css);
        StringBuilder all = new StringBuilder();
        for (String s : styles.values()) all.append(s.trim().endsWith(";") ? s.trim() : s.trim() + ";").append(' ');
        stage.setStyle(all.toString().trim());
    }

    /** A layer above the variant, the stage's size, that takes no mouse events: for outlines and highlights. Made when first asked for. */
    public Pane overlay() {
        if (overlay == null) {
            overlay = new Pane();
            overlay.setMouseTransparent(true);
            overlay.getStyleClass().add("abanico-overlay");
            overlay.setMinSize(0, 0);
            overlay.setPrefSize(0, 0);
        }
        if (!stage.getChildren().contains(overlay)) stage.getChildren().add(overlay);
        else if (stage.getChildren().get(stage.getChildren().size() - 1) != overlay) overlay.toFront();
        return overlay;
    }

    /** Makes the variant again, keeping its inputs' values. */
    public void rebuild() {
        card.rebuild();
    }

    @Override
    public String toString() {
        return "VariantStage[" + variant().id() + "]";
    }
}
