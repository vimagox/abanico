package co.vimagox.abanico.app;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.VariantSet;
import co.vimagox.abanico.app.plugins.Backdrop;
import co.vimagox.abanico.app.plugins.Checks;
import co.vimagox.abanico.app.plugins.Compare;
import co.vimagox.abanico.check.Acceptances;
import co.vimagox.abanico.check.Approvals;
import co.vimagox.abanico.app.plugins.Direction;
import co.vimagox.abanico.app.plugins.Inspect;
import co.vimagox.abanico.app.plugins.Outlines;
import co.vimagox.abanico.app.plugins.TextSize;
import co.vimagox.abanico.app.plugins.Themes;
import co.vimagox.abanico.app.plugins.Width;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.net.URL;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.function.Supplier;

/**
 * Starts an Abanico app: a window with a catalog's components in a tree and, for the one open, every variant side by side, with its source.
 *
 * <pre>{@code
 * public static void main(String[] args) {
 *     Abanico.create()
 *         .title("Acme components")
 *         .stylesheet("/acme/acme.css")            // the components' own style sheet, for the variants
 *         .sourceRoot("src/main/java")             // where the Source tab finds the variants' code
 *         .launch(args);
 * }
 * }</pre>
 *
 * The catalog is every {@link VariantSet} the {@link java.util.ServiceLoader} finds, unless {@link #catalog} says otherwise. To put Abanico in a
 * stage of your own, {@link #show(Stage)}.
 */
public final class Abanico {
    private static volatile Abanico launching;

    private String title = "Abanico";
    private String stateKey;
    private Supplier<Catalog> catalog = Catalog::discover;
    private final List<VariantSet> extraSets = new ArrayList<>();
    private final List<String> stylesheets = new ArrayList<>();
    private final List<String> chromeStylesheets = new ArrayList<>();
    private final List<Path> sourceRoots = new ArrayList<>();
    private boolean console = true;
    private final Map<String, List<String>> themes = new LinkedHashMap<>();
    private final List<Plugin> plugins = new ArrayList<>();
    private boolean builtInPlugins = true;
    private boolean discoverPlugins = true;
    private Approvals approvals;
    private Path accepted;
    private final Map<String, Path> toAccept = new LinkedHashMap<>();
    private AppBrand brand;
    private boolean showLibraries = true;
    private boolean liveReload = true;

    private Abanico() {}

    public static Abanico create() {
        return new Abanico();
    }

    /** The catalog's name, shown in the window's title and on the home page. */
    public Abanico title(String title) {
        this.title = title;
        return this;
    }

    /** Where the app keeps what it remembers (by default, from the title). Two apps with the same key share it. */
    public Abanico stateKey(String key) {
        this.stateKey = key;
        return this;
    }

    /** The catalog to show, made on the JavaFX thread when the window opens. */
    public Abanico catalog(Supplier<Catalog> catalog) {
        this.catalog = catalog;
        return this;
    }

    /** Adds [set] to the catalog, besides those found. */
    public Abanico add(VariantSet set) {
        extraSets.add(set);
        return this;
    }

    /**
     * A style sheet for the variants (the components' own), as a URL or a classpath resource ({@code /acme/acme.css}). It applies to the
     * variants only, never to the app around them.
     */
    public Abanico stylesheet(String stylesheet) {
        stylesheets.add(resolve(stylesheet));
        return this;
    }

    /**
     * A style sheet for the app itself, after its own: to restyle Abanico. Its colours are {@code -abanico-*} looked-up colours set on
     * {@code .abanico} (and {@code .abanico.dark} for the dark app): {@code -abanico-link} is the accent (links, the chosen tool), with
     * {@code -abanico-selected} and {@code -abanico-hover}. Its faces are three classes: {@code .abanico-font-display} (headings),
     * {@code .abanico-font-text} and {@code .abanico-font-mono}; set {@code -fx-font-family} on them. Nothing here reaches the variants.
     */
    public Abanico appStylesheet(String stylesheet) {
        chromeStylesheets.add(resolve(stylesheet));
        return this;
    }

    /**
     * The app's own brand, where Abanico's logo is (the sidebar's top left and the home page), with a quiet "Built with Abanico" kept under
     * the sidebar's tree. [name] is the logo's accessible text, and is shown instead when there is no logo. [logo] is a file, shown as it is: a PNG
     * (or JPEG, GIF), not an SVG, which JavaFX does not read; as a classpath resource ({@code /acme/logo.png}), a URL or a path on disk.
     * Give it at twice the height it is shown at (52 pixels in the sidebar, 88 on the home page) for sharp screens; {@code null} for the name
     * in text.
     */
    public Abanico brand(String name, String logo) {
        return brand(name, logo, null);
    }

    /** {@link #brand(String, String)}, with [darkLogo] shown instead in the dark app ({@code null}: the same logo in both). */
    public Abanico brand(String name, String logo, String darkLogo) {
        this.brand = new AppBrand(name, image(logo), image(darkLogo));
        return this;
    }

    /** A folder of {@code .java} sources (a package's folders under it), for the Source tab. */
    public Abanico sourceRoot(String folder) {
        return sourceRoot(Paths.get(folder));
    }

    public Abanico sourceRoot(Path folder) {
        sourceRoots.add(folder.toAbsolutePath().normalize());
        return this;
    }

    /**
     * A theme of the components: style sheets added after theirs on every variant's stage while it is chosen (the Theme tool lists the
     * themes, after "Default", their own sheets alone).
     */
    public Abanico theme(String name, String... stylesheets) {
        List<String> urls = new ArrayList<>();
        for (String s : stylesheets) urls.add(resolve(s));
        themes.put(name, urls);
        return this;
    }

    /**
     * The folders of the checks ({@code abanico-test}): [approved], the approved pictures (say {@code src/test/abanico}), and [received], where
     * the checks put the pictures they make (say {@code build/abanico}). The Checks tab shows them, and Approve keeps a received picture as the
     * approved one. Without them, the Checks tab has the accessibility rules only.
     */
    public Abanico checks(String approved, String received) {
        this.approvals = new Approvals(Paths.get(approved), Paths.get(received));
        return this;
    }

    /**
     * Where a person's acceptances are kept, as a file in the repository (say {@code abanico/accepted.txt}): each component's page then
     * has Accept, and the tree marks the components accepted. A whole component is accepted, by a person who tried it in the workbench; the
     * button writes the file ({@link Acceptances}), and nothing else does. Only the workbench's own components are accepted.
     */
    public Abanico accepted(String file) {
        this.accepted = Paths.get(file).toAbsolutePath().normalize();
        return this;
    }

    /**
     * A list of components to accept together, named [name] (a release, a milestone): [file] has their ids, one a line, {@code #} for
     * comments. The sidebar can show only its components, or those of them not yet accepted, and each page goes on to the next. Needs
     * {@link #accepted}.
     */
    public Abanico toAccept(String name, String file) {
        toAccept.put(name, Paths.get(file).toAbsolutePath().normalize());
        return this;
    }

    /** Adds [plugin], after Abanico's own and before those found. */
    public Abanico plugin(Plugin plugin) {
        plugins.add(plugin);
        return this;
    }

    /** Whether Abanico's own plugins (theme, width, text size, direction, backdrop, outlines, checks, inspect) are there. On by default. */
    public Abanico builtInPlugins(boolean on) {
        this.builtInPlugins = on;
        return this;
    }

    /** Whether the plugins listed in {@code META-INF/services/co.vimagox.abanico.app.Plugin} are found and added. On by default. */
    public Abanico discoverPlugins(boolean on) {
        this.discoverPlugins = on;
        return this;
    }

    /** Whether the Console panel (a copy of {@code System.out} and {@code System.err}) is offered. On by default. */
    public Abanico console(boolean console) {
        this.console = console;
        return this;
    }

    /**
     * Whether other libraries' variants found on the classpath (a {@link VariantSet} that names its {@link VariantSet#library() library}) are
     * shown, each library in a group of its own after the workbench's components. On by default; they are for looking and trying only.
     */
    public Abanico showLibraries(boolean show) {
        this.showLibraries = show;
        return this;
    }

    /**
     * Whether the open window follows the build: a style sheet saved under {@code src/main/resources} shows at once, and classes a build
     * writes (say {@code ./gradlew -t classes}, beside the running app) are loaded again, with the catalog and the page open. On by default;
     * it only acts on classes and sheets that come from a build's folders, never on those from published jars.
     */
    public Abanico liveReload(boolean on) {
        this.liveReload = on;
        return this;
    }

    /** Starts JavaFX and opens the window. Returns when the app ends. */
    public void launch(String... args) {
        launching = this;
        Application.launch(App.class, args);
    }

    /** Puts Abanico in [stage] (its scene is replaced) and shows it. Call on the JavaFX thread. */
    public AbanicoWindow show(Stage stage) {
        AbanicoWindow window = window();
        Scene scene = new Scene(window, 1200, 800);
        stage.setScene(scene);
        stage.setTitle(title.equals("Abanico") ? "Abanico" : title + " · Abanico");
        try {
            stage.getIcons().setAll(Brand.windowIcons());
        } catch (RuntimeException e) {
            // an icon is a nicety
        }
        window.restoreBounds(stage);
        stage.show();
        return window;
    }

    /** The window's content, for a stage or a tab of your own. Call on the JavaFX thread. */
    public AbanicoWindow window() {
        if (!toAccept.isEmpty() && accepted == null) {
            throw new IllegalStateException("toAccept(...) needs accepted(file): where the acceptances are kept");
        }
        if (console) Console.install();
        Acceptances acceptances;
        try {
            acceptances = accepted == null ? null : new Acceptances(accepted);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException("Could not read " + accepted, e);
        }
        return new AbanicoWindow(new Settings(title, stateKey == null ? title : stateKey, makeCatalog(null), stylesheets, chromeStylesheets,
                sourceRoots, console, allPlugins(), brand, liveReload ? this::makeCatalog : null, acceptances, toAccept));
    }

    /** The catalog, its classes loaded by [loader] when one is given (a reload), else as the app has them. */
    private Catalog makeCatalog(ClassLoader loader) {
        Thread thread = Thread.currentThread();
        ClassLoader was = thread.getContextClassLoader();
        if (loader != null) thread.setContextClassLoader(loader);
        try {
            Catalog c = catalog.get();
            for (VariantSet s : extraSets) c.add(loader == null ? s : again(s, loader));
            if (!showLibraries) c.removeLibraries();
            return c;
        } finally {
            thread.setContextClassLoader(was);
        }
    }

    /** [set] made anew from [loader]'s class of the same name, or [set] itself when it cannot be. */
    private static VariantSet again(VariantSet set, ClassLoader loader) {
        try {
            return (VariantSet) loader.loadClass(set.getClass().getName()).getDeclaredConstructor().newInstance();
        } catch (Exception | LinkageError e) {
            return set;
        }
    }

    private List<Plugin> allPlugins() {
        List<Plugin> all = new ArrayList<>();
        if (builtInPlugins) {
            all.add(new Themes(themes));
            all.add(new Width());
            all.add(new TextSize());
            all.add(new Direction());
            all.add(new Backdrop());
            all.add(new Outlines());
            all.add(new Checks(approvals));
            all.add(new Compare(themes));
            all.add(new Inspect());
        }
        all.addAll(plugins);
        if (discoverPlugins) {
            ClassLoader loader = Thread.currentThread().getContextClassLoader();
            for (Plugin p : ServiceLoader.load(Plugin.class, loader != null ? loader : Abanico.class.getClassLoader())) all.add(p);
        }
        return all;
    }

    private static String resolve(String stylesheet) {
        if (stylesheet.contains(":")) return stylesheet;
        String name = stylesheet.startsWith("/") ? stylesheet.substring(1) : stylesheet;
        URL url = Thread.currentThread().getContextClassLoader().getResource(name);
        if (url == null) url = Abanico.class.getResource("/" + name);
        if (url == null) throw new IllegalArgumentException("No style sheet " + stylesheet + " on the classpath");
        return url.toExternalForm();
    }

    /** [file] as a URL: a URL as it is, else a classpath resource, else a path on disk. {@code null} stays {@code null}. */
    static String image(String file) {
        if (file == null) return null;
        if (file.toLowerCase(java.util.Locale.ROOT).matches(".*\\.svgz?([?#].*)?")) {
            throw new IllegalArgumentException("JavaFX cannot show an SVG logo (" + file + "): give a PNG, at twice the height it is shown at");
        }
        // a scheme of two letters or more (http:, file:, jar:), not a Windows drive (C:)
        if (file.matches("[A-Za-z][A-Za-z0-9+.-]+:.*")) return file;
        String name = file.startsWith("/") ? file.substring(1) : file;
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        URL url = loader == null ? null : loader.getResource(name);
        if (url == null) url = Abanico.class.getResource("/" + name);
        if (url != null) return url.toExternalForm();
        Path path = Paths.get(file);
        if (java.nio.file.Files.isRegularFile(path)) return path.toAbsolutePath().toUri().toString();
        throw new IllegalArgumentException("No logo " + file + " on the classpath or on disk");
    }

    /** What a window is made from. */
    static final class Settings {
        final String title;
        final String stateKey;
        final Catalog catalog;
        final List<String> stylesheets;
        final List<String> chromeStylesheets;
        final List<Path> sourceRoots;
        final boolean console;
        final List<Plugin> plugins;
        /** The app's own brand, or {@code null} for Abanico's. */
        final AppBrand brand;
        /** Makes the catalog again from a class loader's classes; {@code null} when the window does not follow the build. */
        final java.util.function.Function<ClassLoader, Catalog> remake;
        /** Where the acceptances are kept, or {@code null} when acceptance is off; and the lists to accept, by name. */
        final Acceptances acceptances;
        final Map<String, Path> toAccept;

        Settings(String title, String stateKey, Catalog catalog, List<String> stylesheets, List<String> chromeStylesheets, List<Path> sourceRoots,
                 boolean console, List<Plugin> plugins, AppBrand brand, java.util.function.Function<ClassLoader, Catalog> remake,
                 Acceptances acceptances, Map<String, Path> toAccept) {
            this.title = title;
            this.stateKey = stateKey;
            this.catalog = catalog;
            this.stylesheets = Collections.unmodifiableList(new ArrayList<>(stylesheets));
            this.chromeStylesheets = Collections.unmodifiableList(new ArrayList<>(chromeStylesheets));
            this.sourceRoots = Collections.unmodifiableList(new ArrayList<>(sourceRoots));
            this.console = console;
            this.plugins = Collections.unmodifiableList(new ArrayList<>(plugins));
            this.brand = brand;
            this.remake = remake;
            this.acceptances = acceptances;
            this.toAccept = Collections.unmodifiableMap(new LinkedHashMap<>(toAccept));
        }
    }

    /** The JavaFX application {@link #launch} starts. */
    public static final class App extends Application {
        private AbanicoWindow window;

        @Override
        public void start(Stage stage) {
            Abanico a = launching;
            if (a == null) a = new Abanico();
            window = a.show(stage);
        }

        @Override
        public void stop() {
            if (window != null) window.save();
            Platform.exit();
        }
    }
}
