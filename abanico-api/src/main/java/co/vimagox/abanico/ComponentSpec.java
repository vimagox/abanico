package co.vimagox.abanico;

import javafx.scene.Node;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * A component in a {@link Catalog}: where it sits in the tree (its path, whose last part is its name), what it is, and its variants in the order
 * they were added.
 */
public final class ComponentSpec {
    private final Catalog catalog;
    private final List<String> path;
    private final List<VariantSpec> variants = new ArrayList<>();
    private String description;
    private final String library;

    ComponentSpec(Catalog catalog, List<String> path, String library) {
        this.catalog = catalog;
        this.path = Collections.unmodifiableList(new ArrayList<>(path));
        this.library = library;
    }

    /**
     * The library it comes from, when its variants were published by another library ({@link VariantSet#library()}), or {@code null} for the
     * workbench's own. A library's component's path starts with the library's name.
     */
    public String library() {
        return library;
    }

    /** The parts of its place in the tree, the last one its name: {@code ["Controls", "Buttons", "FxButton"]}. */
    public List<String> path() {
        return path;
    }

    /** The last part of its path. */
    public String name() {
        return path.get(path.size() - 1);
    }

    /** Its path joined by {@code /}. */
    public String id() {
        return String.join("/", path);
    }

    /** What the component is for, in a sentence or two; {@code null} for none. */
    public String description() {
        return description;
    }

    public ComponentSpec description(String description) {
        this.description = description;
        return this;
    }

    /** Adds a variant made by [factory]. Its source is the {@link VariantSet} adding it. A title already used by this component is refused. */
    public VariantSpec variant(String title, Supplier<? extends Node> factory) {
        Objects.requireNonNull(factory, "factory");
        return variantWith(title, context -> factory.get());
    }

    /**
     * Adds a variant made by [factory] from a {@link VariantContext}, where it declares its inputs and outputs. Its source is the
     * {@link VariantSet} adding it. A title already used by this component is refused. (Not an overload of {@code variant}: a constructor
     * reference such as {@code Button::new} would fit both.)
     */
    public VariantSpec variantWith(String title, VariantFactory factory) {
        Objects.requireNonNull(title, "title");
        for (VariantSpec v : variants) {
            if (v.title().equals(title)) throw new IllegalArgumentException(id() + " already has a variant \"" + title + "\"");
        }
        VariantSpec spec = new VariantSpec(this, title, factory).source(catalog.describing());
        variants.add(spec);
        return spec;
    }

    /** Adds a variant that is a class of its own; its class is the variant's source. */
    public VariantSpec variant(Variant variant) {
        Objects.requireNonNull(variant, "variant");
        return variantWith(variant.getTitle(), variant::getComponent)
                .description(variant.getDescription())
                .minHeight(variant.getMinHeight())
                .source(variant.getClass());
    }

    /** Its variants, in the order they were added. */
    public List<VariantSpec> variants() {
        return Collections.unmodifiableList(variants);
    }

    /** The variant titled [title], or {@code null}. */
    public VariantSpec variant(String title) {
        for (VariantSpec v : variants) if (v.title().equals(title)) return v;
        return null;
    }

    @Override
    public String toString() {
        return id();
    }
}
