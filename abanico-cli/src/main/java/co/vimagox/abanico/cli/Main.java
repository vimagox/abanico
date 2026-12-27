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
            "  list [--only prefix]... [--json]",
            "                                the components and their variants",
            "  manifest [--only prefix]... [--out file]",
            "                                the catalog as JSON: components, variants, inputs, outputs, sources",
            "  render <variant id> --out f.png [--width 640] [--set Name=value]...",
            "                                a variant as a picture, with input values of your own",
            "  check [--only prefix]... [--except prefix]... [--pictures false] [--json]",
            "                                every variant: builds, keeps the accessibility rules, is its approved picture",
            "                                (with --pictures false, no picture is taken or compared)",
            "  approve <variant id> [--by name]",
            "                                keeps a variant's received picture as approved (a person looked at it)",
            "  accepted [--accepted abanico/accepted.txt] [--list name=file]... [--require all|name,...] [--json]",
            "                                which components a person accepted, which changed since, which are not yet; with",
            "                                --require, fails unless all of them (or a list's) are accepted and unchanged",
            "  new <Section/Name> --package com.acme.name [--library module] [--src dir] [--resources dir]",
            "      [--test dir]              the files of a new component: the component, its variants, a test. With --library, the",
            "                                component, its style sheet and its test go in that module; its variants and a look test here",
            "  promote --package com.acme.name --to <library module> [--from <workbench module>] [--dry-run] [--force]",
            "                                moves a checked and approved component, and its tests, to its library",
            "  export [--out build/abanico/site] [--title name] [--home url --home-label text]",
            "                                the catalog as a static web site: every variant's picture, checks, inputs and outputs",
            "  mcp [--classpath dirs] [--compile command]",
            "                                an MCP server on stdin and stdout: these commands as tools, for AI agents (not approve;",
            "                                accepted only reads).",
            "                                Reads the classes of --classpath again when they change; runs --compile first.",
            "  guide                         how to build a component with Abanico (for people and agents)",
            "",
            "Options of every command that reads the catalog:",
            "  --variants com.acme.AcmeVariants   a VariantSet to add (besides those registered)",
            "  --stylesheet /acme/acme.css        the components' style sheet (repeat for more)",
            "  --approved dir --received dir      the checks' folders (src/test/abanico, build/abanico)",
            "  --width 640                        the width variants are laid out and pictured at",
            "  --theme Dark=/acme/dark.css        check also checks the accessibility rules in this theme (repeat for more)",
            "  --text-scale 2                     and at this text size, a scale of the system's; a text cut short there warns",
            "  --accepted file --list name=file   where acceptances are kept, and a list to accept (accepted reads them)",
            "  --pictures false                   check takes no pictures (only builds and accessibility); export shows them,\n"
            + "                                     never compared or approved; others ignore it");

    final PrintStream out;
    final PrintStream err;
    private final ClassLoader loader;

    Main(PrintStream out, PrintStream err) {
        this(out, err, null);
    }

    /** With the project's classes (its variants, components and style sheets) read from [loader]; the thread's when null. */
    Main(PrintStream out, PrintStream err, ClassLoader loader) {
        this.out = out;
        this.err = err;
        this.loader = loader;
    }

    ClassLoader loader() {
        return loader != null ? loader : Thread.currentThread().getContextClassLoader();
    }

    public static void main(String[] argv) {
        if (argv.length > 0 && "mcp".equals(argv[0])) {
            // stdout carries the protocol only: whatever else prints goes to stderr
            PrintStream protocol = System.out;
            System.setOut(System.err);
            int code = new McpServer(System.in, protocol, System.err, new Args(argv)).serve();
            exit(code);
            return;
        }
        exit(new Main(System.out, System.err).run(argv));
    }

    private static void exit(int code) {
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
                case "accepted":
                    return new Accepted(args, this).run();
                case "new":
                    return Scaffold.run(args, out);
                case "promote":
                    return new Promote(args, out, this).run();
                case "export":
                    return new Export(args, this).run();
                case "mcp":
                    throw new Args.UsageException("mcp is a server: run it on its own, as abanico mcp");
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
        ClassLoader l = loader();
        return FxStarter.call(() -> {
            // components that read resources through the thread's loader find the project's
            Thread.currentThread().setContextClassLoader(l);
            Catalog c = Catalog.discover(l);
            for (String name : args.all("variants")) c.add((VariantSet) Class.forName(name, true, l).newInstance());
            return c;
        }, 120);
    }

    VariantCheck.Options options(Args args) {
        List<String> sheets = new ArrayList<>();
        for (String s : args.all("stylesheet")) sheets.add(resolve(s));
        Map<String, List<String>> themes = new LinkedHashMap<>();
        for (String t : args.all("theme")) {
            int eq = t.indexOf('=');
            if (eq <= 0) throw new Args.UsageException("--theme takes Name=/sheet.css[,/more.css], not " + t);
            List<String> urls = new ArrayList<>();
            for (String s : t.substring(eq + 1).split(",")) if (!s.trim().isEmpty()) urls.add(resolve(s.trim()));
            themes.put(t.substring(0, eq).trim(), urls);
        }
        List<Double> scales = new ArrayList<>();
        for (String s : args.all("text-scale")) {
            try {
                scales.add(Double.parseDouble(s));
            } catch (NumberFormatException e) {
                throw new Args.UsageException("--text-scale takes a number, such as 2, not " + s);
            }
        }
        return new VariantCheck.Options().stylesheets(sheets).width(Double.parseDouble(args.get("width", "640"))).approvals(approvals(args))
                .themes(themes).textScales(scales);
    }

    static Approvals approvals(Args args) {
        return new Approvals(Paths.get(args.get("approved", "src/test/abanico")), Paths.get(args.get("received", "build/abanico")));
    }

    String resolve(String sheet) {
        if (sheet.contains(":")) return sheet;
        String name = sheet.startsWith("/") ? sheet.substring(1) : sheet;
        URL url = loader().getResource(name);
        if (url == null) {
            Path file = Paths.get(sheet);
            if (Files.exists(file)) return file.toUri().toString();
            throw new Args.UsageException("No style sheet " + sheet + " on the classpath or on disk");
        }
        return url.toExternalForm();
    }

    static VariantSpec variant(Catalog c, String id) {
        VariantSpec v = c.findVariant(id);
        if (v == null) throw new Args.UsageException("No variant " + id + " (list shows the ids)");
        return v;
    }

    // ----- commands -----

    private int list(Args args) throws Exception {
        Catalog c = catalog(args);
        List<String> only = args.all("only");
        List<Object> components = new ArrayList<>();
        int variants = 0;
        for (ComponentSpec s : c.components()) {
            List<String> titles = new ArrayList<>();
            for (VariantSpec v : s.variants()) {
                if (!wanted(v.id(), only, java.util.Collections.<String>emptyList())) continue;
                titles.add(v.title());
            }
            if (titles.isEmpty()) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.id());
            m.put("variants", titles);
            if (s.library() != null) m.put("library", s.library());
            components.add(m);
            variants += titles.size();
        }
        if (args.flag("json")) {
            out.print(JsonOut.write(components));
            return 0;
        }
        for (ComponentSpec s : c.components()) {
            boolean shown = false;
            for (VariantSpec v : s.variants()) {
                if (!wanted(v.id(), only, java.util.Collections.<String>emptyList())) continue;
                if (!shown) out.println(s.id() + (s.library() == null ? "" : "   (from the library " + s.library() + ": shown, not checked here)"));
                shown = true;
                out.println("  " + v.id());
            }
        }
        out.println(components.size() + " components, " + variants + " variants");
        return 0;
    }

    private int manifest(Args args) throws Exception {
        Catalog c = catalog(args);
        List<String> only = args.all("only");
        Map<String, Object> manifest = FxStarter.call(() -> Manifest.of(c, id -> wanted(id, only, java.util.Collections.<String>emptyList())), 120);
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
        Picture p = picture(v, args.sets(), args);
        if (to.toAbsolutePath().getParent() != null) Files.createDirectories(to.toAbsolutePath().getParent());
        p.write(to);
        out.println("Wrote " + to.toAbsolutePath() + " (" + p.width() + "×" + p.height() + ")");
        return 0;
    }

    /** [v] as a picture, made with the input values [sets] (by input name), laid out at --width with the --stylesheets. */
    Picture picture(VariantSpec v, Map<String, String> sets, Args args) throws Exception {
        VariantCheck.Options o = options(args);
        List<String> sheets = stylesheets(args);
        ClassLoader l = loader();
        return FxStarter.call(() -> {
            Thread.currentThread().setContextClassLoader(l);
            VariantContext ctx = new VariantContext(v);
            ctx.preset(sets);
            Node node = v.create(ctx);
            for (String name : sets.keySet()) {
                if (ctx.input(name) == null) throw new Args.UsageException(v.id() + " has no input " + name + " (manifest lists its inputs)");
            }
            StackPane root = VariantCheck.stage(node, sheets);
            new Scene(root, o.width(), 1);
            root.applyCss();
            root.resize(o.width(), Math.max(1, Math.ceil(root.prefHeight(o.width()))));
            root.layout();
            return Picture.of(root.snapshot(new SnapshotParameters(), null));
        }, 120);
    }

    private List<String> stylesheets(Args args) {
        List<String> sheets = new ArrayList<>();
        for (String s : args.all("stylesheet")) sheets.add(resolve(s));
        return sheets;
    }

    /** Whether check takes and compares pictures: {@code --pictures true|false} (on by default). */
    static boolean pictures(Args args) {
        String v = args.get("pictures", "true").trim().toLowerCase(java.util.Locale.ROOT);
        if (v.equals("true") || v.equals("on")) return true;
        if (v.equals("false") || v.equals("off")) return false;
        throw new Args.UsageException("--pictures takes true or false, not " + v);
    }

    /** Checks the variants whose ids start with one of [only] (all when empty), with their pictures. */
    List<VariantCheck.Result> checks(Args args, List<String> only) throws Exception {
        return checks(args, only, true);
    }

    /** Checks the variants whose ids start with one of [only] (all when empty); [pictures] false: none is taken or compared. */
    List<VariantCheck.Result> checks(Args args, List<String> only, boolean pictures) throws Exception {
        Catalog c = catalog(args);
        VariantCheck.Options o = options(args).pictures(pictures);
        List<VariantCheck.Result> results = new ArrayList<>();
        List<String> except = args.all("except");
        // the workbench's own: another library's variants are that library's to check
        for (ComponentSpec s : c.ownComponents()) {
            for (VariantSpec v : s.variants()) {
                if (!wanted(v.id(), only, except)) continue;
                ClassLoader l = loader();
                results.add(FxStarter.call(() -> {
                    Thread.currentThread().setContextClassLoader(l);
                    return VariantCheck.run(v, o);
                }, 120));
            }
        }
        return results;
    }

    static boolean wanted(String id, List<String> only, List<String> except) {
        for (String p : except) if (id.startsWith(p)) return false;
        if (only.isEmpty()) return true;
        for (String p : only) if (id.startsWith(p)) return true;
        return false;
    }

    private int check(Args args) throws Exception {
        boolean pictures = pictures(args);
        List<VariantCheck.Result> results = checks(args, args.all("only"), pictures);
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
            out.println(results.size() + " variants checked: " + (results.size() - failed) + " passed, " + failed + " failed, "
                    + (pictures ? waiting + " pictures waiting for approval (" + Approvals.platform() + ")" : "pictures: off"));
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
        if (f.condition() != null) m.put("condition", f.condition());
        return m;
    }
}
