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
 * (Enter opens the first component found, Escape clears it), when components are accepted which ones it shows (all, those not yet
 * accepted, a list's) and how many are, the tree of components by path, and at the foot the Console and the light or dark app.
 */
final class Sidebar extends VBox {
    private final Catalog catalog;
    private final Consumer<String> open;
    private final TextField search = new TextField();
    private final TreeView<Object> tree = new TreeView<>();
    private final Map<String, TreeItem<Object>> items = new LinkedHashMap<>();
    private final Accepting accepting;
    /** At the foot: how many components there are or, when they are accepted, how many of those shown are. */
    private final Label counts = new Label();
    private boolean selecting;

    /** [brand]: the app's own name and logo, shown instead of Abanico's; {@code null} for Abanico's. */
    Sidebar(Catalog catalog, Consumer<String> open, Runnable home, Button console, Button theme, AppBrand brand, Accepting accepting) {
        this.catalog = catalog;
        this.open = open;
        this.accepting = accepting;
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
            for (ComponentSpec c : catalog.search(search.getText())) {
                if (!accepting.shown(c)) continue;
                open.accept(c.id());
                return;
            }
        });
        search.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) search.clear();
        });

        tree.setShowRoot(false);
        tree.getStyleClass().add("abanico-tree");
        tree.setCellFactory(t -> new Cell(accepting));
        tree.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> {
            if (selecting || now == null) return;
            if (now.getValue() instanceof ComponentSpec) open.accept(((ComponentSpec) now.getValue()).id());
            else now.setExpanded(!now.isExpanded());
        });
        VBox.setVgrow(tree, Priority.ALWAYS);

        counts.getStyleClass().addAll("abanico-muted", "abanico-counts");
        // the buttons keep their size; a long count goes on two lines
        counts.setMinWidth(0);
        counts.setWrapText(true);
        console.setMinWidth(Region.USE_PREF_SIZE);
        theme.setMinWidth(Region.USE_PREF_SIZE);
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox foot = new HBox(8, counts, gap, console, theme);
        foot.setAlignment(Pos.CENTER_LEFT);
        foot.getStyleClass().add("abanico-sidebar-foot");

        VBox.setMargin(search, new javafx.geometry.Insets(0, 12, 6, 12));
        getChildren().addAll(header, search);
        if (accepting.on()) getChildren().add(accepted());
        getChildren().add(tree);
        // an app that shows its own brand keeps a quiet line for Abanico, under the tree on every page
        if (brand != null) getChildren().add(builtWith());
        getChildren().add(foot);
        fill("");
    }

    /** Which components the tree shows. */
    private HBox accepted() {
        javafx.scene.control.MenuButton show = Tool.choice("Show", accepting.views(), accepting.view(), accepting::view);
        show.getStyleClass().add("abanico-accept-view");
        show.setMinWidth(0);
        HBox row = new HBox(show);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("abanico-accept-row");
        return row;
    }

    /** Shows the tree again as the acceptances and the view now are. */
    void refresh() {
        fill(search.getText());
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
        int all = catalog.components().size();
        counts.setText(accepting.on() ? accepting.progress() : all + (all == 1 ? " component" : " components"));
        // a view other than all opens every group: what is left to look at is all there is
        boolean expand = searching || accepting.on() && !Accepting.ALL.equals(accepting.view());
        for (ComponentSpec c : catalog.search(query)) {
            if (!accepting.shown(c)) continue;
            TreeItem<Object> parent = root;
            StringBuilder path = new StringBuilder();
            List<String> parts = c.path();
            for (int i = 0; i < parts.size() - 1; i++) {
                path.append('/').append(parts.get(i));
                TreeItem<Object> g = groups.get(path.toString());
                if (g == null) {
                    // another library's group is marked as such: its components are to look at, not the workbench's own
                    g = new TreeItem<>(i == 0 && c.library() != null ? new Library(c.library()) : parts.get(i));
                    g.setExpanded(expand);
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

    /**
     * A group shows its name; a component its name, how many variants it has and, when accepted, a check (or "changed" when its look
     * changed since); another library's group says it is one.
     */
    private static final class Cell extends TreeCell<Object> {
        private final Accepting accepting;
        private final Label name = new Label();
        private final Label count = new Label();
        private final Label check = new Label("\u2713");
        private final HBox box = new HBox(6, name, count, check);

        Cell(Accepting accepting) {
            this.accepting = accepting;
            count.getStyleClass().add("abanico-tree-count");
            check.getStyleClass().add("abanico-tree-accepted");
            box.setAlignment(Pos.CENTER_LEFT);
        }

        @Override
        protected void updateItem(Object item, boolean empty) {
            super.updateItem(item, empty);
            getStyleClass().removeAll("abanico-tree-group", "abanico-tree-component", "abanico-tree-library");
            if (empty || item == null) {
                setAccessibleText(null);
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
                co.vimagox.abanico.check.Acceptances.Status status = accepting.status(c);
                boolean changed = status == co.vimagox.abanico.check.Acceptances.Status.CHANGED;
                boolean accepted = status != null && status != co.vimagox.abanico.check.Acceptances.Status.NOT_YET;
                check.setText(changed ? "changed" : "\u2713");
                check.getStyleClass().removeAll("abanico-tree-accepted", "abanico-tree-changed");
                check.getStyleClass().add(changed ? "abanico-tree-changed" : "abanico-tree-accepted");
                check.setVisible(accepted);
                check.setManaged(accepted);
                int n = c.variants().size();
                setAccessibleText(c.name() + ", " + n + (n == 1 ? " variant" : " variants")
                        + (changed ? ", changed since accepted" : accepted ? ", accepted" : ""));
                getStyleClass().add("abanico-tree-component");
            } else {
                check.setVisible(false);
                check.setManaged(false);
                setAccessibleText(null);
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
