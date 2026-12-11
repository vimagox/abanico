package co.vimagox.abanico.app;

import javafx.scene.text.Font;

import java.util.List;

/**
 * The brand's typefaces when the system has them, else close ones it has: Sora for headings, Inter for text, JetBrains Mono for code. JavaFX
 * CSS takes one family per rule, so the choice is made here, once.
 */
final class Fonts {
    static final String DISPLAY = first("Sora", "Inter", "Segoe UI", "Helvetica Neue", "System");
    static final String TEXT = first("Inter", "Segoe UI", "Helvetica Neue", "System");
    static final String MONO = first("JetBrains Mono", "SF Mono", "Menlo", "Consolas", "DejaVu Sans Mono", "Monospaced");

    private Fonts() {}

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

    /** An inline style for [family] (quoted for CSS). */
    static String style(String family) {
        return "-fx-font-family: \"" + family.replace("\"", "") + "\";";
    }
}
