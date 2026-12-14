package co.vimagox.abanico.check;

import co.vimagox.abanico.Input;
import co.vimagox.abanico.VariantContext;
import co.vimagox.abanico.VariantSpec;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.layout.StackPane;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Checks one variant: it builds; it takes CSS and lays out at a width; its nodes keep the {@link Accessibility} rules, as it starts and, when
 * asked, in each theme and with larger text (where a text cut short is a warning); and its picture is the approved one ({@link Approvals}).
 * Run on the JavaFX thread.
 */
public final class VariantCheck {
    private VariantCheck() {}

    /** How variants are checked. */
    public static final class Options {
        List<String> stylesheets = new ArrayList<>();
        double width = 640;
        Approvals approvals;
        int tolerance = 8;
        double maxRatio = 0.0005;
        boolean pictures = true;
        boolean accessibility = true;
        Map<String, List<String>> themes = new LinkedHashMap<>();
        List<Double> textScales = new ArrayList<>();

        /** The components' style sheets (URLs), as the variants are shown with. */
        public Options stylesheets(List<String> urls) {
            this.stylesheets = new ArrayList<>(urls);
            return this;
        }

        /** The width a variant is laid out at, and its picture taken at. 640 by default. */
        public Options width(double width) {
            this.width = width;
            return this;
        }

        /** Where pictures are kept; {@code null}: pictures are not taken. */
        public Options approvals(Approvals approvals) {
            this.approvals = approvals;
            return this;
        }

        /** How far a colour channel may be off (0 to 255) and what share of the pixels may differ, for a picture to be the approved one. */
        public Options tolerance(int channel, double ratio) {
            this.tolerance = channel;
            this.maxRatio = ratio;
            return this;
        }

        public Options pictures(boolean on) {
            this.pictures = on;
            return this;
        }

        public Options accessibility(boolean on) {
            this.accessibility = on;
            return this;
        }

        /**
         * Themes the accessibility rules are checked in too, by name: each its style sheets (URLs), added after the components' own, as
         * Abanico's Theme tool adds them. A dark theme is where contrast fails most.
         */
        public Options themes(Map<String, List<String>> themes) {
            this.themes = new LinkedHashMap<>(themes);
            return this;
        }

        /**
         * Text sizes the accessibility rules are checked at too, as scales of the system's (1.5, 2): as a person who reads with larger text
         * has it. There, a text cut short ({@link Accessibility#TEXT_CUT}) is a warning.
         */
        public Options textScales(List<Double> scales) {
            this.textScales = new ArrayList<>(scales);
            return this;
        }

        public Map<String, List<String>> themes() {
            return Collections.unmodifiableMap(themes);
        }

        public List<Double> textScales() {
            return Collections.unmodifiableList(textScales);
        }

        public Approvals approvals() {
            return approvals;
        }

        public double width() {
            return width;
        }

        public List<String> stylesheets() {
            return Collections.unmodifiableList(stylesheets);
        }
    }

    /** A picture's place against the approved one. */
    public enum Status {
        /** Pictures are off, for the variant or the checks, or it failed to build. */
        NOT_TAKEN,
        /** There is no approved picture on this platform yet. */
        NEW,
        /** It is the approved picture. */
        APPROVED,
        /** It is not the approved picture. */
        CHANGED
    }

    /** What checking a variant found. */
    public static final class Result {
        final VariantSpec spec;
        Throwable failure;
        final List<Accessibility.Finding> findings = new ArrayList<>();
        Status status = Status.NOT_TAKEN;
        Picture picture;
        Picture.Comparison comparison;
        Approval approval;
        Path received;
        Path approved;
        Path diff;

        Result(VariantSpec spec) {
            this.spec = spec;
        }

        public VariantSpec spec() {
            return spec;
        }

        /** What it threw while being built or laid out, or {@code null}. */
        public Throwable failure() {
            return failure;
        }

        public List<Accessibility.Finding> findings() {
            return Collections.unmodifiableList(findings);
        }

        public List<Accessibility.Finding> errors() {
            List<Accessibility.Finding> e = new ArrayList<>();
            for (Accessibility.Finding f : findings) if (f.level() == Accessibility.Finding.Level.ERROR) e.add(f);
            return e;
        }

        public Status status() {
            return status;
        }

        /** The picture taken, or {@code null}. */
        public Picture picture() {
            return picture;
        }

        /** How it compares with the approved one, or {@code null}. */
        public Picture.Comparison comparison() {
            return comparison;
        }

        /** The approval it was compared with, or {@code null}. */
        public Approval approval() {
            return approval;
        }

        public Path receivedPicture() {
            return received;
        }

        public Path approvedPicture() {
            return approved;
        }

        /** The picture of what differs, when it {@link Status#CHANGED}. */
        public Path diffPicture() {
            return diff;
        }

        /** Built, no accessibility errors, and not a changed picture (a new one passes: it waits for a person). */
        public boolean passed() {
            return failure == null && errors().isEmpty() && status != Status.CHANGED;
        }

        /** What was found, a line each. */
        public String report() {
            StringBuilder b = new StringBuilder(spec.id());
            if (failure != null) b.append("\n  failed to build: ").append(failure);
            for (Accessibility.Finding f : findings) b.append("\n  ").append(f);
            switch (status) {
                case NEW:
                    b.append("\n  picture: not approved on this platform yet; look at it in Abanico (Checks tab): ").append(received);
                    break;
                case CHANGED:
                    b.append("\n  picture: not the approved one, ").append(comparison).append("\n    approved ").append(approved)
                            .append("\n    received ").append(received).append("\n    diff     ").append(diff);
                    break;
                case APPROVED:
                    b.append("\n  picture: approved by ").append(approval == null ? "?" : approval.by());
                    break;
                default:
            }
            return b.toString();
        }

        @Override
        public String toString() {
            return report();
        }
    }

    /** Checks [spec] with its inputs as it starts with them. */
    public static Result run(VariantSpec spec, Options options) {
        Result r = new Result(spec);
        VariantContext ctx = new VariantContext(spec);
        StackPane root;
        try {
            Node node = spec.create(ctx);
            root = stage(node, options.stylesheets);
            new Scene(root, options.width, 1);
            settle(root, options.width);
        } catch (Throwable t) {
            r.failure = t;
            return r;
        }
        if (options.accessibility) r.findings.addAll(Accessibility.check(root.getChildren().get(0), spec.allowed()));
        if (options.pictures && spec.picture() && options.approvals != null) {
            try {
                picture(r, root, ctx, options);
            } catch (Throwable t) {
                r.failure = t;
            }
        }
        // the other conditions after the picture, which is taken as the variant starts
        if (options.accessibility && r.failure == null) {
            try {
                conditions(r, root, options);
            } catch (Throwable t) {
                r.failure = t;
            }
        }
        return r;
    }

    /**
     * The rules again in each theme and at each text size; what is found as the variant starts is not said again. The variant is made
     * again for each, in its theme from the start, as an app starts in it: a theme put on a tree already styled may leave a cell's
     * graphic in the old colours.
     */
    private static void conditions(Result r, StackPane root, Options o) {
        java.util.Set<String> said = new java.util.HashSet<>();
        for (Accessibility.Finding f : r.findings) said.add(f.toString());
        for (Map.Entry<String, List<String>> theme : o.themes.entrySet()) {
            List<String> sheets = new java.util.ArrayList<>(o.stylesheets);
            sheets.addAll(theme.getValue());
            Node node = again(r.spec, sheets, null, o.width);
            add(r, said, Accessibility.check(node, r.spec.allowed()), theme.getKey());
        }
        for (double scale : o.textScales) {
            String size = String.format(java.util.Locale.ROOT, "-fx-font-size: %.1fpx", javafx.scene.text.Font.getDefault().getSize() * scale);
            Node node = again(r.spec, o.stylesheets, size, o.width);
            String at = String.format(java.util.Locale.ROOT, "%.0f%% text", scale * 100);
            add(r, said, Accessibility.check(node, r.spec.allowed()), at);
            add(r, said, Accessibility.textCut(node, r.spec.allowed()), at);
        }
    }

    /** [spec] made again, on a stage of its own with [sheets] and the [style] given ({@code null}: none), laid out at [width]. */
    private static Node again(VariantSpec spec, List<String> sheets, String style, double width) {
        Node node = spec.create(new VariantContext(spec));
        StackPane root = stage(node, sheets);
        if (style != null) root.setStyle(style);
        new Scene(root, width, 1);
        settle(root, width);
        return node;
    }

    private static void add(Result r, java.util.Set<String> said, List<Accessibility.Finding> found, String condition) {
        for (Accessibility.Finding f : found) {
            if (said.contains(f.toString())) continue;
            r.findings.add(f.in(condition));
        }
    }

    /** Styles [root], sizes it to [width] and its height there, lays it out, and styles what the layout made (a list's cells). */
    static void settle(StackPane root, double width) {
        root.applyCss();
        double h = Math.max(1, Math.ceil(root.prefHeight(width)));
        root.resize(width, h);
        root.layout();
        root.applyCss();
    }

    /** The stage a variant is checked on: a {@code root} with the components' style sheets, like Abanico's, and a little room around it. */
    public static StackPane stage(Node node, List<String> stylesheets) {
        StackPane root = new StackPane(node);
        root.getStyleClass().add("root");
        root.getStylesheets().setAll(stylesheets);
        root.setAlignment(Pos.TOP_LEFT);
        root.setPadding(new Insets(8));
        return root;
    }

    private static void picture(Result r, StackPane root, VariantContext ctx, Options o) throws Exception {
        Approvals a = o.approvals;
        Picture p = Picture.of(root.snapshot(new SnapshotParameters(), null));
        r.picture = p;
        Map<String, String> inputs = new LinkedHashMap<>();
        for (Input<?> i : ctx.inputs()) inputs.put(i.name(), i.text());
        r.received = a.receive(r.spec, p, inputs);
        r.approved = a.approvedPicture(r.spec);
        r.approval = a.approval(r.spec);
        if (r.approval == null) {
            r.status = Status.NEW;
            return;
        }
        Picture approved = Picture.read(r.approved);
        r.comparison = p.sha256().equals(approved.sha256()) ? approved.compare(approved, 0, 0) : p.compare(approved, o.tolerance, o.maxRatio);
        if (r.comparison.same()) {
            r.status = Status.APPROVED;
        } else {
            r.status = Status.CHANGED;
            r.diff = a.diffPicture(r.spec);
            p.diff(approved, o.tolerance).write(r.diff);
        }
    }
}
