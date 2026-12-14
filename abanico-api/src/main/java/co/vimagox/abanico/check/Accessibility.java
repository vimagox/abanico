package co.vimagox.abanico.check;

import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextInputControl;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Paint;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Accessibility rules a variant's nodes are checked with, after CSS and layout. Each is a WCAG 2.2 success criterion as JavaFX can tell it:
 *
 * <ul>
 *     <li>{@code name} (error): a button, check box, toggle, link or menu button has text, or an accessible text (4.1.2: a screen reader
 *     says something).</li>
 *     <li>{@code label} (error): a text field, combo box, choice box, slider, spinner or picker has a {@link Label} for it
 *     ({@code setLabelFor}), an accessible text, or (a text field) a prompt (1.3.1, 4.1.2).</li>
 *     <li>{@code contrast} (error): text has a contrast of 4.5:1 with what is behind it; large text (24px, or 18.66px bold) 3:1 (1.4.3). The
 *     background is found from the regions behind the text (a gradient counts as its colours' average), so it is close, not exact. Disabled
 *     controls are left out, as WCAG leaves them.</li>
 *     <li>{@code target-size} (warning): a control one can reach with Tab is at least 24×24 (2.5.8; spacing can make a smaller one pass,
 *     which a check cannot see).</li>
 *     <li>{@code text-cut} (warning, checked with larger text, {@link #textCut}): a label, button or other labeled shows only part of its
 *     text, ended by an ellipsis (1.4.4: text can grow to 200% without losing content).</li>
 * </ul>
 */
public final class Accessibility {
    public static final String NAME = "name";
    public static final String LABEL = "label";
    public static final String CONTRAST = "contrast";
    public static final String TARGET_SIZE = "target-size";
    public static final String TEXT_CUT = "text-cut";

    private Accessibility() {}

    /** Checks [root] and every node under it, leaving out the rules in [allowed]. Call on the JavaFX thread, after CSS and layout. */
    public static List<Finding> check(Node root, Collection<String> allowed) {
        List<Finding> out = new ArrayList<>();
        List<Label> labels = new ArrayList<>();
        collectLabels(root, labels);
        walk(root, root, labels, allowed == null ? Collections.<String>emptySet() : allowed, out);
        return out;
    }

    public static List<Finding> check(Node root) {
        return check(root, null);
    }

    /**
     * The labeled nodes under [root] that show only part of their text (their skin's text ends with the ellipsis), as {@code text-cut}
     * warnings, unless [allowed] has the rule. Call on the JavaFX thread, after CSS and layout.
     */
    public static List<Finding> textCut(Node root, Collection<String> allowed) {
        List<Finding> out = new ArrayList<>();
        if (allowed == null || !allowed.contains(TEXT_CUT)) cut(root, out);
        return out;
    }

    private static void cut(Node n, List<Finding> out) {
        if (!n.isVisible()) return;
        if (n instanceof Labeled) {
            Labeled l = (Labeled) n;
            String full = l.getText();
            if (!blank(full) && !l.isWrapText()) {
                for (Node c : l.getChildrenUnmodifiable()) {
                    if (!(c instanceof Text)) continue;
                    String shown = ((Text) c).getText();
                    if (shown != null && !shown.equals(full) && !blank(l.getEllipsisString()) && shown.endsWith(l.getEllipsisString())) {
                        out.add(new Finding(TEXT_CUT, Finding.Level.WARNING, n, "shows only \"" + shown + "\": its text is cut, give it room to grow"));
                    }
                }
            }
        }
        if (n instanceof Parent) for (Node c : ((Parent) n).getChildrenUnmodifiable()) cut(c, out);
    }

    private static void collectLabels(Node n, List<Label> labels) {
        if (n instanceof Label) labels.add((Label) n);
        if (n instanceof Parent) for (Node c : ((Parent) n).getChildrenUnmodifiable()) collectLabels(c, labels);
    }

    private static void walk(Node n, Node root, List<Label> labels, Collection<String> allowed, List<Finding> out) {
        if (!n.isVisible()) return;
        if (!allowed.contains(NAME) && n instanceof ButtonBase) {
            ButtonBase b = (ButtonBase) n;
            if (blank(b.getText()) && blank(b.getAccessibleText())) {
                out.add(new Finding(NAME, Finding.Level.ERROR, n, "has no name: give it text, or setAccessibleText(...) when it shows only a graphic"));
            }
        }
        if (!allowed.contains(LABEL) && needsLabel(n) && blank(((Control) n).getAccessibleText()) && !labelled(n, labels)
                && !(n instanceof TextInputControl && !blank(((TextInputControl) n).getPromptText()))) {
            out.add(new Finding(LABEL, Finding.Level.ERROR, n, "has no label: a Label with setLabelFor(it), or setAccessibleText(...)"));
        }
        if (!allowed.contains(CONTRAST) && !n.isDisabled()) contrast(n, out);
        if (!allowed.contains(TARGET_SIZE) && n instanceof Control && n.isFocusTraversable() && !n.isDisabled()) {
            Bounds b = n.getLayoutBounds();
            if (b.getWidth() > 0 && b.getHeight() > 0 && (b.getWidth() < 24 || b.getHeight() < 24)) {
                out.add(new Finding(TARGET_SIZE, Finding.Level.WARNING, n,
                        String.format(Locale.ROOT, "is %.0f×%.0f: a target is at least 24×24, or has room around it", b.getWidth(), b.getHeight())));
            }
        }
        // The inside of an input control is its skin's (a date picker's text field is the picker): not checked again. A labeled's text is
        // checked as the labeled's; its graphic, and the content of panes, are walked.
        if (n instanceof Parent && !needsLabel(n)) {
            for (Node c : ((Parent) n).getChildrenUnmodifiable()) walk(c, root, labels, allowed, out);
        }
    }

    private static boolean needsLabel(Node n) {
        return n instanceof TextInputControl || n instanceof ComboBoxBase || n instanceof ChoiceBox || n instanceof Slider || n instanceof Spinner;
    }

    private static boolean labelled(Node n, List<Label> labels) {
        for (Label l : labels) if (l.getLabelFor() == n) return true;
        return false;
    }

    private static void contrast(Node n, List<Finding> out) {
        String text;
        Paint fill;
        Font font;
        if (n instanceof Labeled) {
            text = ((Labeled) n).getText();
            fill = ((Labeled) n).getTextFill();
            font = ((Labeled) n).getFont();
        } else if (n instanceof Text && !n.getClass().getSimpleName().equals("LabeledText")) {
            text = ((Text) n).getText();
            fill = ((Text) n).getFill();
            font = ((Text) n).getFont();
        } else {
            return;
        }
        if (blank(text) || !(fill instanceof Color) || n.getOpacity() == 0) return;
        Color fg = (Color) fill;
        Color bg = background(n);
        Color shown = over(fg, bg);
        double ratio = ratio(shown, bg);
        boolean bold = font.getStyle().toLowerCase(Locale.ROOT).contains("bold");
        boolean large = font.getSize() >= 24 || (bold && font.getSize() >= 18.66);
        double needed = large ? 3 : 4.5;
        if (ratio + 1e-9 < needed) {
            out.add(new Finding(CONTRAST, Finding.Level.ERROR, n, String.format(Locale.ROOT, "has a contrast of %.2f:1, needs %.1f:1 (%s on %s)", ratio,
                    needed, hex(shown), hex(bg))));
        }
    }

    /** The colour behind [n]: the backgrounds of it and the regions it is in, from the outermost, over white. */
    static Color background(Node n) {
        List<Region> chain = new ArrayList<>();
        for (Node at = n; at != null; at = at.getParent()) if (at instanceof Region) chain.add((Region) at);
        Collections.reverse(chain);
        Color c = Color.WHITE;
        for (Region r : chain) {
            Background b = r.getBackground();
            if (b == null) continue;
            for (BackgroundFill f : b.getFills()) {
                Color fc = colour(f.getFill());
                if (fc != null) c = over(fc, c);
            }
        }
        return c;
    }

    private static Color colour(Paint p) {
        if (p instanceof Color) return (Color) p;
        List<Stop> stops = p instanceof LinearGradient ? ((LinearGradient) p).getStops() : p instanceof RadialGradient ? ((RadialGradient) p).getStops() : null;
        if (stops == null || stops.isEmpty()) return null;
        double r = 0, g = 0, b = 0, a = 0;
        for (Stop s : stops) {
            r += s.getColor().getRed();
            g += s.getColor().getGreen();
            b += s.getColor().getBlue();
            a += s.getColor().getOpacity();
        }
        int k = stops.size();
        return new Color(r / k, g / k, b / k, a / k);
    }

    private static Color over(Color top, Color under) {
        double a = top.getOpacity();
        return new Color(top.getRed() * a + under.getRed() * (1 - a), top.getGreen() * a + under.getGreen() * (1 - a),
                top.getBlue() * a + under.getBlue() * (1 - a), 1);
    }

    /** WCAG contrast ratio of two opaque colours, 1 to 21. */
    public static double ratio(Color a, Color b) {
        double la = luminance(a), lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double luminance(Color c) {
        return 0.2126 * channel(c.getRed()) + 0.7152 * channel(c.getGreen()) + 0.0722 * channel(c.getBlue());
    }

    private static double channel(double v) {
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    private static String hex(Color c) {
        return String.format("#%02X%02X%02X", Math.round(c.getRed() * 255), Math.round(c.getGreen() * 255), Math.round(c.getBlue() * 255));
    }

    private static boolean blank(String s) {
        return s == null || s.trim().isEmpty();
    }

    /** What a rule found: the rule, whether it fails a check, the node and what is wrong. */
    public static final class Finding {
        public enum Level { ERROR, WARNING }

        private final String rule;
        private final Level level;
        private final Node node;
        private final String message;
        private final String condition;

        Finding(String rule, Level level, Node node, String message) {
            this(rule, level, node, message, null);
        }

        private Finding(String rule, Level level, Node node, String message, String condition) {
            this.rule = rule;
            this.level = level;
            this.node = node;
            this.message = message;
            this.condition = condition;
        }

        /** The same finding, found under [condition]: a theme's name, or a text size ({@code 200% text}). */
        public Finding in(String condition) {
            return new Finding(rule, level, node, message, condition);
        }

        /** What it was found under (a theme, a text size), or {@code null} as the variant starts. */
        public String condition() {
            return condition;
        }

        public String rule() {
            return rule;
        }

        public Level level() {
            return level;
        }

        public Node node() {
            return node;
        }

        public String message() {
            return message;
        }

        /** The node, as a person would point at it: {@code Button "Save"}, {@code TextField#name}. */
        public String where() {
            StringBuilder b = new StringBuilder(node.getClass().getSimpleName().isEmpty() ? node.getClass().getSuperclass().getSimpleName()
                    : node.getClass().getSimpleName());
            if (node.getId() != null) b.append('#').append(node.getId());
            String text = node instanceof Labeled ? ((Labeled) node).getText() : node instanceof TextInputControl ? ((TextInputControl) node).getText()
                    : node instanceof Text ? ((Text) node).getText() : null;
            if (!blank(text)) b.append(" \"").append(text.length() > 30 ? text.substring(0, 29) + "…" : text).append('"');
            return b.toString();
        }

        @Override
        public String toString() {
            return (level == Level.ERROR ? "" : "(warning) ") + (condition == null ? "" : "[" + condition + "] ") + rule + ": " + where() + " "
                    + message;
        }
    }
}
