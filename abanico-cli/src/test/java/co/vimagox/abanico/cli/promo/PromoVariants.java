package co.vimagox.abanico.cli.promo;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.VariantSet;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

/** The variants of a component that promote's test moves: described in the package promo. */
public final class PromoVariants implements VariantSet {
    @Override
    public void describe(Catalog catalog) {
        catalog.component("Promo", "Box").variant("Plum", () -> new Rectangle(30, 20, Color.web("#9B2C8F")));
    }
}
