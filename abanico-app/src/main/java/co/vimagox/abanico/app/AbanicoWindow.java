package co.vimagox.abanico.app;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Orientation;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.SplitPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;

/**
 * An Abanico window's content: the sidebar, the page (home, or the component open), and the Console under them. It remembers the component
 * open, the recent ones, the layout, the toggles, the sidebar's width, the window's place, and each page's folds and scroll between runs,
 * saved as they change.
 *
 * <p>Its own style sheet ({@code abanico.css}) and any given by {@link Abanico#appStylesheet} apply to it; the components' style sheets apply to
 * the variants' stages only.
 */
public final class AbanicoWindow extends BorderPane {
    static final double SIDEBAR_WIDTH = 280;

    private final Abanico.Settings settings;
    private final State state;
    private final Sources sources;
    private final LiveStyles styles;
    private Sidebar sidebar;
    private Catalog catalog;
    private final LiveCode code;
    private Button consoleButton;
    private Button themeButton;
    private final Plugins plugins;
    private final Accepting accepting;
    private final StackPane content = new StackPane();
    private final SplitPane split;
    private final SplitPane withConsole;
    private final BooleanProperty fanLayout = new SimpleBooleanProperty();
    private final BooleanProperty showSource = new SimpleBooleanProperty();
    private final BooleanProperty consoleShown = new SimpleBooleanProperty();
    private final BooleanProperty dark = new SimpleBooleanProperty();
    private final BooleanProperty oneAtATime = new SimpleBooleanProperty();
    /** Saves a little after the last change, so a window stopped without closing still comes back as it was. */
    private final javafx.animation.PauseTransition saveSoon = new javafx.animation.PauseTransition(javafx.util.Duration.millis(500));
    private Node console;
    private String open;
    private Stage stage;

    AbanicoWindow(Abanico.Settings settings) {
        this.settings = settings;
        this.state = new State(settings.stateKey);
        this.sources = new Sources(settings.sourceRoots);
        this.catalog = settings.catalog;
        this.styles = new LiveStyles(this, settings.sourceRoots, settings.remake != null);
        // the build's folders are loaded again in front of the loader the app started with
        ClassLoader app = Thread.currentThread().getContextClassLoader();
        this.code = settings.remake == null ? null
                : new LiveCode(LiveCode.roots(System.getProperty("java.class.path"), Catalog.class, AbanicoWindow.class),
                app != null ? app : AbanicoWindow.class.getClassLoader(), loader -> javafx.application.Platform.runLater(() -> reload(loader)));
        this.plugins = new Plugins(this, settings.plugins);
        this.accepting = new Accepting(settings.acceptances, settings.toAccept, () -> catalog, state, settings.stylesheets, styles::readFrom);
        // a sheet saved, or the code built again: the looks are taken again, to tell what changed since it was accepted
        styles.onReload(accepting::relook);
        for (String list : accepting.listNames()) {
            for (String id : accepting.unknown(list)) System.err.println("Abanico: the list " + list + " names " + id + ", which the catalog does not have");
        }
        accepting.onChange(() -> {
            sidebar.refresh();
            if (page() != null) page().showAcceptance();
            saveSoon();
        });
        // The text face goes on the app's own parts (sidebar, home, console, headings), never on this root: the variants would inherit it.
        getStyleClass().add("abanico");
        getStylesheets().add(AbanicoWindow.class.getResource("abanico.css").toExternalForm());
        String faces = Fonts.stylesheet();
        if (faces != null) getStylesheets().add(faces);
        // an app's own sheets last, so they win over both
        getStylesheets().addAll(settings.chromeStylesheets);

        fanLayout.set(state.getBoolean("fan", false));
        showSource.set(state.getBoolean("source", false));
        dark.set(state.getBoolean("dark", false));
        oneAtATime.set(state.getBoolean("oneAtATime", false));
        oneAtATime.addListener((o, was, now) -> {
            state.putBoolean("oneAtATime", now);
            saveSoon();
        });
        saveSoon.setOnFinished(e -> save());
        fanLayout.addListener((o, was, now) -> {
            state.putBoolean("fan", now);
            saveSoon();
        });
        showSource.addListener((o, was, now) -> {
            state.putBoolean("source", now);
            saveSoon();
        });
        dark.addListener((o, was, now) -> {
            state.putBoolean("dark", now);
            saveSoon();
            applyTheme();
        });
        applyTheme();

        Button consoleButton = new Button("Console");
        consoleButton.getStyleClass().add("abanico-link");
        consoleButton.setOnAction(e -> consoleShown.set(!consoleShown.get()));
        consoleButton.setVisible(settings.console);
        consoleButton.setManaged(settings.console);
        Button theme = new Button();
        theme.getStyleClass().add("abanico-link");
        theme.textProperty().bind(javafx.beans.binding.Bindings.when(dark).then("Light").otherwise("Dark"));
        theme.setOnAction(e -> dark.set(!dark.get()));

        this.consoleButton = consoleButton;
        this.themeButton = theme;
        sidebar = new Sidebar(catalog, this::open, this::home, consoleButton, theme, settings.brand, accepting);
        content.getStyleClass().add("abanico-content");
        split = new SplitPane(sidebar, content);
        split.getStyleClass().add("abanico-split");
        SplitPane.setResizableWithParent(sidebar, false);
        withConsole = new SplitPane(split);
        withConsole.setOrientation(Orientation.VERTICAL);
        withConsole.getStyleClass().add("abanico-split");
        setCenter(withConsole);

        consoleShown.addListener((o, was, now) -> {
            state.putBoolean("console", now);
            showConsole(now);
        });
        consoleShown.set(settings.console && state.getBoolean("console", false));

        sceneProperty().addListener((o, was, scene) -> {
            if (scene == null) return;
            scene.getAccelerators().put(new KeyCodeCombination(KeyCode.F, KeyCombination.SHORTCUT_DOWN), () -> {
                sidebar.search().requestFocus();
                sidebar.search().selectAll();
            });
            javafx.application.Platform.runLater(() -> split.setDividerPositions(sidebarFraction()));
        });

        String last = state.get("open", null);
        if (last != null && catalog.find(last) != null) open(last); else home();
        accepting.relook();
        if (code != null) code.start();
    }

    /** Shows the catalog made again from [loader]'s classes: the sidebar, and the page open, at the same place. */
    void reload(ClassLoader loader) {
        Catalog fresh;
        try {
            fresh = settings.remake.apply(loader);
        } catch (Throwable t) {
            System.err.println("Abanico: the new classes could not be loaded; the window keeps the last ones");
            t.printStackTrace();
            return;
        }
        // what the variants look up later (resources, services) comes from the new classes too
        Thread.currentThread().setContextClassLoader(loader);
        catalog = fresh;
        accepting.reread();
        accepting.relook();
        String query = sidebar.search().getText();
        double[] dividers = split.getDividerPositions();
        sidebar = new Sidebar(catalog, this::open, this::home, consoleButton, themeButton, settings.brand, accepting);
        SplitPane.setResizableWithParent(sidebar, false);
        split.getItems().set(0, sidebar);
        split.setDividerPositions(dividers);
        sidebar.search().setText(query);
        // the page comes back folded and scrolled as it was: it remembers both
        if (open != null && catalog.find(open) != null) open(open); else home();
        System.err.println("Abanico: reloaded the code");
    }

    private void applyTheme() {
        getStyleClass().remove("dark");
        if (dark.get()) getStyleClass().add("dark");
    }

    private double sidebarFraction() {
        double width = getWidth() > 0 ? getWidth() : 1200;
        return Math.min(0.5, state.getDouble("sidebar", SIDEBAR_WIDTH) / width);
    }

    private void showConsole(boolean show) {
        if (show) {
            if (console == null) {
                console = new Console(() -> consoleShown.set(false), this::open);
                Fonts.use(console, Fonts.TEXT);
            }
            if (!withConsole.getItems().contains(console)) {
                withConsole.getItems().add(console);
                withConsole.setDividerPositions(state.getDouble("consoleDivider", 0.72));
            }
        } else if (console != null) {
            if (withConsole.getDividers().size() > 0) state.putDouble("consoleDivider", withConsole.getDividers().get(0).getPosition());
            withConsole.getItems().remove(console);
        }
    }

    /** The catalog shown. */
    public Catalog catalog() {
        return catalog;
    }

    /** The id of the component open, or {@code null} on the home page. */
    public String current() {
        return open;
    }

    /** Opens the component whose id is [id]; an unknown id opens the home page. */
    public void open(String id) {
        ComponentSpec c = catalog.find(id);
        if (c == null || c.variants().isEmpty()) {
            home();
            return;
        }
        open = id;
        state.put("open", id);
        state.opened(id);
        saveSoon();
        content.getChildren().setAll(new ComponentView(c, settings.stylesheets, sources, styles, plugins, fanLayout, showSource,
                oneAtATime, state, this::saveSoon, accepting, this::open));
        sidebar.select(id);
    }

    /** Opens the home page. */
    public void home() {
        open = null;
        state.put("open", null);
        content.getChildren().setAll(new HomeView(settings.title, settings.brand, catalog, state.recents(), this::open));
        sidebar.select(null);
    }

    /** The page of the component open, or {@code null} on the home page. */
    ComponentView page() {
        if (content.getChildren().isEmpty() || !(content.getChildren().get(0) instanceof ComponentView)) return null;
        return (ComponentView) content.getChildren().get(0);
    }

    /** The variant cards of the component open (none on the home page). */
    List<VariantCard> cards() {
        return page() == null ? new ArrayList<>() : page().cards();
    }

    /** Its plugins, in order: Abanico's own first, unless left out, then those given and found. */
    public List<Plugin> plugins() {
        return plugins.list();
    }

    /** The plugin of type [type], or {@code null}. */
    public <P extends Plugin> P plugin(Class<P> type) {
        for (Plugin p : plugins.list()) if (type.isInstance(p)) return type.cast(p);
        return null;
    }

    /** Applies every plugin again to every variant of the page open, and makes the toolbar's tools again: after a plugin is changed in code. */
    public void refreshPlugins() {
        plugins.refresh();
        if (!content.getChildren().isEmpty() && content.getChildren().get(0) instanceof ComponentView) {
            ((ComponentView) content.getChildren().get(0)).remakeTools();
        }
    }

    /** Opens the tab [name] ({@code Inputs}, {@code Outputs}, {@code Source} or a plugin's) under every variant of the page open that has it. */
    public void openTab(String name) {
        for (VariantCard card : cards()) if (card.tabNames().contains(name)) card.select(name);
    }

    /** The stages of the variants of the page open, in order; none on the home page. */
    public List<VariantStage> stages() {
        List<VariantStage> stages = new ArrayList<>();
        for (VariantCard card : cards()) stages.add(card.view());
        return stages;
    }

    Accepting accepting() {
        return accepting;
    }

    Sidebar sidebar() {
        return sidebar;
    }

    /** Whether the variants stand side by side (a fan) rather than one under the other (a list). */
    public BooleanProperty fanLayoutProperty() {
        return fanLayout;
    }

    /** Whether each variant shows its source under it. */
    public BooleanProperty sourceShownProperty() {
        return showSource;
    }

    /** Whether the Console panel shows. */
    public BooleanProperty consoleShownProperty() {
        return consoleShown;
    }

    /** Whether a component's page keeps one variant open at a time, the others folded to their titles. */
    public BooleanProperty oneAtATimeProperty() {
        return oneAtATime;
    }

    /** Whether the app is dark (the variants keep their own look). */
    public BooleanProperty darkProperty() {
        return dark;
    }

    State state() {
        return state;
    }

    /** Puts [stage] where it was last time, if that is still on a screen, and has it saved when it closes. */
    void restoreBounds(Stage stage) {
        this.stage = stage;
        double x = state.getDouble("x", Double.NaN), y = state.getDouble("y", Double.NaN);
        double w = state.getDouble("w", 1200), h = state.getDouble("h", 800);
        stage.setWidth(w);
        stage.setHeight(h);
        if (!Double.isNaN(x) && !Double.isNaN(y) && !Screen.getScreensForRectangle(new Rectangle2D(x, y, Math.min(w, 200), Math.min(h, 200))).isEmpty()) {
            stage.setX(x);
            stage.setY(y);
        } else {
            stage.centerOnScreen();
        }
        stage.setMaximized(state.getBoolean("maximized", false));
        stage.setOnHiding(e -> save());
        javafx.beans.InvalidationListener moved = o -> saveSoon();
        stage.xProperty().addListener(moved);
        stage.yProperty().addListener(moved);
        stage.widthProperty().addListener(moved);
        stage.heightProperty().addListener(moved);
        stage.maximizedProperty().addListener(moved);
    }

    void saveSoon() {
        saveSoon.playFromStart();
    }

    /** Saves what the window remembers. Called as it closes. */
    public void save() {
        if (stage != null) {
            state.putBoolean("maximized", stage.isMaximized());
            if (!stage.isMaximized() && !stage.isIconified()) {
                state.putDouble("x", stage.getX());
                state.putDouble("y", stage.getY());
                state.putDouble("w", stage.getWidth());
                state.putDouble("h", stage.getHeight());
            }
        }
        if (!split.getDividers().isEmpty() && getWidth() > 0) {
            state.putDouble("sidebar", split.getDividers().get(0).getPosition() * getWidth());
        }
        if (consoleShown.get() && withConsole.getDividers().size() > 0) {
            state.putDouble("consoleDivider", withConsole.getDividers().get(0).getPosition());
        }
        state.flush();
    }
}
