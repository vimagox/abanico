package co.vimagox.abanico.app;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.VariantSet;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.net.URL;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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

    /** A style sheet for the app itself, after its own: to restyle Abanico (its colours are {@code -abanico-*} looked-up colours). */
    public Abanico appStylesheet(String stylesheet) {
        chromeStylesheets.add(resolve(stylesheet));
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

    /** Whether the Console panel (a copy of {@code System.out} and {@code System.err}) is offered. On by default. */
    public Abanico console(boolean console) {
        this.console = console;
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
        if (console) Console.install();
        Catalog c = catalog.get();
        for (VariantSet s : extraSets) c.add(s);
        return new AbanicoWindow(new Settings(title, stateKey == null ? title : stateKey, c, stylesheets, chromeStylesheets, sourceRoots, console));
    }

    private static String resolve(String stylesheet) {
        if (stylesheet.contains(":")) return stylesheet;
        String name = stylesheet.startsWith("/") ? stylesheet.substring(1) : stylesheet;
        URL url = Thread.currentThread().getContextClassLoader().getResource(name);
        if (url == null) url = Abanico.class.getResource("/" + name);
        if (url == null) throw new IllegalArgumentException("No style sheet " + stylesheet + " on the classpath");
        return url.toExternalForm();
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

        Settings(String title, String stateKey, Catalog catalog, List<String> stylesheets, List<String> chromeStylesheets, List<Path> sourceRoots,
                 boolean console) {
            this.title = title;
            this.stateKey = stateKey;
            this.catalog = catalog;
            this.stylesheets = Collections.unmodifiableList(new ArrayList<>(stylesheets));
            this.chromeStylesheets = Collections.unmodifiableList(new ArrayList<>(chromeStylesheets));
            this.sourceRoots = Collections.unmodifiableList(new ArrayList<>(sourceRoots));
            this.console = console;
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
