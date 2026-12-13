package co.vimagox.abanico.app;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The left of the window: the logo, Abanico's or the app's own (back to the home page), a search that narrows the tree as it is typed
 * (Enter opens the first component found, Escape clears it), the tree of components by path, and at the foot the Console and the light
 * or dark app.
 */
final class Sidebar extends VBox {
    private final Catalog catalog;
    private final Consumer<String> open;
    private final TextField search = new TextField();
    private final TreeView<Object> tree = new TreeView<>();
    private final Map<String, TreeItem<Object>> items = new LinkedHashMap<>();
    private boolean selecting;

    /** [brand]: the app's own name and logo, shown instead of Abanico's; {@code null} for Abanico's. */
    Sidebar(Catalog catalog, Consumer<String> open, Runnable home, Button console, Button theme, AppBrand brand) {
        this.catalog = catalog;
        this.open = open;
        getStyleClass().add("abanico-sidebar");
        Fonts.use(this, Fonts.TEXT);
        setSpacing(4);

        Button logo = new Button();
        logo.setGraphic(brand != null ? brand.logo(26) : Brand.logo(26, false));
        logo.getStyleClass().add("abanico-home-button");
        logo.setOnAction(e -> {
            tree.getSelectionModel().clearSelection();
            home.run();
        });
        logo.setAccessibleText(brand != null ? brand.name + ", home" : "Home");
        HBox header = new HBox(logo);
        header.getStyleClass().add("abanico-sidebar-header");

        search.setPromptText("Find a component or a variant");
        search.getStyleClass().add("abanico-search");
        search.textProperty().addListener((o, was, now) -> fill(now));
        search.setOnAction(e -> {
            List<ComponentSpec> found = catalog.search(search.getText());
            if (!found.isEmpty()) open.accept(found.get(0).id());
        });
        search.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) search.clear();
        });

        tree.setShowRoot(false);
        tree.getStyleClass().add("abanico-tree");
        tree.setCellFactory(t -> new Cell());
        tree.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> {
            if (selecting || now == null) return;
            if (now.getValue() instanceof ComponentSpec) open.accept(((ComponentSpec) now.getValue()).id());
            else now.setExpanded(!now.isExpanded());
        });
        VBox.setVgrow(tree, Priority.ALWAYS);

        int c = catalog.components().size();
        Label counts = new Label(c + (c == 1 ? " component" : " components"));
        counts.getStyleClass().add("abanico-muted");
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox foot = new HBox(8, counts, gap, console, theme);
        foot.setAlignment(Pos.CENTER_LEFT);
        foot.getStyleClass().add("abanico-sidebar-foot");

        VBox.setMargin(search, new javafx.geometry.Insets(0, 12, 6, 12));
        getChildren().addAll(header, search, tree);
        // an app that shows its own brand keeps a quiet line for Abanico, under the tree on every page
        if (brand != null) getChildren().add(builtWith());
        getChildren().add(foot);
        fill("");
    }

    /** "Built with Abanico", small and muted, with the fan after it, at the right; no background, so it suits the light app and the dark. */
    static HBox builtWith() {
        Label text = new Label("Built with Abanico");
        text.getStyleClass().add("abanico-muted");
        HBox line = new HBox(6, text, Brand.mark(12));
        line.setAlignment(Pos.CENTER_RIGHT);
        line.getStyleClass().add("abanico-built-with");
        line.setAccessibleText("Built with Abanico");
        return line;
    }

    TextField search() {
        return search;
    }

    TreeView<Object> tree() {
        return tree;
    }

    /** Shows [id] as the chosen component, opening its groups, without opening it again. */
    void select(String id) {
        TreeItem<Object> item = items.get(id);
        if (item == null && !search.getText().isEmpty()) {
            search.clear();
            item = items.get(id);
        }
        selecting = true;
        try {
            if (item == null) {
                tree.getSelectionModel().clearSelection();
                return;
            }
            for (TreeItem<Object> p = item.getParent(); p != null; p = p.getParent()) p.setExpanded(true);
            tree.getSelectionModel().select(item);
            int row = tree.getRow(item);
            if (row >= 0) tree.scrollTo(Math.max(0, row - 3));
        } finally {
            selecting = false;
        }
    }

    private void fill(String query) {
        Object chosen = tree.getSelectionModel().getSelectedItem() == null ? null : tree.getSelectionModel().getSelectedItem().getValue();
        boolean searching = query != null && !query.trim().isEmpty();
        TreeItem<Object> root = new TreeItem<>("");
        items.clear();
        Map<String, TreeItem<Object>> groups = new LinkedHashMap<>();
        for (ComponentSpec c : catalog.search(query)) {
            TreeItem<Object> parent = root;
            StringBuilder path = new StringBuilder();
            List<String> parts = c.path();
            for (int i = 0; i < parts.size() - 1; i++) {
                path.append('/').append(parts.get(i));
                TreeItem<Object> g = groups.get(path.toString());
                if (g == null) {
                    // another library's group is marked as such: its components are to look at, not the workbench's own
                    g = new TreeItem<>(i == 0 && c.library() != null ? new Library(c.library()) : parts.get(i));
                    g.setExpanded(searching);
                    parent.getChildren().add(g);
                    groups.put(path.toString(), g);
                }
                parent = g;
            }
            TreeItem<Object> leaf = new TreeItem<>(c);
            parent.getChildren().add(leaf);
            items.put(c.id(), leaf);
        }
        selecting = true;
        try {
            tree.setRoot(root);
            if (chosen instanceof ComponentSpec && items.containsKey(((ComponentSpec) chosen).id())) {
                TreeItem<Object> item = items.get(((ComponentSpec) chosen).id());
                for (TreeItem<Object> p = item.getParent(); p != null; p = p.getParent()) p.setExpanded(true);
                tree.getSelectionModel().select(item);
            }
        } finally {
            selecting = false;
        }
    }

    /** The group of another library's components. */
    static final class Library {
        final String name;

        Library(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    /** A group shows its name; a component its name and how many variants it has; another library's group says it is one. */
    private static final class Cell extends TreeCell<Object> {
        private final Label name = new Label();
        private final Label count = new Label();
        private final HBox box = new HBox(6, name, count);

        Cell() {
            count.getStyleClass().add("abanico-tree-count");
            box.setAlignment(Pos.CENTER_LEFT);
        }

        @Override
        protected void updateItem(Object item, boolean empty) {
            super.updateItem(item, empty);
            getStyleClass().removeAll("abanico-tree-group", "abanico-tree-component", "abanico-tree-library");
            if (empty || item == null) {
                setGraphic(null);
                setText(null);
                return;
            }
            setText(null);
            if (item instanceof ComponentSpec) {
                ComponentSpec c = (ComponentSpec) item;
                name.setText(c.name());
                count.setText(String.valueOf(c.variants().size()));
                count.setVisible(true);
                getStyleClass().add("abanico-tree-component");
            } else {
                name.setText(String.valueOf(item));
                boolean library = item instanceof Library;
                count.setText(library ? "library" : "");
                count.setVisible(library);
                getStyleClass().add("abanico-tree-group");
                if (library) getStyleClass().add("abanico-tree-library");
            }
            setGraphic(box);
        }
    }
}
