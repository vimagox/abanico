package co.vimagox.abanico.app;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.SelectionMode;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * What the app and its variants print, in a panel at the foot of the window: {@code System.out} and {@code System.err} still print where they
 * did, and a copy goes here, with what is logged through {@code java.util.logging} (where JavaFX reports a style sheet's mistakes). A line
 * printed while a variant is built, or while an event goes through its card, carries the variant's name; a click on the name shows only that
 * variant's lines. Errors stand apart. It keeps the last {@link #MAX_LINES} lines.
 */
final class Console extends BorderPane {
    static final int MAX_LINES = 5000;

    /** The variant a line came from: its id, its component's id, and the name it shows by. */
    static final class Tag {
        final String variant;
        final String component;
        final String label;

        Tag(String variant, String component, String label) {
            this.variant = variant;
            this.component = component;
            this.label = label;
        }
    }

    /** One line: its text, without its line break; its variant, or {@code null}; and whether it is an error. */
    static final class Line {
        final String text;
        final Tag tag;
        final boolean error;

        Line(String text, Tag tag, boolean error) {
            this.text = text;
            this.tag = tag;
            this.error = error;
        }

        @Override
        public String toString() {
            return (tag == null ? "" : "[" + tag.label + "] ") + text;
        }
    }

    private static final List<Line> LOG = new ArrayList<>();
    /** The variant at work on this thread: set while one is built, or while an event goes through its card. */
    private static final ThreadLocal<Tag> CURRENT = new ThreadLocal<>();
    private static volatile Console shown;
    private static boolean installed;

    private final ObservableList<Line> lines = FXCollections.observableArrayList();
    private final FilteredList<Line> filtered = new FilteredList<>(lines);
    private final ListView<Line> list = new ListView<>(filtered);
    private final Label only = new Label();
    private final HBox filter;
    private Tag filterTag;

    /** [close] hides the panel; [open] opens a component, by its id. */
    Console(Runnable close, Consumer<String> open) {
        getStyleClass().add("abanico-console");
        list.getStyleClass().add("abanico-console-list");
        list.setCellFactory(v -> new Cell());
        list.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        list.setOnKeyPressed(e -> {
            if (COPY.match(e)) copy(list.getSelectionModel().getSelectedItems());
        });
        Label title = new Label("Console");
        title.getStyleClass().add("abanico-console-title");
        only.getStyleClass().add("abanico-console-only");
        Button openIt = link("Open", () -> {
            if (filterTag != null) open.accept(filterTag.component);
        });
        Button all = link("All lines", () -> filter(null));
        filter = new HBox(8, only, openIt, all);
        filter.setAlignment(Pos.CENTER_LEFT);
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        Button copy = link("Copy", () -> copy(list.getSelectionModel().getSelectedItems().isEmpty() ? filtered
                : list.getSelectionModel().getSelectedItems()));
        Button clear = link("Clear", () -> {
            synchronized (LOG) {
                LOG.clear();
            }
            lines.clear();
        });
        Button hide = link("Hide", close);
        HBox bar = new HBox(8, title, filter, gap, copy, clear, hide);
        bar.getStyleClass().add("abanico-console-bar");
        setTop(bar);
        setCenter(list);
        filter(null);
        synchronized (LOG) {
            lines.setAll(LOG);
        }
        if (!lines.isEmpty()) list.scrollTo(filtered.size() - 1);
        sceneProperty().addListener((o, was, now) -> {
            if (now == null || !stale) return;
            stale = false;
            synchronized (LOG) {
                lines.setAll(LOG);
            }
            if (!filtered.isEmpty()) list.scrollTo(filtered.size() - 1);
        });
        shown = this;
    }

    /** Whether lines came while it was off screen. */
    private boolean stale;

    private static final KeyCombination COPY = new KeyCodeCombination(KeyCode.C, KeyCombination.SHORTCUT_DOWN);

    private static Button link(String text, Runnable action) {
        Button b = new Button(text);
        b.getStyleClass().add("abanico-link");
        b.setOnAction(e -> action.run());
        return b;
    }

    /** Shows only [tag]'s lines; {@code null}, all of them. */
    void filter(Tag tag) {
        filterTag = tag;
        filtered.setPredicate(tag == null ? null : line -> line.tag != null && line.tag.variant.equals(tag.variant));
        only.setText(tag == null ? "" : "Only " + tag.label);
        filter.setVisible(tag != null);
        filter.setManaged(tag != null);
        if (!filtered.isEmpty()) list.scrollTo(filtered.size() - 1);
    }

    /** The lines shown, as they are filtered. */
    List<Line> shownLines() {
        return filtered;
    }

    private static void copy(List<Line> some) {
        StringBuilder text = new StringBuilder();
        for (Line l : some) text.append(l).append('\n');
        ClipboardContent content = new ClipboardContent();
        content.putString(text.toString());
        Clipboard.getSystemClipboard().setContent(content);
    }

    /** A line: the variant's name, when it has one, as a link that shows only its lines, then the text. */
    private final class Cell extends ListCell<Line> {
        private final Button tag = new Button();
        private final Label text = new Label();
        private final HBox box = new HBox(8, tag, text);

        Cell() {
            tag.getStyleClass().add("abanico-console-tag");
            tag.setMinWidth(Region.USE_PREF_SIZE);
            tag.setOnAction(e -> {
                if (getItem() != null) filter(getItem().tag);
            });
            text.getStyleClass().add("abanico-console-line");
            Fonts.use(text, Fonts.MONO);
            // a long line is not cut: the list scrolls sideways to it
            text.setMinWidth(Region.USE_PREF_SIZE);
            box.setAlignment(Pos.CENTER_LEFT);
        }

        @Override
        protected void updateItem(Line line, boolean empty) {
            super.updateItem(line, empty);
            setText(null);
            if (empty || line == null) {
                setGraphic(null);
                return;
            }
            boolean tagged = line.tag != null;
            // the name once for a run of the same variant's lines (a stack trace), the rest aligned under it
            int i = getIndex();
            Line before = i > 0 && i - 1 < getListView().getItems().size() ? getListView().getItems().get(i - 1) : null;
            boolean again = tagged && before != null && before.tag != null && before.tag.variant.equals(line.tag.variant);
            tag.setVisible(tagged && !again);
            tag.setManaged(tagged);
            if (tagged) {
                tag.setText(line.tag.label);
                tag.setAccessibleText("Show only " + line.tag.label);
            }
            text.setText(line.text);
            text.getStyleClass().remove("abanico-console-error");
            if (line.error) text.getStyleClass().add("abanico-console-error");
            setGraphic(box);
        }
    }

    /** Marks this thread's lines as [tag]'s, until {@link #leave}; returns the tag it had. */
    static Tag enter(Tag tag) {
        Tag was = CURRENT.get();
        CURRENT.set(tag);
        return was;
    }

    /** Gives this thread back the tag [was] (from {@link #enter}). */
    static void leave(Tag was) {
        if (was == null) CURRENT.remove(); else CURRENT.set(was);
    }

    /** Copies {@code System.out} and {@code System.err} to the console from now on. Once per JVM. */
    static synchronized void install() {
        if (installed) return;
        installed = true;
        // Logging's handlers print to the System.err they were made with: make them now, on the stream as it is, and copy what is
        // logged here (JavaFX's CSS and binding warnings among it), so it shows once whichever came first
        java.util.logging.Logger root = java.util.logging.Logger.getLogger("");
        root.getHandlers();
        root.addHandler(new Logged());
        System.setOut(tee(System.out, false));
        System.setErr(tee(System.err, true));
    }

    /** Copies what is logged to the console, as the console handler prints it; a warning or worse is an error. */
    private static final class Logged extends java.util.logging.Handler {
        Logged() {
            setFormatter(new java.util.logging.SimpleFormatter());
        }

        @Override
        public void publish(java.util.logging.LogRecord record) {
            if (!isLoggable(record)) return;
            try {
                append(getFormatter().format(record), record.getLevel().intValue() >= java.util.logging.Level.WARNING.intValue());
            } catch (RuntimeException ignored) {
                // the console is a copy: never fail the log
            }
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    }

    /** What the console holds now, a line each, with its variant's name in brackets (for tests). */
    static String log() {
        StringBuilder out = new StringBuilder();
        synchronized (LOG) {
            for (Line l : LOG) out.append(l).append('\n');
        }
        return out.toString();
    }

    /** The lines it holds now (for tests). */
    static List<Line> snapshot() {
        synchronized (LOG) {
            return new ArrayList<>(LOG);
        }
    }

    /** Adds [text]'s lines, from the variant at work on this thread, if any. */
    static void append(String text, boolean error) {
        Tag tag = CURRENT.get();
        List<Line> added = new ArrayList<>();
        for (String s : text.split("\r?\n")) added.add(new Line(s, tag, error));
        synchronized (LOG) {
            LOG.addAll(added);
            if (LOG.size() > MAX_LINES) LOG.subList(0, LOG.size() - MAX_LINES).clear();
        }
        Console c = shown;
        if (c != null) c.later(added);
    }

    /** Lines waiting to be shown; guarded by itself. */
    private final List<Line> pending = new ArrayList<>();

    /**
     * Shows [added] on the next turn of the FX thread, with whatever else came meanwhile, never from inside a print: a warning that
     * showing a line causes (in the list's own layout) then comes as one more line, not as a loop.
     */
    private void later(List<Line> added) {
        boolean first;
        synchronized (pending) {
            first = pending.isEmpty();
            pending.addAll(added);
        }
        if (first) Platform.runLater(() -> {
            List<Line> batch;
            synchronized (pending) {
                batch = new ArrayList<>(pending);
                pending.clear();
            }
            show(batch);
        });
    }

    private void show(List<Line> added) {
        // off screen, it only keeps them: its list would be styled away from the window's colours
        if (getScene() == null || getScene().getWindow() == null || !getScene().getWindow().isShowing()) {
            stale = true;
            return;
        }
        if (stale) {
            stale = false;
            synchronized (LOG) {
                lines.setAll(LOG);
            }
        } else {
            lines.addAll(added);
        }
        if (lines.size() > MAX_LINES) lines.remove(0, lines.size() - MAX_LINES);
        if (!filtered.isEmpty()) list.scrollTo(filtered.size() - 1);
    }

    private static PrintStream tee(PrintStream original, boolean error) {
        OutputStream copy = new OutputStream() {
            private final ByteArrayOutputStream line = new ByteArrayOutputStream();

            @Override
            public synchronized void write(int b) {
                line.write(b);
                if (b == '\n') flush();
            }

            @Override
            public synchronized void flush() {
                if (line.size() == 0) return;
                append(new String(line.toByteArray(), StandardCharsets.UTF_8), error);
                line.reset();
            }
        };
        OutputStream both = new OutputStream() {
            @Override
            public void write(int b) {
                original.write(b);
                try {
                    copy.write(b);
                } catch (java.io.IOException ignored) {
                    // the console is a copy: never fail the print
                }
            }

            @Override
            public void write(byte[] b, int off, int len) {
                original.write(b, off, len);
                for (int i = off; i < off + len; i++) {
                    try {
                        copy.write(b[i]);
                    } catch (java.io.IOException ignored) {
                        // as above
                    }
                }
            }

            @Override
            public void flush() {
                original.flush();
                try {
                    copy.flush();
                } catch (java.io.IOException ignored) {
                    // as above
                }
            }
        };
        try {
            return new PrintStream(both, true, "UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
