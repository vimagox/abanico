package co.vimagox.abanico;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ServiceLoader;

/**
 * Every component and variant an Abanico app shows. Filled by {@link VariantSet}s: those a library registers ({@link #discover()}) and those
 * added by hand ({@link #add(VariantSet)}).
 */
public final class Catalog {
    private final Map<String, ComponentSpec> components = new LinkedHashMap<>();
    /** The set describing itself now: the default source of the variants it adds. */
    private Class<?> describing;

    /** A catalog of every {@link VariantSet} the {@link ServiceLoader} finds with [loader]. */
    public static Catalog discover(ClassLoader loader) {
        Catalog catalog = new Catalog();
        for (VariantSet set : ServiceLoader.load(VariantSet.class, loader)) catalog.add(set);
        return catalog;
    }

    /** A catalog of every {@link VariantSet} on the classpath (or module path) of the current thread. */
    public static Catalog discover() {
        return discover(Thread.currentThread().getContextClassLoader());
    }

    /** Has [set] describe its components here. */
    public Catalog add(VariantSet set) {
        Class<?> was = describing;
        describing = set.getClass();
        try {
            set.describe(this);
        } finally {
            describing = was;
        }
        return this;
    }

    Class<?> describing() {
        return describing;
    }

    /**
     * The component at [path] (its place in the tree, the last part its name), made the first time it is asked for. Parts are trimmed; an empty
     * path, or an empty part, is refused.
     */
    public ComponentSpec component(String... path) {
        return component(Arrays.asList(path));
    }

    public ComponentSpec component(List<String> path) {
        if (path.isEmpty()) throw new IllegalArgumentException("A component needs a path");
        List<String> parts = new ArrayList<>();
        for (String p : path) {
            String t = p == null ? "" : p.trim();
            if (t.isEmpty() || t.contains("/")) throw new IllegalArgumentException("Not a path part: \"" + p + "\" in " + path);
            parts.add(t);
        }
        String id = String.join("/", parts);
        ComponentSpec c = components.get(id);
        if (c == null) {
            c = new ComponentSpec(this, parts);
            components.put(id, c);
        }
        return c;
    }

    /** The component whose {@link ComponentSpec#id()} is [id], or {@code null}. */
    public ComponentSpec find(String id) {
        return components.get(id);
    }

    /** The variant whose {@link VariantSpec#id()} is [id], or {@code null}. */
    public VariantSpec findVariant(String id) {
        int slash = id.lastIndexOf('/');
        if (slash < 0) return null;
        ComponentSpec c = components.get(id.substring(0, slash));
        return c == null ? null : c.variant(id.substring(slash + 1));
    }

    /** Every component with at least one variant, by path (parts compared without case). */
    public List<ComponentSpec> components() {
        List<ComponentSpec> all = new ArrayList<>();
        for (ComponentSpec c : components.values()) if (!c.variants().isEmpty()) all.add(c);
        all.sort(BY_PATH);
        return Collections.unmodifiableList(all);
    }

    /** How many variants in all. */
    public int variantCount() {
        int n = 0;
        for (ComponentSpec c : components()) n += c.variants().size();
        return n;
    }

    /**
     * The components whose name, path or a variant's title holds every word of [query] (case ignored), best first: a name that starts with the
     * query, then a name that holds it, then the rest. An empty query finds everything.
     */
    public List<ComponentSpec> search(String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return components();
        String[] words = q.split("\\s+");
        List<ComponentSpec> found = new ArrayList<>();
        for (ComponentSpec c : components()) {
            String text = haystack(c);
            boolean all = true;
            for (String w : words) if (!text.contains(w)) { all = false; break; }
            if (all) found.add(c);
        }
        found.sort(Comparator.comparingInt((ComponentSpec c) -> rank(c, q)).thenComparing(BY_PATH));
        return found;
    }

    private static String haystack(ComponentSpec c) {
        StringBuilder b = new StringBuilder(c.id());
        for (VariantSpec v : c.variants()) b.append('\n').append(v.title());
        return b.toString().toLowerCase(Locale.ROOT);
    }

    private static int rank(ComponentSpec c, String q) {
        String name = c.name().toLowerCase(Locale.ROOT);
        if (name.startsWith(q)) return 0;
        if (name.contains(q)) return 1;
        return 2;
    }

    private static final Comparator<ComponentSpec> BY_PATH = (a, b) -> {
        List<String> x = a.path(), y = b.path();
        for (int i = 0; i < Math.min(x.size(), y.size()); i++) {
            int c = x.get(i).compareToIgnoreCase(y.get(i));
            if (c != 0) return c;
        }
        return Integer.compare(x.size(), y.size());
    };
}
