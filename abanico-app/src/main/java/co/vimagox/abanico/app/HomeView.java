package co.vimagox.abanico.app;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import javafx.geometry.Pos;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The page the app opens on: the logo (Abanico's, or the app's own with a quiet "Built with Abanico" at the foot), the catalog's name
 * and size, the components opened last, and a card per section (the first part of a component's path) with what is in it.
 */
final class HomeView extends ScrollPane {
    static final int PER_SECTION = 6;

    /** [brand]: the app's own name and logo, or {@code null} for Abanico's. */
    HomeView(String title, AppBrand brand, Catalog catalog, List<String> recents, Consumer<String> open) {
        getStyleClass().add("abanico-page-scroll");
        setFitToWidth(true);
        VBox page = new VBox(24);
        page.getStyleClass().addAll("abanico-page", "abanico-home");
        Fonts.use(page, Fonts.TEXT);

        VBox hero = new VBox(8);
        hero.getChildren().add(brand != null ? brand.logo(44) : Brand.logo(44, false));
        if (!"Abanico".equals(title) && (brand == null || !brand.name.equals(title))) {
            Label name = new Label(title);
            name.getStyleClass().add("abanico-h1");
            Fonts.use(name, Fonts.DISPLAY);
            hero.getChildren().add(name);
        }
        int components = catalog.components().size();
        int variants = catalog.variantCount();
        Label size = new Label(components + (components == 1 ? " component, " : " components, ")
                + variants + (variants == 1 ? " variant" : " variants"));
        size.getStyleClass().add("abanico-lead");
        hero.getChildren().add(size);
        page.getChildren().add(hero);

        if (components == 0) {
            Label none = new Label("Nothing to show yet. Register a co.vimagox.abanico.VariantSet in "
                    + "META-INF/services/co.vimagox.abanico.VariantSet, or add one with Abanico.create().add(...).");
            none.setWrapText(true);
            none.getStyleClass().add("abanico-empty");
            page.getChildren().add(none);
        }

        List<ComponentSpec> recent = new ArrayList<>();
        for (String id : recents) {
            ComponentSpec c = catalog.find(id);
            if (c != null && !c.variants().isEmpty()) recent.add(c);
        }
        if (!recent.isEmpty()) {
            VBox box = new VBox(6, heading("Opened recently"));
            FlowPane links = new FlowPane(12, 6);
            for (ComponentSpec c : recent) links.getChildren().add(link(c, open));
            box.getChildren().add(links);
            page.getChildren().add(box);
        }

        // by first part: the workbench's sections, then a card for each other library (its name is its components' first part)
        Map<String, List<ComponentSpec>> sections = new LinkedHashMap<>();
        for (ComponentSpec c : catalog.components()) {
            String section = c.path().size() > 1 ? c.path().get(0) : "Components";
            sections.computeIfAbsent(section, k -> new ArrayList<>()).add(c);
        }
        FlowPane cards = new FlowPane(16, 16);
        cards.getStyleClass().add("abanico-sections");
        for (Map.Entry<String, List<ComponentSpec>> e : sections.entrySet()) {
            VBox card = new VBox(6);
            card.getStyleClass().add("abanico-section-card");
            card.setPrefWidth(300);
            Label name = new Label(e.getKey());
            name.getStyleClass().add("abanico-h3");
            Fonts.use(name, Fonts.DISPLAY);
            int n = e.getValue().size();
            boolean library = e.getValue().get(0).library() != null;
            if (library) card.getStyleClass().add("abanico-section-library");
            Label count = new Label((n == 1 ? "1 component" : n + " components") + (library ? " from a library, to look at and try" : ""));
            count.getStyleClass().add("abanico-count");
            HBox head = new HBox(8, name, count);
            head.setAlignment(Pos.BASELINE_LEFT);
            card.getChildren().add(head);
            for (int i = 0; i < Math.min(PER_SECTION, n); i++) card.getChildren().add(link(e.getValue().get(i), open));
            if (n > PER_SECTION) {
                Label more = new Label("and " + (n - PER_SECTION) + " more in the tree");
                more.getStyleClass().add("abanico-muted");
                card.getChildren().add(more);
            }
            cards.getChildren().add(card);
        }
        page.getChildren().add(cards);
        if (brand != null) page.getChildren().add(builtWith());
        setContent(page);
    }

    /** "Built with Abanico", small and muted, with the fan: Abanico's line on an app that shows its own brand. */
    static HBox builtWith() {
        Label text = new Label("Built with Abanico");
        text.getStyleClass().add("abanico-muted");
        HBox line = new HBox(6, Brand.mark(12), text);
        line.setAlignment(Pos.CENTER_LEFT);
        line.getStyleClass().add("abanico-built-with");
        return line;
    }

    private static Label heading(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("abanico-h3");
        Fonts.use(l, Fonts.DISPLAY);
        return l;
    }

    private static Hyperlink link(ComponentSpec c, Consumer<String> open) {
        Hyperlink link = new Hyperlink(c.name());
        link.getStyleClass().add("abanico-component-link");
        link.setOnAction(e -> open.accept(c.id()));
        return link;
    }
}
