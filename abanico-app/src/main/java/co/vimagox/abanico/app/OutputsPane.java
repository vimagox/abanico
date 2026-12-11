package co.vimagox.abanico.app;

import co.vimagox.abanico.Output;
import co.vimagox.abanico.VariantContext;
import javafx.collections.ListChangeListener;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** What a variant put out, newest last: when (from its making), the output's name and the value. */
final class OutputsPane extends VBox {
    private final ListView<Output> log = new ListView<>();

    OutputsPane(VariantContext context) {
        super(6);
        getStyleClass().add("abanico-outputs");
        setStyle(Fonts.style(Fonts.TEXT));

        Label declared = new Label(context.outputNames().isEmpty() ? "No outputs declared" : String.join(" · ", context.outputNames()));
        declared.getStyleClass().add("abanico-muted");
        declared.setWrapText(true);
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        Button clear = new Button("Clear");
        clear.getStyleClass().add("abanico-link");
        clear.setOnAction(e -> context.outputs().clear());
        HBox bar = new HBox(8, declared, gap, clear);
        bar.setAlignment(Pos.CENTER_LEFT);

        log.getStyleClass().add("abanico-log");
        log.setItems(context.outputs());
        log.setPrefHeight(150);
        log.setPlaceholder(placeholder());
        log.setCellFactory(v -> new ListCell<Output>() {
            @Override
            protected void updateItem(Output item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : line(item));
            }
        });
        log.setStyle(Fonts.style(Fonts.MONO));
        context.outputs().addListener((ListChangeListener<Output>) c -> {
            if (!log.getItems().isEmpty()) log.scrollTo(log.getItems().size() - 1);
        });
        getChildren().addAll(bar, log);
    }

    private static Label placeholder() {
        Label none = new Label("Nothing yet: use the variant");
        none.getStyleClass().add("abanico-muted");
        none.setStyle(Fonts.style(Fonts.TEXT));
        return none;
    }

    static String line(Output o) {
        return String.format("%6.2fs  %-10s %s", o.millis() / 1000.0, o.name(), o.text());
    }

    ListView<Output> log() {
        return log;
    }
}
