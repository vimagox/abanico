package co.vimagox.abanico.app.plugins;

import co.vimagox.abanico.app.Plugin;
import co.vimagox.abanico.app.PluginHost;
import co.vimagox.abanico.app.Tool;
import co.vimagox.abanico.app.VariantStage;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeType;

/** A hairline around every region of a variant (its layout bounds, padding included), to see how it is laid out. */
public final class Outlines implements Plugin {
    static final Color LINE = Color.web("#F2465B", 0.75);
    private static final String KEY = "abanico.outlines";
    private PluginHost host;
    private boolean on;

    @Override
    public String name() {
        return "Outlines";
    }

    @Override
    public void init(PluginHost host) {
        this.host = host;
        on = Boolean.parseBoolean(host.get("on", "false"));
    }

    @Override
    public Node toolbar(PluginHost host) {
        return Tool.toggle("Outlines", on, now -> {
            on(now);
            host.refresh();
        });
    }

    public boolean on() {
        return on;
    }

    /** Draws the outlines, or not. Kept between runs. */
    public void on(boolean on) {
        this.on = on;
        if (host != null) host.put("on", String.valueOf(on));
    }

    @Override
    public void apply(VariantStage stage) {
        Watch watch = (Watch) stage.stage().getProperties().get(KEY);
        if (watch != null && (watch.node != stage.node() || !on)) {
            watch.stop();
            stage.stage().getProperties().remove(KEY);
            watch = null;
        }
        if (!on || stage.node() == null) return;
        if (watch == null) {
            watch = new Watch(stage);
            stage.stage().getProperties().put(KEY, watch);
        }
        watch.draw();
    }

    /** Draws the outlines of one node, again after each layout of it. */
    private static final class Watch {
        final VariantStage stage;
        final Node node;
        final Pane overlay;
        final InvalidationListener redraw;
        boolean queued;

        Watch(VariantStage stage) {
            this.stage = stage;
            this.node = stage.node();
            this.overlay = stage.overlay();
            this.redraw = o -> later();
            stage.stage().widthProperty().addListener(redraw);
            stage.stage().heightProperty().addListener(redraw);
            if (node instanceof Parent) ((Parent) node).needsLayoutProperty().addListener(redraw);
        }

        void later() {
            if (queued) return;
            queued = true;
            Platform.runLater(() -> {
                queued = false;
                draw();
            });
        }

        void draw() {
            overlay.getChildren().removeIf(n -> n.getStyleClass().contains("abanico-outline"));
            outline(node);
        }

        void outline(Node n) {
            if (!n.isVisible()) return;
            if (n instanceof Region) {
                Bounds b = overlay.sceneToLocal(n.localToScene(n.getLayoutBounds()));
                if (b != null && b.getWidth() > 0 && b.getHeight() > 0) {
                    Rectangle r = new Rectangle(b.getMinX(), b.getMinY(), b.getWidth(), b.getHeight());
                    r.setFill(null);
                    r.setStroke(LINE);
                    r.setStrokeType(StrokeType.INSIDE);
                    r.setStrokeWidth(1);
                    r.setManaged(false);
                    r.getStyleClass().add("abanico-outline");
                    overlay.getChildren().add(r);
                }
            }
            if (n instanceof Parent) {
                for (Node child : ((Parent) n).getChildrenUnmodifiable()) outline(child);
            }
        }

        void stop() {
            stage.stage().widthProperty().removeListener(redraw);
            stage.stage().heightProperty().removeListener(redraw);
            if (node instanceof Parent) ((Parent) node).needsLayoutProperty().removeListener(redraw);
            overlay.getChildren().removeIf(n -> n.getStyleClass().contains("abanico-outline"));
        }
    }
}
