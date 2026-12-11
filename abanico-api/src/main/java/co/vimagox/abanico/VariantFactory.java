package co.vimagox.abanico;

import javafx.scene.Node;

/**
 * Makes a variant's node from a {@link VariantContext}, where it declares its inputs and outputs:
 *
 * <pre>{@code
 * badge.variantWith("Any text", ctx -> {
 *     Badge b = new Badge();
 *     b.textProperty().bind(ctx.text("Text", "ready"));
 *     ctx.input("Tone", b.toneProperty());
 *     return b;
 * });
 * }</pre>
 */
@FunctionalInterface
public interface VariantFactory {
    Node create(VariantContext context);
}
