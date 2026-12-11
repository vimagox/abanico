package co.vimagox.abanico.app;

import javafx.scene.Node;
import javafx.scene.text.Font;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * The brand's typefaces when the system has them, else close ones it has: Sora for headings, Inter for text, JetBrains Mono for code. JavaFX
 * CSS takes one family per rule, so the choice is made here, once, and written to a small style sheet of three classes
 * ({@code .abanico-font-display}, {@code .abanico-font-text}, {@code .abanico-font-mono}) that the window adds after {@code abanico.css} and
 * before an app's own sheets. An app's sheet changes a face by setting the class's {@code -fx-font-family}: a style sheet, unlike an inline
 * style, can be overridden.
 */
final class Fonts {
    static final String DISPLAY = "abanico-font-display";
    static final String TEXT = "abanico-font-text";
    static final String MONO = "abanico-font-mono";

    private static String sheet;

    private Fonts() {}

    /** Gives [node] the face [face] (one of the classes above); its children inherit it. */
    static void use(Node node, String face) {
        node.getStyleClass().add(face);
    }

    /** The URL of the style sheet of the three faces, written once a run; {@code null} if it could not be written (the system font then). */
    static synchronized String stylesheet() {
        if (sheet != null) return sheet.isEmpty() ? null : sheet;
        String css = rule(DISPLAY, first("Sora", "Inter", "Segoe UI", "Helvetica Neue", "System"))
                + rule(TEXT, first("Inter", "Segoe UI", "Helvetica Neue", "System"))
                + rule(MONO, first("JetBrains Mono", "SF Mono", "Menlo", "Consolas", "DejaVu Sans Mono", "Monospaced"));
        try {
            // JavaFX 8 reads style sheets from URLs only (no data: URLs before JavaFX 17), so the sheet is a file of its own
            Path file = Files.createTempFile("abanico-fonts", ".css");
            file.toFile().deleteOnExit();
            Files.write(file, css.getBytes(StandardCharsets.UTF_8));
            sheet = file.toUri().toString();
        } catch (IOException | RuntimeException e) {
            sheet = "";
        }
        return sheet.isEmpty() ? null : sheet;
    }

    private static String rule(String face, String family) {
        return "." + face + " { -fx-font-family: \"" + family.replace("\"", "") + "\"; }\n";
    }

    private static String first(String... families) {
        List<String> installed;
        try {
            installed = Font.getFamilies();
        } catch (RuntimeException e) {
            return families[families.length - 1];
        }
        for (String f : families) if (installed.contains(f)) return f;
        return families[families.length - 1];
    }
}
