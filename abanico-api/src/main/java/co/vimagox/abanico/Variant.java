package co.vimagox.abanico;

import javafx.scene.Node;

/**
 * One variant of a component, as a class of its own: a named intent or state ("Disabled", "A long label", "An error"). The variant's
 * Source tab shows its {@code getComponent}, and the whole class when asked, so a variant that is a class is also an example to copy.
 *
 * <p>Register it with {@link ComponentSpec#variant(Variant)}. A variant that is a few lines is shorter as a lambda:
 * {@link ComponentSpec#variant(String, java.util.function.Supplier)}.
 *
 * <p>Implement {@link #getComponent()}, or {@link #getComponent(VariantContext)} for a variant with inputs and outputs.
 */
public interface Variant {

    /** The variant's name, as the fan and the tree show it. */
    String getTitle();

    /** What the variant shows and why, in a sentence or two; {@code null} for none. */
    default String getDescription() {
        return null;
    }

    /** A new instance of the component in this variant. Called each time the variant is shown, so it must not reuse a node. */
    default Node getComponent() {
        throw new UnsupportedOperationException(getClass().getName() + " implements neither getComponent() nor getComponent(VariantContext)");
    }

    /** Like {@link #getComponent()}, with a context to declare the variant's inputs and outputs in. By default, {@link #getComponent()}. */
    default Node getComponent(VariantContext context) {
        return getComponent();
    }

    /** The least height, in pixels, the variant is given. */
    default int getMinHeight() {
        return 200;
    }
}
