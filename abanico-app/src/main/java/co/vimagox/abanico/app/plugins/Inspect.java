package co.vimagox.abanico.app.plugins;

import co.vimagox.abanico.app.Plugin;
import co.vimagox.abanico.app.VariantStage;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.control.Labeled;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * A panel under each variant that tells what the pointer is over while it is open: its place in the variant, id, style classes, pseudo-classes
 * (hover, pressed, focused...), size and inline style. The node is outlined on the stage. Hold the pointer still to read it.
 */
public final class Inspect implements Plugin {
    static final Color HIGHLIGHT = Color.web("#9B2C8F");

    @Override
    public String name() {
        return "Inspect";
    }

    @Override
    public Node panel(VariantStage stage) {
        TextArea text = new TextArea("Point at the variant.");
        text.setEditable(false);
        text.setPrefRowCount(7);
        text.setWrapText(true);
        text.getStyleClass().addAll("abanico-source", "abanico-inspect");
        text.setStyle("-fx-font-family: 'JetBrains Mono', 'SF Mono', Menlo, Consolas, monospace;");
        Rectangle mark = new Rectangle();
        mark.setFill(Color.web("#9B2C8F", 0.08));
        mark.setStroke(HIGHLIGHT);
        mark.setStrokeWidth(1.5);
        mark.setManaged(false);
        mark.getStyleClass().add("abanico-inspect-mark");
        stage.stage().addEventFilter(MouseEvent.MOUSE_MOVED, e -> {
            if (text.getScene() == null || stage.node() == null) return;
            Node target = e.getPickResult().getIntersectedNode();
            if (target == null || !within(target, stage.node())) return;
            text.setText(describe(target, stage.node()));
            Pane overlay = stage.overlay();
            Bounds b = overlay.sceneToLocal(target.localToScene(target.getLayoutBounds()));
            mark.setX(b.getMinX());
            mark.setY(b.getMinY());
            mark.setWidth(b.getWidth());
            mark.setHeight(b.getHeight());
            if (!overlay.getChildren().contains(mark)) overlay.getChildren().add(mark);
        });
        stage.stage().addEventFilter(MouseEvent.MOUSE_EXITED, e -> {
            if (stage.stage().getChildren().contains(stage.overlay())) stage.overlay().getChildren().remove(mark);
        });
        // the mark goes with the panel
        text.sceneProperty().addListener((o, was, now) -> {
            if (now == null) stage.overlay().getChildren().remove(mark);
        });
        return text;
    }

    private static boolean within(Node n, Node root) {
        for (Node at = n; at != null; at = at.getParent()) if (at == root) return true;
        return false;
    }

    /** What [n] is, for the panel: its path from the variant's node, then what it has. */
    public static String describe(Node n, Node root) {
        List<String> path = new ArrayList<>();
        for (Node at = n; at != null; at = at.getParent()) {
            path.add(name(at));
            if (at == root) break;
        }
        Collections.reverse(path);
        StringBuilder b = new StringBuilder(String.join(" › ", path));
        if (n.getId() != null) b.append("\nid        #").append(n.getId());
        b.append("\nclasses   ").append(n.getStyleClass().isEmpty() ? "-" : "." + String.join(" .", n.getStyleClass()));
        List<String> states = new ArrayList<>();
        for (PseudoClass p : n.getPseudoClassStates()) states.add(":" + p.getPseudoClassName());
        Collections.sort(states);
        b.append("\nstates    ").append(states.isEmpty() ? "-" : String.join(" ", states));
        Bounds l = n.getLayoutBounds();
        b.append(String.format(Locale.ROOT, "\nsize      %.1f × %.1f  at %.1f, %.1f", l.getWidth(), l.getHeight(), n.getLayoutX(), n.getLayoutY()));
        if (n instanceof Labeled && ((Labeled) n).getText() != null) b.append("\ntext      \"").append(((Labeled) n).getText()).append('"');
        if (n instanceof TextInputControl) b.append("\ntext      \"").append(((TextInputControl) n).getText()).append('"');
        if (n.getStyle() != null && !n.getStyle().isEmpty()) b.append("\nstyle     ").append(n.getStyle());
        return b.toString();
    }

    private static String name(Node n) {
        String type = n.getClass().getSimpleName();
        if (type.isEmpty()) type = n.getClass().getSuperclass().getSimpleName();
        StringBuilder s = new StringBuilder(type);
        if (n.getId() != null) s.append('#').append(n.getId());
        return s.toString();
    }
}
