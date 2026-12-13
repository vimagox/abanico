package co.vimagox.abanico.app;

import javafx.scene.Node;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/** The app's few icons: strokes on a 16 px square, coloured by {@code abanico.css} ({@code .abanico-icon}). */
final class Icons {
    private Icons() {
    }

    /** Points right; a folded card's. Turned down by the sheet when the card is open. */
    static Node chevron() {
        return icon("M6 3.5 L10.5 8 L6 12.5");
    }

    /** Two arrows meeting: fold every card to its title. */
    static Node foldAll() {
        return icon("M4 2.5 L8 6 L12 2.5 M4 13.5 L8 10 L12 13.5");
    }

    /** Two arrows parting: open every card. */
    static Node unfoldAll() {
        return icon("M4 6 L8 2.5 L12 6 M4 10 L8 13.5 L12 10");
    }

    /** Titles above and below one open card: one card open at a time. */
    static Node oneAtATime() {
        return icon("M2 2.5 H14 M2 5.5 H14 V10.5 H2 Z M2 13.5 H14");
    }

    private static Node icon(String path) {
        SVGPath p = new SVGPath();
        p.setContent(path);
        p.getStyleClass().add("abanico-icon");
        p.setStrokeWidth(1.5);
        p.setStrokeLineCap(StrokeLineCap.ROUND);
        p.setStrokeLineJoin(StrokeLineJoin.ROUND);
        // the stroke reaches past the path: a fixed box keeps the buttons the same size
        javafx.scene.layout.StackPane box = new javafx.scene.layout.StackPane(p);
        box.setMinSize(16, 16);
        box.setPrefSize(16, 16);
        box.setMaxSize(16, 16);
        box.getStyleClass().add("abanico-icon-box");
        return box;
    }
}
