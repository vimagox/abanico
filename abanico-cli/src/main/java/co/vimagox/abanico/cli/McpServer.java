package co.vimagox.abanico.cli;

import co.vimagox.abanico.check.Json;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * {@code abanico mcp}: Abanico's commands as the tools of a Model Context Protocol server, on stdin and stdout (a JSON-RPC message a line),
 * for AI agents. Each tool runs the command of the same name, with the server's own options (--variants, --stylesheet, --approved,
 * --received, --width, --pictures) added, so the agent sees what a person running it sees.
 *
 * <p>There is no tool to approve a picture: a person approves, in Abanico's Checks tab or with {@code abanico approve}. Nor can promote be
 * forced from here, nor a component accepted: {@code acceptance} only reads.
 *
 * <p>With {@code --classpath}, the project's classes are read again when they change; with {@code --compile "./gradlew -q classes"},
 * that command runs before each tool that reads them, and its output is the tool's error when it fails.
 */
final class McpServer {
    static final String NAME = "abanico";
    static final List<String> PROTOCOLS = Arrays.asList("2025-11-25", "2025-06-18", "2025-03-26", "2024-11-05");
    static final String INSTRUCTIONS = String.join("\n",
            "Abanico shows a JavaFX component library's components, each in its variants (a state or intent, with inputs and outputs),",
            "and checks every variant: it builds, keeps the accessibility rules, and looks like its approved picture.",
            "Start with the guide tool. Read the catalog with manifest, look at a variant with render_variant (with input values of",
            "your own), and run check_variants after each change. Pictures are approved by a person, not by you: say which ones wait",
            "and why they look right. A component moves to its library with promote_component once every variant passes and is approved.",
            "A person accepts a whole component in the workbench; acceptance says which are accepted, changed since, or not yet. You never",
            "accept one: say which are left, and make them ready for a person to try.");
    /** Added when the server is told the library's module: what the rest says about promoting is not for this project. */
    static final String IN_A_LIBRARY = String.join("\n",
            "This project is a library's own repository: components are written in the library's module from the start (new_component does),",
            "and only their variants and look tests are in the workbench. Nothing is promoted here: do not use promote_component.");
    /** Server options passed on to every command. */
    static final List<String> SHARED = Arrays.asList("variants", "stylesheet", "approved", "received", "width", "pictures", "accepted", "list",
            "theme", "text-scale", "library");
    static final int PICTURES = 4;

    private final BufferedReader in;
    private final PrintStream out;
    private final PrintStream log;
    private final Args options;
    private final ProjectLoader project;
    private int renders;

    McpServer(InputStream in, PrintStream out, PrintStream log, Args options) {
        this.in = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        this.out = out;
        this.log = log;
        this.options = options;
        String cp = options.get("classpath", null);
        this.project = cp == null ? null : new ProjectLoader(cp, McpServer.class.getClassLoader());
        if (project != null) readJarsAfresh();
    }

    /** A style sheet in a jar is read through a cache of open jars, which would go on giving the old one once the jar is built again. */
    private void readJarsAfresh() {
        try {
            // sets it for every connection, though it is asked of one
            new java.net.URL("jar:file:none.jar!/").openConnection().setDefaultUseCaches(false);
        } catch (IOException e) {
            log.println("abanico mcp: a jar built again may be read as it was (" + e + ")");
        }
    }

    /** Answers messages until stdin ends; returns the exit code. */
    int serve() {
        log.println("Abanico's MCP server is reading stdin" + (project == null ? "" : ", with the project's classes from --classpath"));
        try {
            for (String line; (line = in.readLine()) != null; ) {
                if (line.trim().isEmpty()) continue;
                Object reply = handle(line);
                if (reply != null) {
                    synchronized (out) {
                        out.print(JsonOut.compact(reply));
                        out.print('\n');
                        out.flush();
                    }
                }
            }
            return 0;
        } catch (IOException e) {
            log.println("abanico mcp: " + e);
            return 1;
        }
    }

    // ----- JSON-RPC -----

    /** The answer to one message, or null for a notification. */
    Object handle(String line) {
        Object message;
        try {
            message = Json.parse(line);
        } catch (RuntimeException e) {
            return error(null, -32700, "Not JSON: " + e.getMessage());
        }
        if (!(message instanceof Map)) return error(null, -32600, "A message is a JSON object");
        Map<?, ?> m = (Map<?, ?>) message;
        Object id = m.get("id");
        boolean notification = !m.containsKey("id");
        Object method = m.get("method");
        if (!(method instanceof String)) return notification ? null : error(id, -32600, "No method");
        Map<?, ?> params = m.get("params") instanceof Map ? (Map<?, ?>) m.get("params") : Collections.emptyMap();
        try {
            Object result;
            switch ((String) method) {
                case "initialize":
                    result = initialize(params);
                    break;
                case "ping":
                    result = new LinkedHashMap<String, Object>();
                    break;
                case "tools/list":
                    result = Collections.singletonMap("tools", tools());
                    break;
                case "tools/call":
                    result = call(params);
                    break;
                default:
                    if (notification) return null; // notifications/initialized, notifications/cancelled...
                    return error(id, -32601, "No method " + method);
            }
            return notification ? null : ok(id, result);
        } catch (Args.UsageException e) {
            return error(id, -32602, e.getMessage());
        } catch (Exception | Error e) {
            log.println("abanico mcp: " + method + ": " + e);
            return error(id, -32603, String.valueOf(e));
        }
    }

    private static Map<String, Object> ok(Object id, Object result) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("jsonrpc", "2.0");
        m.put("id", id);
        m.put("result", result);
        return m;
    }

    private static Map<String, Object> error(Object id, int code, String message) {
        Map<String, Object> e = new LinkedHashMap<>();
        e.put("code", code);
        e.put("message", message);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("jsonrpc", "2.0");
        m.put("id", id);
        m.put("error", e);
        return m;
    }

    private Map<String, Object> initialize(Map<?, ?> params) {
        Object asked = params.get("protocolVersion");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("protocolVersion", PROTOCOLS.contains(asked) ? asked : PROTOCOLS.get(0));
        m.put("capabilities", Collections.singletonMap("tools", Collections.singletonMap("listChanged", false)));
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("name", NAME);
        info.put("title", "Abanico");
        info.put("version", version());
        m.put("serverInfo", info);
        m.put("instructions", options.get("library", null) == null ? INSTRUCTIONS : INSTRUCTIONS + "\n" + IN_A_LIBRARY);
        return m;
    }

    static String version() {
        String v = McpServer.class.getPackage() == null ? null : McpServer.class.getPackage().getImplementationVersion();
        return v == null ? "dev" : v;
    }

    // ----- tools -----

    private static Map<String, Object> tool(String name, String title, String description, boolean readOnly, Map<String, Object> properties,
            String... required) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        if (required.length > 0) schema.put("required", Arrays.asList(required));
        Map<String, Object> hints = new LinkedHashMap<>();
        hints.put("readOnlyHint", readOnly);
        hints.put("destructiveHint", false);
        hints.put("openWorldHint", false);
        Map<String, Object> t = new LinkedHashMap<>();
        t.put("name", name);
        t.put("title", title);
        t.put("description", description);
        t.put("inputSchema", schema);
        t.put("annotations", hints);
        return t;
    }

    private static Map<String, Object> props(Object... nameTypeDescription) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < nameTypeDescription.length; i += 3) {
            Map<String, Object> p = new LinkedHashMap<>();
            Object type = nameTypeDescription[i + 1];
            if ("strings".equals(type)) {
                p.put("type", "array");
                p.put("items", Collections.singletonMap("type", "string"));
            } else if ("inputs".equals(type)) {
                p.put("type", "object");
                p.put("additionalProperties", Collections.singletonMap("type", "string"));
            } else {
                p.put("type", type);
            }
            p.put("description", nameTypeDescription[i + 2]);
            m.put((String) nameTypeDescription[i], p);
        }
        return m;
    }

    private List<Object> tools() {
        boolean library = options.get("library", null) != null;
        List<Object> t = new ArrayList<>();
        t.add(tool("guide", "How to build a component", "How to build a component with Abanico, step by step: read it first.", true, props()));
        t.add(tool("list_variants", "List variants", "The components and their variants' ids.", true,
                props("only", "strings", "Only variants whose ids start with one of these, such as Status/Badge.")));
        t.add(tool("manifest", "Read the catalog",
                "The catalog as JSON: components and their variants, each with its description, source class, inputs (name, kind, starting value, "
                        + "choices, range) and outputs. Read it before rendering a variant with values of your own.", true,
                props("only", "strings", "Only variants whose ids start with one of these.")));
        t.add(tool("render_variant", "Look at a variant",
                "A variant as a picture (PNG), made with input values of your own (by input name, as text: true, 12, 0.5, an enum's name, "
                        + "#RRGGBB). Reads the project's classes as they were last compiled.", true,
                props("id", "string", "The variant's id, such as Status/Badge/Tones.", "inputs", "inputs", "Input values, by name.", "width",
                        "number", "The width to lay it out at; the server's --width by default."), "id"));
        t.add(tool("check_variants", "Check variants",
                "Checks variants: each builds and lays out, keeps the accessibility rules (names, labels, contrast, target size), and is its "
                        + "approved picture. Returns each result as JSON, with the pictures of up to " + PICTURES + " that changed or failed. "
                        + "A NEW picture waits for a person's approval; it is not a failure.", true,
                props("only", "strings", "Only variants whose ids start with one of these.", "except", "strings",
                        "Leave out variants whose ids start with one of these.")));
        t.add(tool("new_component", "Start a component",
                "Writes a new component's first files in the project: the component, its variants (registered in META-INF/services) and a "
                        + "test. " + (library ? "In this project, the component, its style sheet and its test go in the library's module, and its "
                        + "variants and a look test in the workbench. " : "") + "Never overwrites a file.", false,
                props("component", "string", "Where it shows in the catalog, Section/Name, such as Status/Badge.", "package", "string",
                        "Its package, one per component, such as com.acme.badge."), "component", "package"));
        Map<String, Object> promote = tool("promote_component", "Move a done component to its library",
                "Moves a component's sources, resources and tests from this workbench to its library module, once every variant of it passes "
                        + "and its pictures are approved by a person; its variants stay here. Refuses, and says why, before then. dry_run says "
                        + "what would move.", false,
                props("package", "string", "The component's package.", "to", "string", "The library module's folder.", "dry_run", "boolean",
                        "Only say what would move."), "package", "to");
        @SuppressWarnings("unchecked")
        Map<String, Object> hints = (Map<String, Object>) promote.get("annotations");
        hints.put("destructiveHint", true);
        t.add(promote);
        t.add(tool("acceptance", "Which components are accepted",
                "Which of the workbench's own components a person accepted, which changed since (their look is not the one accepted) and "
                        + "which are not yet, and how far each list to accept is. Only reads: a person accepts, in the workbench.", true,
                props()));
        t.add(tool("export_site", "Export the catalog as a web site",
                "Writes the catalog as a static web site: every variant's picture, check status, inputs and outputs.", false,
                props("out", "string", "The site's folder; build/abanico/site by default.", "title", "string", "The site's title.")));
        return t;
    }

    private Map<String, Object> call(Map<?, ?> params) throws Exception {
        Object name = params.get("name");
        Map<?, ?> a = params.get("arguments") instanceof Map ? (Map<?, ?>) params.get("arguments") : Collections.emptyMap();
        List<String> argv = new ArrayList<>();
        List<Object> pictures = new ArrayList<>();
        Path picture = null;
        boolean readsClasses = true;
        if ("guide".equals(name)) {
            argv.add("guide");
            readsClasses = false;
        } else if ("list_variants".equals(name)) {
            argv.addAll(Arrays.asList("list", "--json"));
            repeat(argv, "only", a.get("only"));
        } else if ("manifest".equals(name)) {
            argv.add("manifest");
            repeat(argv, "only", a.get("only"));
        } else if ("render_variant".equals(name)) {
            picture = Paths.get(options.get("received", "build/abanico"), "mcp", "render-" + (++renders % 20) + ".png");
            argv.addAll(Arrays.asList("render", text(a, "id", true), "--out", picture.toString()));
            if (a.get("inputs") instanceof Map) {
                for (Map.Entry<?, ?> e : ((Map<?, ?>) a.get("inputs")).entrySet()) {
                    argv.addAll(Arrays.asList("--set", e.getKey() + "=" + value(e.getValue())));
                }
            }
            if (a.get("width") != null) argv.addAll(Arrays.asList("--width", value(a.get("width"))));
        } else if ("check_variants".equals(name)) {
            argv.addAll(Arrays.asList("check", "--json"));
            repeat(argv, "only", a.get("only"));
            repeat(argv, "except", a.get("except"));
        } else if ("new_component".equals(name)) {
            argv.addAll(Arrays.asList("new", text(a, "component", true), "--package", text(a, "package", true)));
            readsClasses = false;
        } else if ("promote_component".equals(name)) {
            argv.addAll(Arrays.asList("promote", "--package", text(a, "package", true), "--to", text(a, "to", true)));
            if (Boolean.TRUE.equals(a.get("dry_run"))) argv.add("--dry-run");
        } else if ("acceptance".equals(name)) {
            argv.addAll(Arrays.asList("accepted", "--json"));
        } else if ("export_site".equals(name)) {
            argv.add("export");
            String outDir = text(a, "out", false), title = text(a, "title", false);
            if (outDir != null) argv.addAll(Arrays.asList("--out", outDir));
            if (title != null) argv.addAll(Arrays.asList("--title", title));
        } else {
            throw new Args.UsageException("No tool " + name);
        }
        // the server's own options, but a width of the call's own
        for (String o : SHARED) {
            if (o.equals("width") && argv.contains("--width")) continue;
            for (String v : options.all(o)) argv.addAll(Arrays.asList("--" + o, v));
        }

        if (readsClasses) {
            String failed = compile();
            if (failed != null) return result(Collections.<Object>singletonList(textContent(failed)), true);
        }
        ByteArrayOutputStream o = new ByteArrayOutputStream(), e = new ByteArrayOutputStream();
        Main main = new Main(new PrintStream(o, true, "UTF-8"), new PrintStream(e, true, "UTF-8"), project == null ? null : project.get());
        int code = main.run(argv.toArray(new String[0]));
        String said = new String(o.toByteArray(), StandardCharsets.UTF_8), complaint = new String(e.toByteArray(), StandardCharsets.UTF_8);

        List<Object> content = new ArrayList<>();
        content.add(textContent(said.isEmpty() ? complaint : complaint.isEmpty() ? said : said + "\n" + complaint));
        if (picture != null && code == 0) content.add(image(picture));
        if ("check_variants".equals(name) && !said.trim().isEmpty() && code != 2) pictures(said, pictures);
        content.addAll(pictures);
        // a check that finds failures has done its work: the failures are its answer, not an error of the tool's
        boolean error = "check_variants".equals(name) ? code == 2 || said.trim().isEmpty() : code != 0;
        return result(content, error);
    }

    /** The pictures of the variants that changed or failed: the diff (or what was received), the first [PICTURES]. */
    private void pictures(String json, List<Object> into) {
        Object parsed;
        try {
            parsed = Json.parse(json);
        } catch (RuntimeException notJson) {
            return;
        }
        if (!(parsed instanceof List)) return;
        for (Object r : (List<?>) parsed) {
            if (into.size() >= PICTURES * 2 || !(r instanceof Map)) break;
            Map<?, ?> m = (Map<?, ?>) r;
            if (Boolean.TRUE.equals(m.get("passed")) && !"changed".equals(m.get("status"))) continue;
            Object file = m.get("diff") != null ? m.get("diff") : m.get("received");
            if (file == null || !Files.exists(Paths.get(file.toString()))) continue;
            into.add(textContent(m.get("id") + (m.get("diff") != null ? ": what changed, in pink" : ": as it is now")));
            into.add(image(Paths.get(file.toString())));
        }
    }

    /** Runs --compile; returns what it said when it failed, else null. */
    private String compile() throws IOException, InterruptedException {
        String command = options.get("compile", null);
        if (command == null || command.trim().isEmpty()) return null;
        boolean windows = System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT).contains("win");
        ProcessBuilder pb = new ProcessBuilder(windows ? Arrays.asList("cmd", "/c", command) : Arrays.asList("sh", "-c", command));
        pb.redirectErrorStream(true);
        pb.redirectInput(ProcessBuilder.Redirect.from(new java.io.File(windows ? "NUL" : "/dev/null")));
        Process p = pb.start();
        ByteArrayOutputStream said = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        try (InputStream s = p.getInputStream()) {
            for (int n; (n = s.read(buf)) > 0; ) said.write(buf, 0, n);
        }
        if (!p.waitFor(10, TimeUnit.MINUTES)) {
            p.destroyForcibly();
            return "The compile command (" + command + ") did not finish in 10 minutes";
        }
        if (p.exitValue() == 0) return null;
        return "The project does not compile (" + command + ", exit " + p.exitValue() + "):\n" + new String(said.toByteArray(), StandardCharsets.UTF_8);
    }

    private static Map<String, Object> result(List<Object> content, boolean error) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("content", content);
        m.put("isError", error);
        return m;
    }

    private static Map<String, Object> textContent(String text) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", "text");
        m.put("text", text);
        return m;
    }

    private static Map<String, Object> image(Path png) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", "image");
        try {
            m.put("data", Base64.getEncoder().encodeToString(Files.readAllBytes(png)));
        } catch (IOException e) {
            return textContent("Could not read " + png + ": " + e);
        }
        m.put("mimeType", "image/png");
        return m;
    }

    private static void repeat(List<String> argv, String option, Object values) {
        if (values instanceof List) {
            for (Object v : (List<?>) values) argv.addAll(Arrays.asList("--" + option, value(v)));
        } else if (values != null) {
            argv.addAll(Arrays.asList("--" + option, value(values)));
        }
    }

    private static String text(Map<?, ?> a, String name, boolean required) {
        Object v = a.get(name);
        if (v == null || value(v).trim().isEmpty()) {
            if (required) throw new Args.UsageException("The tool needs " + name);
            return null;
        }
        return value(v);
    }

    /** A JSON value as a command line takes it: 12 not 12.0. */
    static String value(Object v) {
        if (v instanceof Double && (Double) v == Math.rint((Double) v) && Math.abs((Double) v) < 1e15) return String.valueOf(((Double) v).longValue());
        return String.valueOf(v);
    }
}
