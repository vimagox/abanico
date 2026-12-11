package co.vimagox.abanico.cli;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import co.vimagox.abanico.Input;
import co.vimagox.abanico.VariantContext;
import co.vimagox.abanico.VariantSet;
import co.vimagox.abanico.VariantSpec;
import co.vimagox.abanico.check.Accessibility;
import co.vimagox.abanico.check.Approval;
import co.vimagox.abanico.check.Approvals;
import co.vimagox.abanico.check.FxStarter;
import co.vimagox.abanico.check.Picture;
import co.vimagox.abanico.check.VariantCheck;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.layout.StackPane;

import java.io.PrintStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Abanico from a command line, for people, scripts and agents: what the catalog has, a variant as a picture, the checks, approvals, and the
 * files of a new component or of one ready for its library. The catalog is every {@link VariantSet} on the classpath (and {@code --variants}).
 * Run {@code help} for the commands.
 */
public final class Main {
    static final String USAGE = String.join("\n",
            "abanico <command> [options]",
            "",
            "  list                          the components and their variants (--json for JSON)",
            "  manifest [--out file]         the catalog as JSON: components, variants, inputs, outputs, sources",
            "  render <variant id> --out f.png [--width 640] [--set Name=value]...",
            "                                a variant as a picture, with input values of your own",
            "  check [--only prefix]... [--except prefix]... [--json]",
            "                                every variant: builds, keeps the accessibility rules, is its approved picture",
            "  approve <variant id> [--by name]",
            "                                keeps a variant's received picture as approved (a person looked at it)",
            "  new <Section/Name> --package com.acme.name [--src dir] [--resources dir] [--test dir]",
            "                                the files of a new component: the component, its variants, a test",
            "  promote --package com.acme.name --to <library module> [--from <workbench module>] [--dry-run] [--force]",
            "                                moves a checked and approved component, and its tests, to its library",
            "  guide                         how to build a component with Abanico (for people and agents)",
            "",
            "Options of every command that reads the catalog:",
            "  --variants com.acme.AcmeVariants   a VariantSet to add (besides those registered)",
            "  --stylesheet /acme/acme.css        the components' style sheet (repeat for more)",
            "  --approved dir --received dir      the checks' folders (src/test/abanico, build/abanico)",
            "  --width 640                        the width variants are laid out and pictured at");

    private final PrintStream out;
    private final PrintStream err;

    Main(PrintStream out, PrintStream err) {
        this.out = out;
        this.err = err;
    }

    public static void main(String[] argv) {
        int code = new Main(System.out, System.err).run(argv);
        if (Platform.isFxApplicationThread()) return;
        try {
            Platform.exit();
        } catch (RuntimeException notStarted) {
            // JavaFX never started
        }
        System.exit(code);
    }

    /** Runs a command; returns the exit code: 0 done, 1 checks failed or a command could not do its work, 2 a mistake in the command line. */
    int run(String... argv) {
        Args args;
        try {
            args = new Args(argv);
            switch (args.command) {
                case "help":
                case "--help":
                    out.println(USAGE);
                    return 0;
                case "list":
                    return list(args);
                case "manifest":
                    return manifest(args);
                case "render":
                    return render(args);
                case "check":
                    return check(args);
                case "approve":
                    return approve(args);
                case "new":
                    return Scaffold.run(args, out);
                case "promote":
                    return new Promote(args, out, this).run();
                case "guide":
                    out.println(Guide.text());
                    return 0;
                default:
                    throw new Args.UsageException("No command " + args.command);
            }
        } catch (Args.UsageException e) {
            err.println(e.getMessage());
            err.println();
            err.println(USAGE);
            return 2;
        } catch (Exception e) {
            err.println("abanico: " + e);
            return 1;
        }
    }

    // ----- the catalog -----

    Catalog catalog(Args args) throws Exception {
        return FxStarter.call(() -> {
            Catalog c = Catalog.discover();
            for (String name : args.all("variants")) {
                c.add((VariantSet) Class.forName(name, true, Thread.currentThread().getContextClassLoader()).newInstance());
            }
            return c;
        }, 120);
    }

    VariantCheck.Options options(Args args) {
        List<String> sheets = new ArrayList<>();
        for (String s : args.all("stylesheet")) sheets.add(resolve(s));
        return new VariantCheck.Options().stylesheets(sheets).width(Double.parseDouble(args.get("width", "640"))).approvals(approvals(args));
    }

    static Approvals approvals(Args args) {
        return new Approvals(Paths.get(args.get("approved", "src/test/abanico")), Paths.get(args.get("received", "build/abanico")));
    }

    static String resolve(String sheet) {
        if (sheet.contains(":")) return sheet;
        String name = sheet.startsWith("/") ? sheet.substring(1) : sheet;
        URL url = Thread.currentThread().getContextClassLoader().getResource(name);
        if (url == null) {
            Path file = Paths.get(sheet);
            if (Files.exists(file)) return file.toUri().toString();
            throw new Args.UsageException("No style sheet " + sheet + " on the classpath or on disk");
        }
        return url.toExternalForm();
    }

    private static VariantSpec variant(Catalog c, String id) {
        VariantSpec v = c.findVariant(id);
        if (v == null) throw new Args.UsageException("No variant " + id + " (list shows the ids)");
        return v;
    }

    // ----- commands -----

    private int list(Args args) throws Exception {
        Catalog c = catalog(args);
        if (args.flag("json")) {
            List<Object> components = new ArrayList<>();
            for (ComponentSpec s : c.components()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", s.id());
                List<String> titles = new ArrayList<>();
                for (VariantSpec v : s.variants()) titles.add(v.title());
                m.put("variants", titles);
                components.add(m);
            }
            out.print(JsonOut.write(components));
            return 0;
        }
        for (ComponentSpec s : c.components()) {
            out.println(s.id());
            for (VariantSpec v : s.variants()) out.println("  " + v.id());
        }
        out.println(c.components().size() + " components, " + c.variantCount() + " variants");
        return 0;
    }

    private int manifest(Args args) throws Exception {
        Catalog c = catalog(args);
        Map<String, Object> manifest = FxStarter.call(() -> Manifest.of(c), 120);
        String json = JsonOut.write(manifest);
        String to = args.get("out", null);
        if (to == null) {
            out.print(json);
        } else {
            Path file = Paths.get(to);
            if (file.toAbsolutePath().getParent() != null) Files.createDirectories(file.toAbsolutePath().getParent());
            Files.write(file, json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            out.println("Wrote " + file.toAbsolutePath() + " (" + c.components().size() + " components, " + c.variantCount() + " variants)");
        }
        return 0;
    }

    private int render(Args args) throws Exception {
        String id = args.word(0, "a variant id");
        Path to = Paths.get(args.required("out"));
        Catalog c = catalog(args);
        VariantSpec v = variant(c, id);
        VariantCheck.Options o = options(args);
        Map<String, String> sets = args.sets();
        Picture p = FxStarter.call(() -> {
            VariantContext ctx = new VariantContext(v);
            ctx.preset(sets);
            Node node = v.create(ctx);
            for (String name : sets.keySet()) {
                if (ctx.input(name) == null) throw new Args.UsageException(id + " has no input " + name + " (manifest lists its inputs)");
            }
            StackPane root = VariantCheck.stage(node, stylesheets(args));
            new Scene(root, o.width(), 1);
            root.applyCss();
            root.resize(o.width(), Math.max(1, Math.ceil(root.prefHeight(o.width()))));
            root.layout();
            return Picture.of(root.snapshot(new SnapshotParameters(), null));
        }, 120);
        p.write(to);
        out.println("Wrote " + to.toAbsolutePath() + " (" + p.width() + "×" + p.height() + ")");
        return 0;
    }

    private List<String> stylesheets(Args args) {
        List<String> sheets = new ArrayList<>();
        for (String s : args.all("stylesheet")) sheets.add(resolve(s));
        return sheets;
    }

    /** Checks the variants whose ids start with one of [only] (all when empty). */
    List<VariantCheck.Result> checks(Args args, List<String> only) throws Exception {
        Catalog c = catalog(args);
        VariantCheck.Options o = options(args);
        List<VariantCheck.Result> results = new ArrayList<>();
        List<String> except = args.all("except");
        for (ComponentSpec s : c.components()) {
            for (VariantSpec v : s.variants()) {
                if (!wanted(v.id(), only, except)) continue;
                results.add(FxStarter.call(() -> VariantCheck.run(v, o), 120));
            }
        }
        return results;
    }

    private static boolean wanted(String id, List<String> only, List<String> except) {
        for (String p : except) if (id.startsWith(p)) return false;
        if (only.isEmpty()) return true;
        for (String p : only) if (id.startsWith(p)) return true;
        return false;
    }

    private int check(Args args) throws Exception {
        List<VariantCheck.Result> results = checks(args, args.all("only"));
        int failed = 0, waiting = 0;
        List<Object> json = new ArrayList<>();
        for (VariantCheck.Result r : results) {
            if (!r.passed()) failed++;
            if (r.status() == VariantCheck.Status.NEW) waiting++;
            if (args.flag("json")) {
                json.add(Manifest.result(r));
            } else if (!r.passed() || !r.findings().isEmpty() || r.status() == VariantCheck.Status.NEW) {
                out.println((r.passed() ? "  " : "✕ ") + r.report());
            }
        }
        if (args.flag("json")) {
            out.print(JsonOut.write(json));
        } else {
            out.println(results.size() + " variants checked: " + (results.size() - failed) + " passed, " + failed + " failed, " + waiting
                    + " pictures waiting for approval (" + Approvals.platform() + ")");
        }
        return failed == 0 ? 0 : 1;
    }

    private int approve(Args args) throws Exception {
        String id = args.word(0, "a variant id");
        Catalog c = catalog(args);
        VariantSpec v = variant(c, id);
        Approval a = approvals(args).approve(v, args.get("by", Approvals.approver()));
        out.println("Approved " + id + " as " + a.by() + " (" + a.platform() + ")");
        return 0;
    }

    static Map<String, Object> inputJson(Input<?> i) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", i.name());
        m.put("kind", i.kind().name().toLowerCase(java.util.Locale.ROOT));
        m.put("initial", i.kind() == Input.Kind.BOOLEAN || i.kind() == Input.Kind.INTEGER || i.kind() == Input.Kind.NUMBER ? i.initial()
                : i.initial() == null ? null : String.valueOf(Manifest.text(i.initial())));
        if (!i.options().isEmpty()) {
            List<String> options = new ArrayList<>();
            for (Object o : i.options()) options.add(o instanceof Enum ? ((Enum<?>) o).name() : String.valueOf(o));
            m.put("options", options);
        }
        if (i.bounded()) {
            m.put("min", i.min());
            m.put("max", i.max());
        }
        if (i.description() != null) m.put("description", i.description());
        return m;
    }

    static Map<String, Object> finding(Accessibility.Finding f) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("rule", f.rule());
        m.put("level", f.level().name().toLowerCase(java.util.Locale.ROOT));
        m.put("node", f.where());
        m.put("message", f.message());
        return m;
    }
}
