package co.vimagox.abanico.app;

import co.vimagox.abanico.VariantSpec;
import javafx.beans.property.BooleanProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;

/**
 * One variant in a component's page: its number, title and description, the variant itself on its stage, and its source when the Source
 * toggle is on. The stage has the style class {@code root} and the components' style sheets of its own, so their rules (their {@code .root}
 * colours too) apply to the variant and never to the app around it. A variant that fails to build shows what it threw instead.
 */
final class VariantCard extends VBox {
    private final VariantSpec variant;
    private final StackPane stage = new StackPane();
    private Node component;
    private Throwable failure;

    VariantCard(VariantSpec variant, int number, int of, List<String> stylesheets, Sources sources, BooleanProperty showSource) {
        this.variant = variant;
        getStyleClass().add("abanico-card");
        setSpacing(8);

        Label index = new Label(number + " / " + of);
        index.getStyleClass().add("abanico-card-index");
        index.setStyle(Fonts.style(Fonts.TEXT));
        Label title = new Label(variant.title());
        title.getStyleClass().add("abanico-card-title");
        title.setStyle(Fonts.style(Fonts.DISPLAY));
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox head = new HBox(8, title, gap, index);
        head.setAlignment(Pos.BASELINE_LEFT);
        getChildren().add(head);

        if (variant.description() != null && !variant.description().trim().isEmpty()) {
            Label description = new Label(variant.description());
            description.getStyleClass().add("abanico-card-description");
            description.setStyle(Fonts.style(Fonts.TEXT));
            description.setWrapText(true);
            description.setMaxWidth(Double.MAX_VALUE);
            getChildren().add(description);
        }

        stage.getStyleClass().addAll("root", "abanico-stage");
        stage.getStylesheets().setAll(stylesheets);
        stage.setMinHeight(variant.minHeight());
        stage.setAlignment(Pos.TOP_LEFT);
        VBox.setVgrow(stage, Priority.ALWAYS);
        try {
            component = variant.create();
            stage.getChildren().add(component);
        } catch (Throwable t) {
            failure = t;
            System.err.println("Abanico: variant " + variant.id() + " failed to build");
            t.printStackTrace();
            stage.getChildren().add(failure(t));
        }
        getChildren().add(stage);

        TextArea source = new TextArea();
        source.setEditable(false);
        source.getStyleClass().add("abanico-source");
        source.setStyle(Fonts.style(Fonts.MONO));
        source.visibleProperty().bind(showSource);
        source.managedProperty().bind(showSource);
        javafx.beans.value.ChangeListener<Boolean> fill = (o, was, now) -> {
            if (now && source.getText().isEmpty()) showSource(source, sources);
        };
        // weak: the window's toggle outlives the pages it shows
        showSource.addListener(new javafx.beans.value.WeakChangeListener<>(fill));
        source.setUserData(fill);
        if (showSource.get()) showSource(source, sources);
        source.setPrefRowCount(16);
        getChildren().add(source);
    }

    /** Fills [area] with the variant's source, scrolled to the line that names the variant (its title in quotes) when there is one. */
    private void showSource(TextArea area, Sources sources) {
        String text = sourceText(sources);
        area.setText(text);
        int at = text.indexOf("\"" + variant.title() + "\"");
        if (at < 0) return;
        int line = 0;
        for (int i = 0; i < at; i++) if (text.charAt(i) == '\n') line++;
        int lines = 1;
        for (int i = 0; i < text.length(); i++) if (text.charAt(i) == '\n') lines++;
        final int target = Math.max(0, line - 1);
        final int total = lines;
        javafx.application.Platform.runLater(() -> {
            javafx.scene.Node content = area.lookup(".content");
            double h = content == null ? 0 : content.getBoundsInLocal().getHeight();
            if (h > 0) area.setScrollTop(h * target / total);
        });
    }

    private String sourceText(Sources sources) {
        Class<?> cls = variant.source();
        if (cls == null) return "// This variant names no source.";
        String text = sources.of(cls);
        if (text != null) return text;
        StringBuilder b = new StringBuilder("// No source for ").append(cls.getName()).append(".\n// Looked in:");
        for (java.nio.file.Path p : sources.roots()) b.append("\n//   ").append(p);
        b.append("\n//   the classpath, next to the class");
        b.append("\n// Give the app its source folder: Abanico.create().sourceRoot(\"src/main/java\")");
        return b.toString();
    }

    private static Node failure(Throwable t) {
        StringWriter trace = new StringWriter();
        t.printStackTrace(new PrintWriter(trace));
        Label what = new Label("This variant failed to build: " + t);
        what.setStyle(Fonts.style(Fonts.TEXT));
        what.getStyleClass().add("abanico-failure-title");
        what.setWrapText(true);
        TextArea detail = new TextArea(trace.toString());
        detail.setEditable(false);
        detail.setPrefRowCount(8);
        detail.getStyleClass().add("abanico-source");
        detail.setStyle(Fonts.style(Fonts.MONO));
        VBox box = new VBox(6, what, detail);
        box.getStyleClass().add("abanico-failure");
        return box;
    }

    VariantSpec variant() {
        return variant;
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
}
