package co.vimagox.abanico.app;

import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

/**
 * What the app and its variants print, in a panel at the foot of the window: {@code System.out} and {@code System.err} still print where they
 * did, and a copy goes here, with what is logged through {@code java.util.logging} (where JavaFX reports a style sheet's mistakes). It keeps the last {@link #MAX_CHARS} characters.
 */
final class Console extends BorderPane {
    static final int MAX_CHARS = 200_000;
    private static final StringBuilder LOG = new StringBuilder();
    private static volatile Console shown;
    private static boolean installed;

    private final TextArea text = new TextArea();

    Console(Runnable close) {
        getStyleClass().add("abanico-console");
        text.setEditable(false);
        text.setWrapText(false);
        text.getStyleClass().add("abanico-console-text");
        Label title = new Label("Console");
        title.getStyleClass().add("abanico-console-title");
        Button clear = new Button("Clear");
        clear.getStyleClass().add("abanico-link");
        clear.setOnAction(e -> {
            synchronized (LOG) {
                LOG.setLength(0);
            }
            text.clear();
        });
        Button hide = new Button("Hide");
        hide.getStyleClass().add("abanico-link");
        hide.setOnAction(e -> close.run());
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox bar = new HBox(8, title, gap, clear, hide);
        bar.getStyleClass().add("abanico-console-bar");
        setTop(bar);
        setCenter(text);
        synchronized (LOG) {
            text.setText(LOG.toString());
        }
        shown = this;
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
        System.setOut(tee(System.out));
        System.setErr(tee(System.err));
    }

    /** Copies what is logged to the console, as the console handler prints it. */
    private static final class Logged extends java.util.logging.Handler {
        Logged() {
            setFormatter(new java.util.logging.SimpleFormatter());
        }

        @Override
        public void publish(java.util.logging.LogRecord record) {
            if (!isLoggable(record)) return;
            try {
                append(getFormatter().format(record));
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

    /** What the console holds now (for tests). */
    static String log() {
        synchronized (LOG) {
            return LOG.toString();
        }
    }

    static void append(String s) {
        synchronized (LOG) {
            LOG.append(s);
            if (LOG.length() > MAX_CHARS) LOG.delete(0, LOG.length() - MAX_CHARS);
        }
        Console c = shown;
        if (c == null) return;
        if (Platform.isFxApplicationThread()) c.show(s); else Platform.runLater(() -> c.show(s));
    }

    private void show(String s) {
        text.appendText(s);
        if (text.getLength() > MAX_CHARS) text.deleteText(0, text.getLength() - MAX_CHARS);
    }

    private static PrintStream tee(PrintStream original) {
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
                append(new String(line.toByteArray(), StandardCharsets.UTF_8));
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
