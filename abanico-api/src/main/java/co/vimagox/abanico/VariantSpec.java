package co.vimagox.abanico;

import javafx.scene.Node;

import java.util.Objects;
import java.util.function.Supplier;

/** One variant of a {@link ComponentSpec}: its title, description and the factory that makes its node. */
public final class VariantSpec {
    private final ComponentSpec component;
    private final String title;
    private final Supplier<? extends Node> factory;
    private String description;
    private int minHeight = 200;
    private Class<?> source;

    VariantSpec(ComponentSpec component, String title, Supplier<? extends Node> factory) {
        this.component = component;
        this.title = Objects.requireNonNull(title, "title");
        this.factory = Objects.requireNonNull(factory, "factory");
    }

    /** The component this is a variant of. */
    public ComponentSpec component() {
        return component;
    }

    public String title() {
        return title;
    }

    /** What the variant shows and why; {@code null} for none. */
    public String description() {
        return description;
    }

    public VariantSpec description(String description) {
        this.description = description;
        return this;
    }

    /** The least height, in pixels, the variant is given. */
    public int minHeight() {
        return minHeight;
    }

    public VariantSpec minHeight(int minHeight) {
        this.minHeight = minHeight;
        return this;
    }

    /** The class whose source the Source tab shows: the variant's own class, or the set that described it; {@code null} for none. */
    public Class<?> source() {
        return source;
    }

    public VariantSpec source(Class<?> source) {
        this.source = source;
        return this;
    }

    /** {@code component path / title}, unique in a catalog. */
    public String id() {
        return component.id() + "/" + title;
    }

    /** A new node of the variant. Throws what the factory throws. */
    public Node create() {
        Node node = factory.get();
        if (node == null) throw new IllegalStateException("Variant " + id() + " made no node");
        return node;
    }

    @Override
    public String toString() {
        return id();
    }
}
