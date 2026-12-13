package co.vimagox.abanico.app;

import java.util.List;

import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.layout.Pane;

/**
 * The variants side by side, in as many columns as fit. Card i goes to column i modulo the columns, so a card keeps its
 * column when another folds, and each column stacks its own cards: a short card never waits for a tall one beside it.
 */
final class Fan extends Pane {

    private final double gap;

    Fan(double gap) {
        this.gap = gap;
    }

    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    @Override
    protected double computeMinWidth(double height) {
        Insets in = getInsets();
        return in.getLeft() + cardWidth() + in.getRight();
    }

    @Override
    protected double computePrefWidth(double height) {
        return computeMinWidth(height);
    }

    @Override
    protected double computePrefHeight(double width) {
        Insets in = getInsets();
        double[] tops = stack(width < 0 ? getWidth() : width, false);
        double tallest = 0;
        for (double t : tops) tallest = Math.max(tallest, t);
        return in.getTop() + tallest + in.getBottom();
    }

    @Override
    protected void layoutChildren() {
        stack(getWidth(), true);
    }

    /** Places the cards in their columns (when [place]) and gives each column's height. */
    private double[] stack(double width, boolean place) {
        Insets in = getInsets();
        List<Node> cards = getManagedChildren();
        double w = cardWidth();
        int columns = (int) Math.max(1, Math.floor((width - in.getLeft() - in.getRight() + gap) / (w + gap)));
        columns = Math.max(1, Math.min(columns, cards.size()));
        double[] heights = new double[columns];
        for (int i = 0; i < cards.size(); i++) {
            Node card = cards.get(i);
            int column = i % columns;
            double h = card.prefHeight(w);
            if (place) {
                card.resizeRelocate(snapPosition(in.getLeft() + column * (w + gap)), snapPosition(in.getTop() + heights[column]),
                        snapSize(w), snapSize(h));
            }
            heights[column] += h + gap;
        }
        for (int c = 0; c < columns; c++) heights[c] = Math.max(0, heights[c] - gap);
        return heights;
    }

    private double cardWidth() {
        double w = 0;
        for (Node card : getManagedChildren()) w = Math.max(w, card.prefWidth(-1));
        return w;
    }
}
