package co.vimagox.abanico;

import javafx.scene.Node;

import java.util.Objects;

/** One variant of a {@link ComponentSpec}: its title, description and the factory that makes its node, with its inputs and outputs. */
public final class VariantSpec {
    private final ComponentSpec component;
    private final String title;
    private final VariantFactory factory;
    private String description;
    private int minHeight = 200;
    private Class<?> source;
    private boolean picture = true;
    private final java.util.Set<String> allowed = new java.util.LinkedHashSet<>();

    VariantSpec(ComponentSpec component, String title, VariantFactory factory) {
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

    /** The class whose file the Source tab reads the variant's code from: the variant's own class, or the set that described it; {@code null} for none. */
    public Class<?> source() {
        return source;
    }

    public VariantSpec source(Class<?> source) {
        this.source = source;
        return this;
    }

    /** Whether the checks compare its picture with the approved one. On by default; off for a variant that moves (an animation). */
    public boolean picture() {
        return picture;
    }

    public VariantSpec picture(boolean picture) {
        this.picture = picture;
        return this;
    }

    /**
     * Lets the variant break the accessibility rules [rules] ({@code "contrast"}, {@code "name"}, {@code "label"}, {@code "target-size"}):
     * for one that shows a state on purpose. Say why in its description.
     */
    public VariantSpec allow(String... rules) {
        allowed.addAll(java.util.Arrays.asList(rules));
        return this;
    }

    /** The accessibility rules it may break. */
    public java.util.Set<String> allowed() {
        return java.util.Collections.unmodifiableSet(allowed);
    }

    /** {@code component path / title}, unique in a catalog. */
    public String id() {
        return component.id() + "/" + title;
    }

    /** A new node of the variant, with a context of its own. Throws what the factory throws. */
    public Node create() {
        return create(new VariantContext(this));
    }

    /** A new node of the variant, made with [context] (preset it to show the variant with other input values). Throws what the factory throws. */
    public Node create(VariantContext context) {
        Node node = factory.create(context);
        if (node == null) throw new IllegalStateException("Variant " + id() + " made no node");
        return node;
    }

    @Override
    public String toString() {
        return id();
    }
}
