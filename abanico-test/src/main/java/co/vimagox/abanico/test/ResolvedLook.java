package co.vimagox.abanico.test;

import co.vimagox.abanico.check.FxStarter;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Border;
import javafx.scene.layout.BorderStroke;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Paint;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * What JavaFX resolved for a node once its style sheets applied: its border and fill colours, its text colour and font, its cursor, opacity
 * and pseudo-classes. A way to check each state's look in a test without pictures: it fails when a rule stops applying (a selector that
 * loses, a looked-up colour not found, a pseudo-class never set), which is what changes between JavaFX versions, and it reads the same on
 * every machine.
 *
 * <pre>{@code
 * ResolvedLook rest = ResolvedLook.of(field, "/acme/acme.css");
 * ResolvedLook focused = ResolvedLook.read(field).stylesheets("/acme/acme.css").states("focused").look();
 * ResolvedLook box = ResolvedLook.read(checkBox).part(".box").states("selected").look();   // a part of a control
 * assertEquals("#C62828", ResolvedLook.of(invalid).border());
 * ResolvedLook.assertLooksApart(looks);                                                  // no two states look the same
 * }</pre>
 *
 * <p>A look is read once, on the JavaFX thread (started if need be), and kept: its methods can be called from any thread.
 *
 * <p><b>Border.</b> Modena draws most controls' borders as background fills, one inside the other, not as a {@link Border}: a text field is
 * a border-coloured fill with the inner colour one pixel in; a button and a check box's box have a highlight below, then the outer border,
 * the inner border and the body. So {@link #border()} is the region's border stroke when it has one, else the first fill drawn at the
 * region's edge (insets within half a pixel of 0: not a highlight or a focus glow outside it), when there are two fills or more.
 * {@link #borderFrom()} says which it was.
 *
 * <p><b>Colours</b> are {@code #RRGGBB}, or {@code #RRGGBBAA} when not opaque. A gradient's {@link Fill#colour() colour} is its last stop
 * (Modena's gradients end on the colour they are made from); {@link Fill#toString()} names every stop.
 */
public final class ResolvedLook {
    private final String what;
    private final List<Fill> fills;
    private final String border;
    private final String borderFrom;
    private final String text;
    private final String font;
    private final Cursor cursor;
    private final double opacity;
    private final Set<String> pseudoClasses;

    private ResolvedLook(Node node, String what) {
        this.what = what;
        List<Fill> f = new ArrayList<>();
        String b = null, from = "none";
        if (node instanceof Region) {
            Region r = (Region) node;
            if (r.getBackground() != null) for (BackgroundFill bf : r.getBackground().getFills()) f.add(new Fill(bf.getFill(), bf.getInsets()));
            Border border = r.getBorder();
            BorderStroke stroke = border == null || border.getStrokes().isEmpty() ? null : border.getStrokes().get(0);
            if (stroke != null && stroke.getWidths().getTop() > 0 && visible(stroke.getTopStroke())) {
                b = colour(stroke.getTopStroke());
                from = "the border's top stroke";
            } else if (f.size() >= 2) {
                for (int i = 0; i < f.size(); i++) {
                    if (f.get(i).atEdge) {
                        b = f.get(i).colour;
                        from = "fill " + (i + 1) + " of " + f.size() + " (" + f.get(i) + ", at the edge)";
                        break;
                    }
                }
            }
        }
        this.fills = Collections.unmodifiableList(f);
        this.border = b;
        this.borderFrom = from;
        Text t = firstText(node);
        this.text = t != null ? colour(t.getFill()) : null;
        Font face = t != null ? t.getFont() : null;
        this.font = face == null ? null : face.getFamily() + " " + trim(face.getSize());
        this.cursor = node.getCursor();
        this.opacity = node.getOpacity();
        Set<String> states = new TreeSet<>();
        for (PseudoClass p : node.getPseudoClassStates()) states.add(p.getPseudoClassName());
        this.pseudoClasses = Collections.unmodifiableSet(states);
    }

    /** [node]'s look as it is, with [stylesheets] (classpath resources such as {@code /acme/acme.css}, URLs or files) on its scene. */
    public static ResolvedLook of(Node node, String... stylesheets) {
        return read(node).stylesheets(stylesheets).look();
    }

    /** A reading of [node] to set up: its style sheets, the states to read it in, the part to read. */
    public static Reading read(Node node) {
        return new Reading(node);
    }

    /** How a node is read. */
    public static final class Reading {
        private final Node node;
        private final List<String> stylesheets = new ArrayList<>();
        private final List<String> states = new ArrayList<>();
        private String part;

        private Reading(Node node) {
            if (node == null) throw new IllegalArgumentException("No node to read");
            this.node = node;
        }

        /** Style sheets for its scene (after Modena): classpath resources ({@code /acme/acme.css}), URLs or files. */
        public Reading stylesheets(String... sheets) {
            for (String s : sheets) stylesheets.add(url(s));
            return this;
        }

        /**
         * Pseudo-classes to read it in ({@code "hover"}, {@code "focused"}, {@code "armed"}, {@code "selected"}, or one of the component's
         * own), set on the node while it is read and taken off again after. A state the component sets itself from a property (disabled,
         * a check box's selected, a field's own) is better set through that property, as the component would.
         */
        public Reading states(String... pseudoClasses) {
            Collections.addAll(states, pseudoClasses);
            return this;
        }

        /** Reads the first node under it that [selector] finds ({@code ".box"}, {@code ".mark"}), with the node's states. */
        public Reading part(String selector) {
            this.part = selector;
            return this;
        }

        /** Applies the style sheets and reads the look. */
        public ResolvedLook look() {
            try {
                return Platform.isFxApplicationThread() ? read() : FxStarter.call(this::read, 30);
            } catch (RuntimeException | Error e) {
                throw e;
            } catch (Exception e) {
                throw new IllegalStateException("Could not read the look of " + node, e);
            }
        }

        private ResolvedLook read() {
            Scene scene = node.getScene();
            Parent root;
            if (scene == null) {
                Node top = node;
                while (top.getParent() != null) top = top.getParent();
                // the node itself is never the root: Modena's .root rules (a background, the font) would reach it
                root = top != node && top instanceof Parent && !(top instanceof Group) ? (Parent) top : new StackPane(top);
                scene = new Scene(root);
            } else {
                root = scene.getRoot();
            }
            for (String s : stylesheets) if (!scene.getStylesheets().contains(s)) scene.getStylesheets().add(s);
            List<PseudoClass> added = new ArrayList<>();
            for (String s : states) {
                PseudoClass p = PseudoClass.getPseudoClass(s);
                if (!node.getPseudoClassStates().contains(p)) {
                    node.pseudoClassStateChanged(p, true);
                    added.add(p);
                }
            }
            try {
                root.applyCss();
                if (root.getScene().getWindow() == null) root.resize(Math.max(1, root.prefWidth(-1)), Math.max(1, root.prefHeight(-1)));
                root.layout();
                // a skin made by the first pass may have parts the CSS has not reached yet
                root.applyCss();
                Node target = node;
                String what = describe(node);
                if (part != null) {
                    target = node.lookup(part);
                    if (target == null || target == node) {
                        throw new IllegalArgumentException(what + " has no part " + part + " (its skin may not have one on this JavaFX)");
                    }
                    what += " " + part;
                }
                if (!states.isEmpty()) what += " :" + String.join(":", states);
                return new ResolvedLook(target, what);
            } finally {
                for (PseudoClass p : added) node.pseudoClassStateChanged(p, false);
                if (!added.isEmpty()) root.applyCss();
            }
        }
    }

    /** What was read: the node's kind, and its part and states. */
    public String what() {
        return what;
    }

    /** The background fills, from the first drawn (the outermost) to the last. */
    public List<Fill> fills() {
        return fills;
    }

    /** The border's colour (see the class's note on Modena), or {@code null} when it has none. */
    public String border() {
        return border;
    }

    /** Where {@link #border()} was read from: the border's stroke, or which fill. */
    public String borderFrom() {
        return borderFrom;
    }

    /** The inner colour: the last fill's, or {@code null} without fills. */
    public String fill() {
        return fills.isEmpty() ? null : fills.get(fills.size() - 1).colour;
    }

    /** The colour of its first text (a label's, a button's, a field's), or {@code null} when it has none. */
    public String text() {
        return text;
    }

    /** Its first text's font, as {@code "Family size"}, or {@code null}. */
    public String font() {
        return font;
    }

    /** Its cursor, or {@code null} when it sets none. */
    public Cursor cursor() {
        return cursor;
    }

    public double opacity() {
        return opacity;
    }

    /** The pseudo-classes it had while read, by name. */
    public Set<String> pseudoClasses() {
        return pseudoClasses;
    }

    /** What two looks are compared by: border, fill, text colour, opacity and cursor. */
    public String key() {
        return "border " + border + ", fill " + fill() + ", text " + text + ", opacity " + trim(opacity) + ", cursor " + cursor;
    }

    @Override
    public String toString() {
        return what + ": " + key() + "; fills " + fills + "; border from " + borderFrom + "; pseudo-classes " + pseudoClasses;
    }

    /**
     * Fails, naming them, when two of [looks] (by the name of the state each shows) look the same: the same border, fill, text colour,
     * opacity and cursor.
     */
    public static void assertLooksApart(Map<String, ResolvedLook> looks) {
        Map<String, String> seen = new LinkedHashMap<>();
        for (Map.Entry<String, ResolvedLook> e : looks.entrySet()) {
            String key = e.getValue().key();
            String twin = seen.get(key);
            if (twin != null) throw new AssertionError(twin + " and " + e.getKey() + " look the same: " + key);
            seen.put(key, e.getKey());
        }
    }

    /** [c] as {@code #RRGGBB}, or {@code #RRGGBBAA} when not opaque. */
    public static String hex(Color c) {
        String rgb = String.format(Locale.ROOT, "#%02X%02X%02X", channel(c.getRed()), channel(c.getGreen()), channel(c.getBlue()));
        return c.getOpacity() >= 1 ? rgb : rgb + String.format(Locale.ROOT, "%02X", channel(c.getOpacity()));
    }

    /** A background fill: its colour, whether it is a gradient, and how far in from the region's edge it is drawn. */
    public static final class Fill {
        private final String colour;
        private final boolean gradient;
        private final List<String> stops;
        private final String insets;
        private final boolean atEdge;

        Fill(Paint paint, Insets in) {
            List<Stop> s = paint instanceof LinearGradient ? ((LinearGradient) paint).getStops()
                    : paint instanceof RadialGradient ? ((RadialGradient) paint).getStops() : null;
            List<String> named = new ArrayList<>();
            if (s != null) for (Stop stop : s) named.add(hex(stop.getColor()) + " " + trim(stop.getOffset() * 100) + "%");
            this.gradient = s != null;
            this.stops = Collections.unmodifiableList(named);
            this.colour = ResolvedLook.colour(paint);
            this.insets = in.getTop() == in.getRight() && in.getRight() == in.getBottom() && in.getBottom() == in.getLeft() ? trim(in.getTop())
                    : trim(in.getTop()) + " " + trim(in.getRight()) + " " + trim(in.getBottom()) + " " + trim(in.getLeft());
            this.atEdge = Math.abs(in.getTop()) <= 0.5 && Math.abs(in.getRight()) <= 0.5 && Math.abs(in.getBottom()) <= 0.5
                    && Math.abs(in.getLeft()) <= 0.5;
        }

        /** A plain colour, or a gradient's last stop. */
        public String colour() {
            return colour;
        }

        public boolean isGradient() {
            return gradient;
        }

        /** A gradient's stops, as {@code "#RRGGBB 0%"}; empty for a plain colour. */
        public List<String> stops() {
            return stops;
        }

        /** Its insets, as in CSS: one value, or top right bottom left. */
        public String insets() {
            return insets;
        }

        @Override
        public String toString() {
            return (gradient ? "gradient(" + String.join(", ", stops) + ")" : colour) + " at " + insets;
        }
    }

    // ----- helpers -----

    private static String colour(Paint p) {
        if (p instanceof Color) return hex((Color) p);
        if (p instanceof LinearGradient) {
            List<Stop> s = ((LinearGradient) p).getStops();
            return s.isEmpty() ? null : hex(s.get(s.size() - 1).getColor());
        }
        if (p instanceof RadialGradient) {
            List<Stop> s = ((RadialGradient) p).getStops();
            return s.isEmpty() ? null : hex(s.get(s.size() - 1).getColor());
        }
        return p == null ? null : p.getClass().getSimpleName();
    }

    private static boolean visible(Paint p) {
        return p != null && !(p instanceof Color && ((Color) p).getOpacity() == 0);
    }

    private static Text firstText(Node n) {
        if (n instanceof Text) return (Text) n;
        if (n instanceof Parent) {
            for (Node c : ((Parent) n).getChildrenUnmodifiable()) {
                Text t = firstText(c);
                if (t != null) return t;
            }
        }
        return null;
    }

    private static String describe(Node n) {
        String id = n.getId() != null ? "#" + n.getId() : "";
        return n.getClass().getSimpleName() + id;
    }

    private static int channel(double v) {
        return (int) Math.round(Math.max(0, Math.min(1, v)) * 255);
    }

    private static String trim(double v) {
        double r = Math.round(v * 100) / 100.0;
        return r == Math.rint(r) ? String.valueOf((long) r) : String.valueOf(r);
    }

    private static String url(String sheet) {
        if (sheet.matches("[A-Za-z][A-Za-z0-9+.-]+:.*")) return sheet;
        String name = sheet.startsWith("/") ? sheet.substring(1) : sheet;
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        URL url = loader == null ? null : loader.getResource(name);
        if (url == null) url = ResolvedLook.class.getResource("/" + name);
        if (url != null) return url.toExternalForm();
        Path file = Paths.get(sheet);
        if (Files.isRegularFile(file)) return file.toAbsolutePath().toUri().toString();
        throw new IllegalArgumentException("No style sheet " + sheet + " on the classpath or on disk");
    }
}
