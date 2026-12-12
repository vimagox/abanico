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
    /** The library of the set describing itself now, or {@code null} for the workbench's own. */
    private String describingLibrary;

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

    /**
     * Has [set] describe its components here. When the set is another library's (it names its {@link VariantSet#library() library}, and its
     * class comes from a jar), its components' paths start with the library's name, and they are kept apart from the workbench's own
     * ({@link #ownComponents()}).
     */
    public Catalog add(VariantSet set) {
        return add(set, set.library() != null && fromJar(set.getClass()));
    }

    /** Has [set], which names its {@link VariantSet#library() library}, describe its components here as that library's, wherever it comes from. */
    public Catalog addLibrary(VariantSet set) {
        if (set.library() == null) throw new IllegalArgumentException(set.getClass().getName() + " names no library()");
        return add(set, true);
    }

    /** Whether [cls] was loaded from a jar: a dependency, not the project being built (a folder of classes). */
    static boolean fromJar(Class<?> cls) {
        try {
            java.security.CodeSource source = cls.getProtectionDomain().getCodeSource();
            java.net.URL at = source == null ? null : source.getLocation();
            return at != null && at.getPath().toLowerCase(Locale.ROOT).endsWith(".jar");
        } catch (SecurityException e) {
            return false;
        }
    }

    private Catalog add(VariantSet set, boolean asLibrary) {
        Class<?> was = describing;
        String wasLibrary = describingLibrary;
        String library = !asLibrary || set.library() == null ? null : set.library().trim();
        if (library != null && (library.isEmpty() || library.contains("/"))) {
            throw new IllegalArgumentException(set.getClass().getName() + " names its library \"" + set.library() + "\": a name, with no /");
        }
        describing = set.getClass();
        describingLibrary = library;
        try {
            set.describe(this);
        } finally {
            describing = was;
            describingLibrary = wasLibrary;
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
        // a library's components go under its name
        if (describingLibrary != null) parts.add(describingLibrary);
        for (String p : path) {
            String t = p == null ? "" : p.trim();
            if (t.isEmpty() || t.contains("/")) throw new IllegalArgumentException("Not a path part: \"" + p + "\" in " + path);
            parts.add(t);
        }
        String id = String.join("/", parts);
        ComponentSpec c = components.get(id);
        if (c == null) {
            c = new ComponentSpec(this, parts, describingLibrary);
            components.put(id, c);
        } else if (!java.util.Objects.equals(c.library(), describingLibrary)) {
            throw new IllegalStateException(id + " is described by " + who(c.library()) + " and by " + who(describingLibrary)
                    + ": rename the workbench's section");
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

    private static String who(String library) {
        return library == null ? "the workbench" : "the library " + library;
    }

    /** The workbench's own components (with at least one variant), by path: not those of another library. What the checks check. */
    public List<ComponentSpec> ownComponents() {
        List<ComponentSpec> own = new ArrayList<>();
        for (ComponentSpec c : components()) if (c.library() == null) own.add(c);
        return Collections.unmodifiableList(own);
    }

    /** The names of the other libraries whose components are here, in order. */
    public List<String> libraries() {
        List<String> names = new ArrayList<>();
        for (ComponentSpec c : components()) if (c.library() != null && !names.contains(c.library())) names.add(c.library());
        return Collections.unmodifiableList(names);
    }

    /** Takes the other libraries' components out, to show the workbench's own only. */
    public Catalog removeLibraries() {
        components.values().removeIf(c -> c.library() != null);
        return this;
    }

    /** Every component with at least one variant: the workbench's own by path (parts compared without case), then each library's. */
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
        // the workbench's own first
        if ((a.library() == null) != (b.library() == null)) return a.library() == null ? -1 : 1;
        List<String> x = a.path(), y = b.path();
        for (int i = 0; i < Math.min(x.size(), y.size()); i++) {
            int c = x.get(i).compareToIgnoreCase(y.get(i));
            if (c != 0) return c;
        }
        return Integer.compare(x.size(), y.size());
    };
}
