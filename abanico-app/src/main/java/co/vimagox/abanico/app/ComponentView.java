package co.vimagox.abanico.app;

import co.vimagox.abanico.ComponentSpec;
import co.vimagox.abanico.VariantSpec;
import javafx.beans.property.BooleanProperty;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A component's page: where it sits, its name and description, then every variant. As a fan the variants stand side by side, in as many
 * columns as fit, each column stacking its own; as a list, one under the other at the full width. A card can be folded to its title, all at once, or kept to one open at a
 * time; which are folded and how far the page is scrolled are remembered for each component. When components are accepted, the page says
 * whether this one is, with Accept or Withdraw, and goes on to the next one to accept.
 */
final class ComponentView extends ScrollPane {
    static final double FAN_CARD_WIDTH = 440;

    private final ComponentSpec component;
    private final List<VariantCard> cards = new ArrayList<>();
    private final VBox list = new VBox(16);
    private final Fan fan = new Fan(16);
    private final VBox page = new VBox(16);
    private final FlowPane pluginTools = new FlowPane(6, 6);
    private final Plugins plugins;
    private final State state;
    private final BooleanProperty oneAtATime;
    private final Runnable changed;
    private final Button foldAll = new Button();
    private final Accepting accepting;
    private final java.util.function.Consumer<String> open;
    private final HBox acceptance = new HBox(10);
    private final javafx.beans.value.ChangeListener<Boolean> keepOne;
    /** The offset to scroll to once the page is laid out, or a negative number when there is none, or the person scrolled since. */
    private double scrollTo = -1;
    /** The card held in place while cards fold, and how far below the top of the view it is. */
    private VariantCard anchor;
    private double anchorAt;
    private boolean cascading;

    ComponentView(ComponentSpec component, List<String> stylesheets, Sources sources, LiveStyles styles, Plugins plugins, BooleanProperty fanLayout,
                  BooleanProperty showSource, BooleanProperty oneAtATime, State state, Runnable changed, Accepting accepting,
                  java.util.function.Consumer<String> open) {
        this.component = component;
        this.accepting = accepting;
        this.open = open;
        this.state = state;
        this.oneAtATime = oneAtATime;
        this.changed = changed;
        getStyleClass().add("abanico-page-scroll");
        setFitToWidth(true);

        page.getStyleClass().add("abanico-page");

        List<String> where = component.path().subList(0, component.path().size() - 1);
        if (!where.isEmpty()) {
            Label crumbs = new Label(String.join("  ›  ", where));
            crumbs.getStyleClass().add("abanico-crumbs");
            Fonts.use(crumbs, Fonts.TEXT);
            page.getChildren().add(crumbs);
        }

        Label name = new Label(component.name());
        name.getStyleClass().add("abanico-h1");
        Fonts.use(name, Fonts.DISPLAY);
        int n = component.variants().size();
        Label count = new Label(n == 1 ? "1 variant" : n + " variants");
        count.getStyleClass().add("abanico-count");
        Fonts.use(count, Fonts.TEXT);
        HBox title = new HBox(12, name, fanDots(), count);
        title.setAlignment(Pos.CENTER_LEFT);
        page.getChildren().add(title);

        if (component.description() != null && !component.description().trim().isEmpty()) {
            Label description = new Label(component.description());
            description.getStyleClass().add("abanico-lead");
            Fonts.use(description, Fonts.TEXT);
            description.setWrapText(true);
            page.getChildren().add(description);
        }

        if (accepting.acceptable(component)) {
            acceptance.getStyleClass().add("abanico-acceptance");
            acceptance.setAlignment(Pos.CENTER_LEFT);
            Fonts.use(acceptance, Fonts.TEXT);
            page.getChildren().add(acceptance);
            showAcceptance();
        }

        ToggleButton asFan = new ToggleButton("Fan");
        asFan.getStyleClass().add("abanico-segment");
        asFan.setSelected(fanLayout.get());
        // the words say the layout to anyone who has not read the docs; a screen reader hears them too
        asFan.setTooltip(new Tooltip("The variants side by side, as many to a row as fit"));
        asFan.setAccessibleHelp("The variants side by side");
        ToggleButton asList = new ToggleButton("List");
        asList.getStyleClass().add("abanico-segment");
        asList.setSelected(!fanLayout.get());
        asList.setTooltip(new Tooltip("The variants one under the other, at the full width"));
        asList.setAccessibleHelp("The variants one under the other");
        javafx.scene.control.ToggleGroup layout = new javafx.scene.control.ToggleGroup();
        asFan.setToggleGroup(layout);
        asList.setToggleGroup(layout);
        layout.selectedToggleProperty().addListener((o, was, now) -> {
            if (now == null) {
                // a segment stays chosen
                was.setSelected(true);
                return;
            }
            fanLayout.set(now == asFan);
        });
        // and the segments follow the layout when it changes elsewhere (another page, a plugin, a test)
        javafx.beans.value.ChangeListener<Boolean> follow = (o, was, now) -> (now ? asFan : asList).setSelected(true);
        fanLayout.addListener(new javafx.beans.value.WeakChangeListener<>(follow));
        asFan.setUserData(follow);
        ToggleButton source = new ToggleButton("Source");
        source.getStyleClass().add("abanico-toggle");
        source.selectedProperty().bindBidirectional(showSource);
        foldAll.getStyleClass().add("abanico-icon-button");
        foldAll.setOnAction(e -> {
            anchor = null;
            if (anyExpanded()) {
                for (VariantCard c : cards) c.expandedProperty().set(false);
            } else if (oneAtATime.get()) {
                expandOne(remembered());
            } else {
                for (VariantCard c : cards) c.expandedProperty().set(true);
            }
        });
        ToggleButton one = new ToggleButton();
        one.getStyleClass().add("abanico-icon-button");
        one.setGraphic(Icons.oneAtATime());
        one.setTooltip(new Tooltip("One variant open at a time"));
        one.setAccessibleText("One variant open at a time");
        one.selectedProperty().bindBidirectional(oneAtATime);
        HBox folding = new HBox(4, foldAll, one);
        folding.setAlignment(Pos.CENTER_LEFT);
        folding.setMinWidth(Region.USE_PREF_SIZE);
        HBox segments = new HBox(asFan, asList);
        segments.getStyleClass().add("abanico-segments");
        // a pill as tall as its buttons, whatever the height of the row, and never cut short
        segments.setMaxHeight(Region.USE_PREF_SIZE);
        segments.setMinWidth(Region.USE_PREF_SIZE);
        source.setMinWidth(Region.USE_PREF_SIZE);
        // the plugins' tools, made before the cards: they read what was chosen, which the cards are then shown with
        this.plugins = plugins;
        pluginTools.getStyleClass().add("abanico-plugin-tools");
        pluginTools.getChildren().setAll(plugins.toolbar());
        HBox.setHgrow(pluginTools, Priority.ALWAYS);
        HBox tools = new HBox(12, segments, folding, pluginTools, source);
        tools.setAlignment(Pos.CENTER_LEFT);
        tools.getStyleClass().add("abanico-toolbar");
        // the tools wrap at the room the row leaves them, not at FlowPane's default 400 px, which the row's height would follow
        pluginTools.prefWrapLengthProperty().bind(javafx.beans.binding.Bindings.createDoubleBinding(
                () -> Math.max(1, tools.getWidth() - segments.prefWidth(-1) - folding.prefWidth(-1) - source.prefWidth(-1) - 3 * tools.getSpacing()),
                tools.widthProperty()));
        Fonts.use(tools, Fonts.TEXT);
        page.getChildren().add(tools);

        int i = 0;
        for (VariantSpec v : component.variants()) {
            cards.add(new VariantCard(v, ++i, n, stylesheets, sources, styles, plugins, showSource));
        }
        markChanged();
        fold();
        fan.getStyleClass().add("abanico-fan");
        list.getStyleClass().add("abanico-list");
        page.getChildren().add(new Pane());
        arrange(fanLayout.get());
        javafx.beans.value.ChangeListener<Boolean> rearrange = (o, was, now) -> arrange(now);
        fanLayout.addListener(new javafx.beans.value.WeakChangeListener<>(rearrange));
        fan.setUserData(rearrange);
        keepOne = (o, was, now) -> {
            if (now) expandOne(firstExpanded() != null ? firstExpanded() : remembered());
        };
        oneAtATime.addListener(new javafx.beans.value.WeakChangeListener<>(keepOne));
        setContent(page);
        scroll();
    }

    /** Folds the cards as they were last time, then has each change remembered. */
    private void fold() {
        Set<String> folded = new HashSet<>(state.lines(key("folded")));
        for (VariantCard c : cards) c.expandedProperty().set(!folded.contains(c.variant().id()));
        if (oneAtATime.get()) {
            VariantCard open = firstExpanded();
            if (open != null) expandOne(remembered() != null && remembered().expandedProperty().get() ? remembered() : open);
        }
        for (VariantCard c : cards) {
            c.expandedProperty().addListener((o, was, now) -> {
                if (!cascading) hold(c);
                if (now) {
                    state.put(key("one"), c.variant().id());
                    if (oneAtATime.get()) {
                        cascading = true;
                        for (VariantCard other : cards) if (other != c) other.expandedProperty().set(false);
                        cascading = false;
                    }
                }
                rememberFolds();
            });
            // every step of a fold keeps the card held where it was on screen
            c.unfoldedProperty().addListener((o, was, now) -> keep());
        }
        rememberFolds();
    }

    private void rememberFolds() {
        List<String> folded = new ArrayList<>();
        for (VariantCard c : cards) if (!c.expandedProperty().get()) folded.add(c.variant().id());
        state.putLines(key("folded"), folded);
        boolean any = anyExpanded();
        foldAll.setGraphic(any ? Icons.foldAll() : Icons.unfoldAll());
        String what = any ? "Fold every variant to its title" : "Open the variants";
        foldAll.setTooltip(new Tooltip(what));
        foldAll.setAccessibleText(what);
        changed.run();
    }

    /** Opens [card] alone; with none, the first. */
    private void expandOne(VariantCard card) {
        VariantCard open = card != null ? card : cards.isEmpty() ? null : cards.get(0);
        if (open == null) return;
        for (VariantCard c : cards) if (c != open) c.expandedProperty().set(false);
        open.expandedProperty().set(true);
    }

    /** The card opened last, if it is still there. */
    private VariantCard remembered() {
        String id = state.get(key("one"), null);
        for (VariantCard c : cards) if (c.variant().id().equals(id)) return c;
        return null;
    }

    private VariantCard firstExpanded() {
        for (VariantCard c : cards) if (c.expandedProperty().get()) return c;
        return null;
    }

    private boolean anyExpanded() {
        return firstExpanded() != null;
    }

    /** Holds [card] where it is on screen while the cards fold and open: the title a person clicked stays under the pointer. */
    private void hold(VariantCard card) {
        if (getScene() == null) return;
        layout();
        anchor = card;
        anchorAt = top(card) - offset();
    }

    private void keep() {
        if (anchor == null || getScene() == null) return;
        layout();
        setOffset(Math.max(0, top(anchor) - anchorAt));
    }

    private double top(VariantCard card) {
        return page.sceneToLocal(card.localToScene(0, 0)).getY();
    }

    /** Scrolls to where the page was left, once it is tall enough, and from then on remembers where it is. */
    private void scroll() {
        double saved = state.getDouble(key("scroll"), 0);
        scrollTo = saved > 0 ? saved : -1;
        Runnable apply = () -> {
            if (scrollTo >= 0 && range() > 0) setOffset(scrollTo);
        };
        page.heightProperty().addListener((o, was, now) -> apply.run());
        viewportBoundsProperty().addListener((o, was, now) -> apply.run());
        // what the person does wins over what was remembered
        javafx.event.EventHandler<javafx.event.Event> mine = e -> scrollTo = -1;
        addEventFilter(ScrollEvent.SCROLL, mine::handle);
        addEventFilter(MouseEvent.MOUSE_PRESSED, mine::handle);
        addEventFilter(KeyEvent.KEY_PRESSED, mine::handle);
        vvalueProperty().addListener((o, was, now) -> {
            if (scrollTo < 0 && range() > 0 && getScene() != null) {
                state.putDouble(key("scroll"), offset());
                changed.run();
            }
        });
    }

    private double range() {
        return page.getHeight() - getViewportBounds().getHeight();
    }

    /** How far the page is scrolled, in pixels. */
    double offset() {
        return Math.max(0, getVvalue() * range());
    }

    private void setOffset(double y) {
        double r = range();
        if (r > 0) setVvalue(Math.min(1, y / r));
    }

    /** The state's key for [what] of this component. */
    private String key(String what) {
        return State.key(what, component.id());
    }

    private void arrange(boolean asFan) {
        fan.getChildren().clear();
        list.getChildren().clear();
        for (VariantCard c : cards) {
            if (asFan) {
                c.setPrefWidth(FAN_CARD_WIDTH);
                c.setMaxWidth(FAN_CARD_WIDTH);
            } else {
                c.setPrefWidth(Region.USE_COMPUTED_SIZE);
                c.setMaxWidth(Double.MAX_VALUE);
            }
        }
        if (asFan) fan.getChildren().addAll(cards); else list.getChildren().addAll(cards);
        page.getChildren().set(page.getChildren().size() - 1, asFan ? fan : list);
    }

    /**
     * Whether this component is accepted, by whom and when, or changed since (its look is not the one accepted), with Accept, Accept again or
     * Withdraw, and the next one to accept.
     */
    void showAcceptance() {
        if (!accepting.acceptable(component)) return;
        acceptance.getChildren().clear();
        co.vimagox.abanico.check.Acceptances.Status status = accepting.statusNow(component);
        co.vimagox.abanico.check.Acceptances.Acceptance a = accepting.of(component);
        String me = co.vimagox.abanico.check.Approvals.approver();
        if (a == null) {
            Button accept = new Button("Accept as " + me);
            accept.getStyleClass().add("abanico-toggle");
            accept.setTooltip(new Tooltip("You tried this component, every variant, and accept it as it is"));
            accept.setOnAction(e -> accepting.accept(component));
            Label not = new Label("Not accepted yet");
            not.getStyleClass().add("abanico-muted");
            acceptance.getChildren().addAll(accept, not);
        } else {
            String when = a.day().isEmpty() ? "" : " on " + a.day();
            Label by;
            if (status == co.vimagox.abanico.check.Acceptances.Status.CHANGED) {
                by = new Label("Changed since " + a.by() + " accepted it" + when + ": " + whatChanged());
                by.getStyleClass().add("abanico-changed");
                Button again = new Button("Accept again as " + me);
                again.getStyleClass().add("abanico-toggle");
                again.setTooltip(new Tooltip("Its look changed since it was accepted: you tried it again, and accept it as it is now"));
                again.setOnAction(e -> accepting.accept(component));
                acceptance.getChildren().add(again);
            } else {
                String elsewhere = status == co.vimagox.abanico.check.Acceptances.Status.ACCEPTED_ELSEWHERE
                        ? " (on " + co.vimagox.abanico.check.LookPrint.versionOf(a.look()).replace("fx", "JavaFX ") + ": not compared here)" : "";
                by = new Label("\u2713 Accepted by " + a.by() + when + elsewhere);
                by.setAccessibleText(by.getText().substring(2));
                by.getStyleClass().add("abanico-accepted");
            }
            Button withdraw = new Button("Withdraw");
            withdraw.getStyleClass().add("abanico-link");
            withdraw.setTooltip(new Tooltip("Take the acceptance back: the component is to be looked at again"));
            withdraw.setOnAction(e -> accepting.withdraw(component));
            acceptance.getChildren().addAll(by, withdraw);
        }
        ComponentSpec next = accepting.next(component);
        String previous = accepting.previous();
        if (next != null || previous != null) {
            Region gap = new Region();
            HBox.setHgrow(gap, Priority.ALWAYS);
            acceptance.getChildren().add(gap);
        }
        if (previous != null) {
            ComponentSpec p = accepting.find(previous);
            Button back = new Button("\u2039 Previous");
            back.getStyleClass().add("abanico-link");
            back.setAccessibleText("Previous: " + (p == null ? previous : p.name()));
            back.setTooltip(new Tooltip("Back to " + (p == null ? previous : p.name())));
            back.setOnAction(e -> {
                String id = accepting.back();
                if (id != null) open.accept(id);
            });
            acceptance.getChildren().add(back);
        }
        if (next != null) {
            Button go = new Button("Next to accept: " + next.name() + " \u203A");
            go.getStyleClass().add("abanico-link");
            go.setAccessibleText("Next to accept: " + next.name());
            go.setOnAction(e -> {
                accepting.leaving(component);
                open.accept(next.id());
            });
            acceptance.getChildren().add(go);
        }
        markChanged();
    }

    /** Has each card say whether its variant's look changed since the component was accepted. */
    private void markChanged() {
        List<String> changed = accepting.acceptable(component) && accepting.status(component) == co.vimagox.abanico.check.Acceptances.Status.CHANGED
                ? accepting.changedVariants(component) : java.util.Collections.<String>emptyList();
        for (VariantCard c : cards) c.changedSinceAccepted(changed.contains(c.variant().title()));
    }

    /** What changed since the component was accepted, as the page says it: its variants', or its style sheets. */
    private String whatChanged() {
        List<String> variants = accepting.changedVariants(component);
        if (!variants.isEmpty()) {
            return (variants.size() == 1 ? "the variant " : "the variants ") + String.join(", ", variants) + "; look at "
                    + (variants.size() == 1 ? "it" : "them") + " again";
        }
        if (accepting.sheetsChanged(component)) return "its style sheets changed; look at it again";
        return "look at it again";
    }

    /** Four dots in fan order: the brand's mark for "variants". */
    private static HBox fanDots() {
        HBox dots = new HBox(3);
        dots.setAlignment(Pos.CENTER);
        for (javafx.scene.paint.Color c : new javafx.scene.paint.Color[] {Brand.SUN, Brand.ORANGE, Brand.PINK, Brand.PLUM}) {
            dots.getChildren().add(new Circle(4, c));
        }
        return dots;
    }

    /** Makes the plugins' tools again, as they are now. */
    void remakeTools() {
        pluginTools.getChildren().setAll(plugins.toolbar());
    }

    ComponentSpec component() {
        return component;
    }

    /** Its cards, in order. */
    List<VariantCard> cards() {
        return Collections.unmodifiableList(cards);
    }
}
