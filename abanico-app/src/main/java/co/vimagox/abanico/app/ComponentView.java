package co.vimagox.abanico.app;

import co.vimagox.abanico.ComponentSpec;
import co.vimagox.abanico.VariantSpec;
import javafx.beans.property.BooleanProperty;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A component's page: where it sits, its name and description, then every variant. As a fan the variants stand side by side, as many to a
 * row as fit; as a list, one under the other at the full width.
 */
final class ComponentView extends ScrollPane {
    static final double FAN_CARD_WIDTH = 440;

    private final ComponentSpec component;
    private final List<VariantCard> cards = new ArrayList<>();
    private final VBox list = new VBox(16);
    private final FlowPane fan = new FlowPane(16, 16);
    private final VBox page = new VBox(16);
    private final FlowPane pluginTools = new FlowPane(6, 6);
    private final Plugins plugins;

    ComponentView(ComponentSpec component, List<String> stylesheets, Sources sources, LiveStyles styles, Plugins plugins, BooleanProperty fanLayout,
                  BooleanProperty showSource) {
        this.component = component;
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
        HBox tools = new HBox(12, segments, pluginTools, source);
        tools.setAlignment(Pos.CENTER_LEFT);
        tools.getStyleClass().add("abanico-toolbar");
        // the tools wrap at the room the row leaves them, not at FlowPane's default 400 px, which the row's height would follow
        pluginTools.prefWrapLengthProperty().bind(javafx.beans.binding.Bindings.createDoubleBinding(
                () -> Math.max(1, tools.getWidth() - segments.prefWidth(-1) - source.prefWidth(-1) - 2 * tools.getSpacing()),
                tools.widthProperty()));
        Fonts.use(tools, Fonts.TEXT);
        page.getChildren().add(tools);

        int i = 0;
        for (VariantSpec v : component.variants()) {
            cards.add(new VariantCard(v, ++i, n, stylesheets, sources, styles, plugins, showSource));
        }
        fan.getStyleClass().add("abanico-fan");
        list.getStyleClass().add("abanico-list");
        page.getChildren().add(new Pane());
        arrange(fanLayout.get());
        javafx.beans.value.ChangeListener<Boolean> rearrange = (o, was, now) -> arrange(now);
        fanLayout.addListener(new javafx.beans.value.WeakChangeListener<>(rearrange));
        fan.setUserData(rearrange);
        setContent(page);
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
