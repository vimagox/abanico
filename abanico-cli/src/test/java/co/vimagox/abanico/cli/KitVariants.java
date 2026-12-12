package co.vimagox.abanico.cli;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.VariantSet;
import javafx.scene.control.Label;

/** Another library's variants, as its variants jar would publish them: one shows, one throws. The checks leave both alone. */
public final class KitVariants implements VariantSet {
    @Override
    public void describe(Catalog catalog) {
        catalog.component("Fields", "KitField").variant("Plain", () -> new Label("kit"));
        catalog.component("Fields", "KitBroken").variant("Throws", () -> {
            throw new IllegalStateException("the library's own business");
        });
    }

    @Override
    public String library() {
        return "Kit";
    }
}
