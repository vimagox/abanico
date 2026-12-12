package co.vimagox.abanico.cli;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import co.vimagox.abanico.Input;
import co.vimagox.abanico.VariantContext;
import co.vimagox.abanico.VariantSpec;
import co.vimagox.abanico.check.Accessibility;
import co.vimagox.abanico.check.Approvals;
import co.vimagox.abanico.check.VariantCheck;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The catalog as data: every component (id, path, description) and variant (id, title, description, source class, whether its picture is
 * checked, the rules it may break, its inputs with their kinds, starting values, choices and ranges, and its outputs). Each variant is made
 * once to learn its inputs and outputs, so call on the JavaFX thread.
 */
final class Manifest {
    static final int VERSION = 1;

    private Manifest() {}

    static Map<String, Object> of(Catalog catalog) {
        return of(catalog, id -> true);
    }

    /** The components with a variant [wanted], and those variants. */
    static Map<String, Object> of(Catalog catalog, java.util.function.Predicate<String> wanted) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("abanico", VERSION);
        m.put("platform", Approvals.platform());
        List<Object> components = new ArrayList<>();
        for (ComponentSpec c : catalog.components()) {
            Map<String, Object> cm = new LinkedHashMap<>();
            cm.put("id", c.id());
            cm.put("path", c.path());
            cm.put("name", c.name());
            cm.put("description", c.description());
            // another library's: shown, not checked here
            if (c.library() != null) cm.put("library", c.library());
            List<Object> variants = new ArrayList<>();
            for (VariantSpec v : c.variants()) if (wanted.test(v.id())) variants.add(variant(v));
            if (variants.isEmpty()) continue;
            cm.put("variants", variants);
            components.add(cm);
        }
        m.put("components", components);
        return m;
    }

    static Map<String, Object> variant(VariantSpec v) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", v.id());
        m.put("title", v.title());
        m.put("description", v.description());
        m.put("source", v.source() == null ? null : v.source().getName());
        m.put("picture", v.picture());
        m.put("allows", new ArrayList<>(v.allowed()));
        VariantContext ctx = new VariantContext(v);
        try {
            v.create(ctx);
            List<Object> inputs = new ArrayList<>();
            for (Input<?> i : ctx.inputs()) inputs.add(Main.inputJson(i));
            m.put("inputs", inputs);
            m.put("outputs", new ArrayList<>(ctx.outputNames()));
        } catch (Throwable t) {
            m.put("inputs", new ArrayList<>());
            m.put("outputs", new ArrayList<>());
            m.put("failure", String.valueOf(t));
        }
        return m;
    }

    static Map<String, Object> result(VariantCheck.Result r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.spec().id());
        m.put("passed", r.passed());
        m.put("status", r.status().name().toLowerCase(java.util.Locale.ROOT));
        m.put("failure", r.failure() == null ? null : String.valueOf(r.failure()));
        List<Object> findings = new ArrayList<>();
        for (Accessibility.Finding f : r.findings()) findings.add(Main.finding(f));
        m.put("findings", findings);
        m.put("comparison", r.comparison() == null ? null : r.comparison().summary());
        m.put("received", r.receivedPicture() == null ? null : r.receivedPicture().toString());
        m.put("approved", r.approvedPicture() == null ? null : r.approvedPicture().toString());
        m.put("diff", r.diffPicture() == null ? null : r.diffPicture().toString());
        m.put("approvedBy", r.approval() == null ? null : r.approval().by());
        return m;
    }

    /** A value as an input shows it as text: a colour's #RRGGBB, an enum's name. */
    static Object text(Object v) {
        if (v instanceof Color) {
            Color c = (Color) v;
            return String.format("#%02X%02X%02X", Math.round(c.getRed() * 255), Math.round(c.getGreen() * 255), Math.round(c.getBlue() * 255));
        }
        if (v instanceof Enum) return ((Enum<?>) v).name();
        return v;
    }
}
