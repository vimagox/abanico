package co.vimagox.abanico.app;

import co.vimagox.abanico.VariantContext;
import co.vimagox.abanico.VariantSpec;
import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One variant in a component's page: its number, title and description, the variant itself on its stage, and under it the tabs Inputs (its
 * inputs as controls), Outputs (what it put out), Source, and one for each plugin with a panel. The stage has the style class {@code root}
 * and the components' style sheets of its own, so their rules (their {@code .root} colours too) apply to the variant and never to the app
 * around it. A variant that fails to build shows what it threw instead.
 */
final class VariantCard extends VBox {
    static final String INPUTS = "Inputs";
    static final String OUTPUTS = "Outputs";
    static final String SOURCE = "Source";

    private final VariantSpec variant;
    private final StackPane stage = new StackPane();
    private final VariantStage view;
    private final Sources sources;
    private final LiveStyles styles;
    private final Plugins plugins;
    private final HBox tabs = new HBox(2);
    private final StackPane panel = new StackPane();
    private final ToggleGroup group = new ToggleGroup();
    /** The tabs' panels by name, in order; {@code null} for one not made yet (Source is made when first opened). */
    private final Map<String, Node> panels = new LinkedHashMap<>();
    private final ChangeListener<Boolean> followSource;
    private VariantContext context;
    private Node component;
    private Throwable failure;
    private TextArea source;
    private final BooleanProperty expanded = new SimpleBooleanProperty(true);
    private final VBox body = new VBox(8);
    /** The name its Console lines carry. */
    private final Console.Tag tag;
    /** How much of the body shows: 0 folded, 1 open; between the two while it moves. */
    private final javafx.beans.property.DoubleProperty unfolded = new javafx.beans.property.SimpleDoubleProperty(1);
    /** Holds the body at its own height and shows the part [unfolded] says, from the top, so the title above never moves. */
    private final Pane drawer = new Pane(body) {
        // its height follows its width (a description wraps to more lines in a narrower card): the card measures it at its own width
        @Override
        public javafx.geometry.Orientation getContentBias() {
            return javafx.geometry.Orientation.HORIZONTAL;
        }

        @Override
        protected double computePrefHeight(double width) {
            return body.prefHeight(width) * unfolded.get();
        }

        @Override
        protected double computeMinHeight(double width) {
            return computePrefHeight(width);
        }

        @Override
        protected double computeMaxHeight(double width) {
            return computePrefHeight(width);
        }

        @Override
        protected void layoutChildren() {
            body.resizeRelocate(0, 0, getWidth(), body.prefHeight(getWidth()));
        }
    };
    private final javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle();
    /** Beside the title when its variant's look changed since the component was accepted. */
    private final Label changedMark = new Label("changed since accepted");
    private javafx.animation.Timeline folding;

    VariantCard(VariantSpec variant, int number, int of, List<String> stylesheets, Sources sources, LiveStyles styles, Plugins plugins,
                BooleanProperty showSource) {
        this.variant = variant;
        this.tag = new Console.Tag(variant.id(), variant.component().id(), variant.component().name() + " › " + variant.title());
        this.sources = sources;
        this.styles = styles;
        this.plugins = plugins;
        getStyleClass().add("abanico-card");
        // the gap under the title is the body's, so it folds away with it
        body.setPadding(new javafx.geometry.Insets(8, 0, 0, 0));

        Label index = new Label(number + " / " + of);
        index.getStyleClass().add("abanico-card-index");
        Fonts.use(index, Fonts.TEXT);
        Label title = new Label(variant.title());
        title.getStyleClass().add("abanico-card-title");
        Fonts.use(title, Fonts.DISPLAY);
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        ToggleButton fold = new ToggleButton();
        fold.getStyleClass().add("abanico-card-fold");
        fold.setGraphic(Icons.chevron());
        fold.setAccessibleText(variant.title());
        fold.selectedProperty().bindBidirectional(expanded);
        changedMark.getStyleClass().add("abanico-card-changed");
        Fonts.use(changedMark, Fonts.TEXT);
        changedMark.setVisible(false);
        changedMark.setManaged(false);
        HBox head = new HBox(8, fold, title, changedMark, gap, index);
        head.setAlignment(Pos.CENTER_LEFT);
        head.getStyleClass().add("abanico-card-head");
        // the whole title row folds the card; the chevron does on its own
        fold.setOnMouseClicked(javafx.event.Event::consume);
        head.setOnMouseClicked(e -> expanded.set(!expanded.get()));
        getChildren().addAll(head, drawer);
        clip.widthProperty().bind(drawer.widthProperty());
        clip.heightProperty().bind(drawer.heightProperty());
        unfolded.addListener(o -> drawer.requestLayout());
        // shown cards move; one not on screen yet just takes its place
        expanded.addListener((o, was, now) -> fold(getScene() != null && getScene().getWindow() != null && getScene().getWindow().isShowing()));

        if (variant.description() != null && !variant.description().trim().isEmpty()) {
            Label description = new Label(variant.description());
            description.getStyleClass().add("abanico-card-description");
            Fonts.use(description, Fonts.TEXT);
            description.setWrapText(true);
            description.setMaxWidth(Double.MAX_VALUE);
            body.getChildren().add(description);
        }

        stage.getStyleClass().addAll("root", "abanico-stage");
        stage.getStylesheets().setAll(stylesheets);
        stage.setMinHeight(variant.minHeight());
        stage.setAlignment(Pos.TOP_LEFT);
        VBox.setVgrow(stage, Priority.ALWAYS);
        view = new VariantStage(this, stage, stylesheets);
        body.getChildren().add(stage);

        tabs.getStyleClass().add("abanico-tabs");
        Fonts.use(tabs, Fonts.TEXT);
        panel.getStyleClass().add("abanico-panel");
        panel.setAlignment(Pos.TOP_LEFT);
        body.getChildren().addAll(tabs, panel);
        group.selectedToggleProperty().addListener((o, was, now) -> showPanel(now == null ? null : (String) now.getUserData()));

        // The page's Source toggle opens every card's Source tab, and turning it off gives each its first tab back.
        followSource = (o, was, now) -> select(now ? SOURCE : firstTab());
        showSource.addListener(new WeakChangeListener<>(followSource));

        // what is printed while an event goes through the card (its handlers, its listeners, its inputs) is the variant's
        javafx.event.EventDispatcher plain = getEventDispatcher();
        setEventDispatcher((event, tail) -> {
            Console.Tag was = Console.enter(tag);
            try {
                return plain.dispatchEvent(event, tail);
            } finally {
                Console.leave(was);
            }
        });

        build(new VariantContext(variant));
        select(showSource.get() ? SOURCE : firstTab());
    }

    /** Makes the variant's node with [ctx], puts it on the stage, applies the plugins and remakes the tabs. */
    private void build(VariantContext ctx) {
        Console.Tag was = Console.enter(tag);
        try {
            make(ctx);
        } finally {
            Console.leave(was);
        }
    }

    private void make(VariantContext ctx) {
        context = ctx;
        component = null;
        failure = null;
        Node shown;
        try {
            component = variant.create(ctx);
            shown = component;
        } catch (Throwable t) {
            failure = t;
            System.err.println("Abanico: variant " + variant.id() + " failed to build");
            t.printStackTrace();
            shown = failure(t);
        }
        // an overlay a plugin added stays, above the new node
        stage.getChildren().removeIf(n -> !n.getStyleClass().contains("abanico-overlay"));
        stage.getChildren().add(0, shown);
        applyPlugins();
        makeTabs();
    }

    /** Applies the plugins, then points the stage's sheets at their latest saved text. */
    void applyPlugins() {
        plugins.apply(view);
        styles.adopt(stage);
    }

    /** Shows the card whole, or only its title row. The variant stays built either way. */
    private void fold(boolean animate) {
        boolean open = expanded.get();
        pseudoClassStateChanged(FOLDED, !open);
        if (folding != null) folding.stop();
        // the body is cut to the drawer only while it moves: open, nothing of it (a focus ring, a shadow) is cut
        drawer.setClip(clip);
        body.setVisible(true);
        Runnable done = () -> {
            body.setVisible(open);
            if (open) drawer.setClip(null);
        };
        if (!animate) {
            unfolded.set(open ? 1 : 0);
            done.run();
            return;
        }
        folding = new javafx.animation.Timeline(new javafx.animation.KeyFrame(FOLD_TIME,
                new javafx.animation.KeyValue(unfolded, open ? 1 : 0, javafx.animation.Interpolator.EASE_BOTH)));
        folding.setOnFinished(e -> done.run());
        folding.play();
    }

    static final javafx.util.Duration FOLD_TIME = javafx.util.Duration.millis(220);

    /** How much of the card's body shows, 0 to 1: it moves when the card folds or opens. */
    javafx.beans.value.ObservableDoubleValue unfoldedProperty() {
        return unfolded;
    }

    private static final javafx.css.PseudoClass FOLDED = javafx.css.PseudoClass.getPseudoClass("folded");

    /** Whether the card shows whole ({@code true}) or only its title row. */
    BooleanProperty expandedProperty() {
        return expanded;
    }

    /** Makes the variant again with the values its inputs have now; the tab open stays open. */
    void rebuild() {
        String open = selected();
        build(new VariantContext(variant).preset(context.values()));
        select(open);
    }

    /** Inputs and Outputs are the context's, so they are made again; Source and the plugins' panels are kept. */
    private void makeTabs() {
        Map<String, Node> kept = new LinkedHashMap<>(panels);
        panels.clear();
        tabs.getChildren().clear();
        group.getToggles().clear();
        if (!context.inputs().isEmpty()) {
            panels.put(INPUTS, new InputsPane(context, this::rebuild));
            tab(INPUTS).setText(INPUTS + "  " + context.inputs().size());
        }
        if (!context.outputNames().isEmpty()) {
            panels.put(OUTPUTS, new OutputsPane(context));
            tab(OUTPUTS).textProperty().bind(Bindings.concat(OUTPUTS + "  ", Bindings.size(context.outputs())));
        }
        panels.put(SOURCE, kept.get(SOURCE));
        tab(SOURCE);
        for (Plugin p : plugins.list()) {
            Node made = kept.containsKey(p.name()) ? kept.get(p.name()) : plugins.panel(p, view);
            if (made != null) {
                panels.put(p.name(), made);
                tab(p.name());
            }
        }
    }

    private ToggleButton tab(String name) {
        ToggleButton t = new ToggleButton(name);
        t.getStyleClass().add("abanico-tab");
        t.setUserData(name);
        t.setToggleGroup(group);
        tabs.getChildren().add(t);
        return t;
    }

    /** The tab a card opens with: Inputs, when it has some. */
    private String firstTab() {
        return context != null && !context.inputs().isEmpty() ? INPUTS : null;
    }

    /** Opens the tab [name]; {@code null}, or one the card does not have, closes them. */
    void select(String name) {
        for (Toggle t : group.getToggles()) {
            if (t.getUserData().equals(name)) {
                group.selectToggle(t);
                return;
            }
        }
        group.selectToggle(null);
    }

    /** The tab open, or {@code null}. */
    String selected() {
        return group.getSelectedToggle() == null ? null : (String) group.getSelectedToggle().getUserData();
    }

    /** Shows, or hides, that this variant's look changed since its component was accepted. */
    void changedSinceAccepted(boolean changed) {
        changedMark.setVisible(changed);
        changedMark.setManaged(changed);
    }

    /** Whether it says its variant's look changed since its component was accepted. */
    boolean changedSinceAccepted() {
        return changedMark.isVisible();
    }

    /** The names of its tabs, in order. */
    List<String> tabNames() {
        return new ArrayList<>(panels.keySet());
    }

    private void showPanel(String name) {
        if (SOURCE.equals(name) && panels.get(SOURCE) == null) panels.put(SOURCE, sourcePane());
        Node shown = name == null ? null : panels.get(name);
        if (shown == null) panel.getChildren().clear(); else panel.getChildren().setAll(shown);
        panel.setVisible(shown != null);
        panel.setManaged(shown != null);
    }

    /** The code that makes the variant, with a toggle for the whole file it is in; the file alone when that code cannot be told apart. */
    private Node sourcePane() {
        source = new TextArea();
        source.setEditable(false);
        source.getStyleClass().add("abanico-source");
        Fonts.use(source, Fonts.MONO);
        String file = sourceText();
        VariantCode code = VariantCode.of(variant, file);
        if (code == null) {
            showFile(file, file.indexOf("\"" + variant.title() + "\""));
            return source;
        }
        ToggleButton whole = new ToggleButton("Whole file");
        whole.getStyleClass().addAll("abanico-tab", "abanico-whole-file");
        Fonts.use(whole, Fonts.TEXT);
        whole.selectedProperty().addListener((o, was, now) -> {
            if (now) showFile(file, code.start); else showCode(code);
        });
        showCode(code);
        return new VBox(4, source, whole);
    }

    private static final int SOURCE_ROWS = 16;

    private void showCode(VariantCode code) {
        source.setText(code.text);
        source.setPrefRowCount(Math.min(SOURCE_ROWS, lines(code.text) + 1));
        source.setScrollTop(0);
    }

    /** Shows the whole [file], scrolled to the line that has the place [at], when there is one (not negative). */
    private void showFile(String file, int at) {
        source.setText(file);
        source.setPrefRowCount(SOURCE_ROWS);
        if (at < 0) return;
        final int target = Math.max(0, lines(file.substring(0, at)) - 2);
        final int total = lines(file);
        javafx.application.Platform.runLater(() -> {
            if (!file.equals(source.getText())) return;
            Node content = source.lookup(".content");
            double h = content == null ? 0 : content.getBoundsInLocal().getHeight();
            if (h > 0) source.setScrollTop(h * target / total);
        });
    }

    private static int lines(String text) {
        int lines = 1;
        for (int i = 0; i < text.length(); i++) if (text.charAt(i) == '\n') lines++;
        return lines;
    }

    private String sourceText() {
        Class<?> cls = variant.source();
        if (cls == null) return "// This variant names no source.";
        String text = sources.of(cls);
        return text != null ? text : sources.missing(cls);
    }

    private static Node failure(Throwable t) {
        StringWriter trace = new StringWriter();
        t.printStackTrace(new PrintWriter(trace));
        Label what = new Label("This variant failed to build: " + t);
        Fonts.use(what, Fonts.TEXT);
        what.getStyleClass().add("abanico-failure-title");
        what.setWrapText(true);
        TextArea detail = new TextArea(trace.toString());
        detail.setEditable(false);
        detail.setPrefRowCount(8);
        detail.getStyleClass().add("abanico-source");
        Fonts.use(detail, Fonts.MONO);
        VBox box = new VBox(6, what, detail);
        box.getStyleClass().add("abanico-failure");
        return box;
    }

    VariantSpec variant() {
        return variant;
    }

    /** The context the variant's node was made with. */
    VariantContext context() {
        return context;
    }

    /** The variant's node, or {@code null} when it failed to build. */
    Node component() {
        return component;
    }

    /** What the variant threw while being built, or {@code null}. */
    Throwable failure() {
        return failure;
    }

    StackPane stage() {
        return stage;
    }

    /** The variant's stage as plugins see it. */
    VariantStage view() {
        return view;
    }

    /** The panel of the tab [name], or {@code null} when it is not there or not made yet. */
    Node panel(String name) {
        return panels.get(name);
    }

    /** The Source tab's text area, once opened. */
    TextArea source() {
        return source;
    }
}
