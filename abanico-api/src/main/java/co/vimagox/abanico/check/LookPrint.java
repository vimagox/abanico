package co.vimagox.abanico.check;

import co.vimagox.abanico.ComponentSpec;
import co.vimagox.abanico.VariantContext;
import co.vimagox.abanico.VariantSpec;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Labeled;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Border;
import javafx.scene.layout.BorderStroke;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Paint;
import javafx.scene.paint.RadialGradient;
import javafx.scene.shape.Shape;
import javafx.scene.text.Text;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.UnaryOperator;

/**
 * A short fingerprint of a component's look, kept with its acceptance: a different one says the look changed since. For every variant
 * (built as it starts; those without a picture, which move, are left out) it reads each node's class, style classes, id, inline style and
 * pseudo-classes, the colours JavaFX resolved (fills, borders, text, shapes) and opacity, and the content of every style sheet that applies
 * but JavaFX's own. Sizes, places, fonts as drawn and text are left out: they differ from one system to another. Colours can differ from one
 * JavaFX version to another, so a fingerprint names its version ({@code fx8:...}) and is compared only with one of the same.
 */
public final class LookPrint {
    private LookPrint() {}

    /** The JavaFX version a fingerprint is taken on: {@code fx8}, {@code fx21}. */
    public static String version() {
        String v = System.getProperty("javafx.runtime.version", System.getProperty("javafx.version", "0"));
        int end = 0;
        while (end < v.length() && Character.isDigit(v.charAt(end))) end++;
        return "fx" + (end == 0 ? "0" : v.substring(0, end));
    }

    /** The fingerprint of [component] shown with [stylesheets] (URLs): {@code fx8:} and 16 hex digits. Call on the JavaFX thread. */
    public static String of(ComponentSpec component, List<String> stylesheets) {
        return of(component, stylesheets, url -> url);
    }

    /**
     * {@link #of(ComponentSpec, List)}, reading each style sheet's content from the URL [readFrom] gives for it: where a sheet is edited, when
     * that is not where it was loaded from.
     */
    public static String of(ComponentSpec component, List<String> stylesheets, UnaryOperator<String> readFrom) {
        StringBuilder b = new StringBuilder();
        TreeMap<String, String> sheets = new TreeMap<>();
        for (String s : stylesheets) sheets.put(s, null);
        for (VariantSpec v : component.variants()) {
            if (!v.picture()) continue;
            b.append("variant ").append(v.title()).append('\n');
            try {
                Node node = v.create(new VariantContext(v));
                StackPane root = VariantCheck.stage(node, stylesheets);
                new Scene(root, 640, 1);
                root.applyCss();
                root.resize(640, Math.max(1, Math.ceil(root.prefHeight(640))));
                root.layout();
                root.applyCss();
                read(node, 1, b, sheets);
            } catch (Throwable t) {
                b.append("  failed ").append(t.getClass().getName()).append('\n');
            }
        }
        // the sheets' content, whatever their URLs (a jar's, a folder's): an edit anywhere in them is a change
        for (String url : sheets.keySet()) b.append("sheet ").append(content(readFrom.apply(url))).append('\n');
        return version() + ":" + sha256(b.toString()).substring(0, 16);
    }

    private static void read(Node n, int depth, StringBuilder b, TreeMap<String, String> sheets) {
        for (int i = 0; i < depth; i++) b.append("  ");
        b.append(n.getClass().getName());
        if (n.getId() != null) b.append(" #").append(n.getId());
        if (!n.getStyleClass().isEmpty()) b.append(" .").append(String.join(".", n.getStyleClass()));
        if (n.getStyle() != null && !n.getStyle().isEmpty()) b.append(" style=").append(n.getStyle());
        Set<String> states = new TreeSet<>();
        for (PseudoClass p : n.getPseudoClassStates()) states.add(p.getPseudoClassName());
        if (!states.isEmpty()) b.append(" :").append(String.join(":", states));
        if (!n.isVisible()) b.append(" hidden");
        if (n.getOpacity() != 1) b.append(String.format(Locale.ROOT, " opacity=%.3f", n.getOpacity()));
        if (n instanceof Region) {
            Region r = (Region) n;
            Background bg = r.getBackground();
            if (bg != null) {
                for (BackgroundFill f : bg.getFills()) b.append(" fill=").append(paint(f.getFill()));
                if (!bg.getImages().isEmpty()) b.append(" images=").append(bg.getImages().size());
            }
            Border border = r.getBorder();
            if (border != null) {
                for (BorderStroke s : border.getStrokes()) {
                    b.append(" stroke=").append(paint(s.getTopStroke())).append('/').append(paint(s.getRightStroke())).append('/')
                            .append(paint(s.getBottomStroke())).append('/').append(paint(s.getLeftStroke()));
                }
            }
            String ua = r.getUserAgentStylesheet();
            if (ua != null) sheets.put(ua, null);
        }
        if (n instanceof Labeled) b.append(" text-fill=").append(paint(((Labeled) n).getTextFill()));
        if (n instanceof Text) b.append(" fill=").append(paint(((Text) n).getFill()));
        else if (n instanceof Shape) b.append(" fill=").append(paint(((Shape) n).getFill())).append(" stroke=").append(paint(((Shape) n).getStroke()));
        b.append('\n');
        if (n instanceof Parent) {
            for (String s : ((Parent) n).getStylesheets()) sheets.put(s, null);
            for (Node c : ((Parent) n).getChildrenUnmodifiable()) read(c, depth + 1, b, sheets);
        }
    }

    /** A paint as text that is the same on every system: a colour's hex, a gradient's own text, else its kind. */
    static String paint(Paint p) {
        if (p == null) return "none";
        if (p instanceof Color) {
            Color c = (Color) p;
            return String.format(Locale.ROOT, "#%02x%02x%02x%02x", Math.round(c.getRed() * 255), Math.round(c.getGreen() * 255),
                    Math.round(c.getBlue() * 255), Math.round(c.getOpacity() * 255));
        }
        if (p instanceof LinearGradient || p instanceof RadialGradient) return p.toString();
        return p.getClass().getSimpleName();
    }

    /** A style sheet's content, its line ends made one; its URL when it cannot be read. */
    private static String content(String url) {
        try {
            URL u;
            if (url.contains(":")) {
                u = new URL(url);
            } else {
                ClassLoader l = Thread.currentThread().getContextClassLoader();
                String name = url.startsWith("/") ? url.substring(1) : url;
                u = l == null ? null : l.getResource(name);
                if (u == null) u = LookPrint.class.getResource("/" + name);
                if (u == null) return "unread " + url;
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = u.openStream()) {
                byte[] buf = new byte[8192];
                for (int k; (k = in.read(buf)) > 0; ) out.write(buf, 0, k);
            }
            return sha256(new String(out.toByteArray(), StandardCharsets.UTF_8).replace("\r\n", "\n"));
        } catch (Exception e) {
            return "unread " + url;
        }
    }

    private static String sha256(String text) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder();
            for (byte x : d) b.append(String.format("%02x", x));
            return b.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Whether two fingerprints can be compared: taken on the same JavaFX version. */
    public static boolean comparable(String a, String b) {
        return a != null && b != null && a.indexOf(':') > 0 && a.substring(0, a.indexOf(':')).equals(b.substring(0, Math.max(0, b.indexOf(':'))));
    }

    /** The JavaFX version a fingerprint names ({@code fx8}), or empty. */
    public static String versionOf(String print) {
        return print == null || print.indexOf(':') < 0 ? "" : print.substring(0, print.indexOf(':'));
    }
}
