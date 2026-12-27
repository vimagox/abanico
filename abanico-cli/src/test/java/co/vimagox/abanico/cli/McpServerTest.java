package co.vimagox.abanico.cli;

import co.vimagox.abanico.check.Json;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class McpServerTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private String log = "";

    /** The server's answers to [messages], one a line, by id. */
    private List<Map<?, ?>> talk(Args options, String... messages) throws Exception {
        String in = String.join("\n", messages) + "\n";
        ByteArrayOutputStream out = new ByteArrayOutputStream(), err = new ByteArrayOutputStream();
        int code = new McpServer(new ByteArrayInputStream(in.getBytes(StandardCharsets.UTF_8)), new PrintStream(out, true, "UTF-8"),
                new PrintStream(err, true, "UTF-8"), options).serve();
        assertEquals(0, code);
        log = new String(err.toByteArray(), StandardCharsets.UTF_8);
        List<Map<?, ?>> replies = new ArrayList<>();
        for (String line : new String(out.toByteArray(), StandardCharsets.UTF_8).split("\n")) {
            if (line.isEmpty()) continue;
            assertFalse("one message a line", line.contains("\n"));
            replies.add((Map<?, ?>) Json.parse(line));
        }
        return replies;
    }

    private Args options(String... more) {
        List<String> a = new ArrayList<>();
        a.add("mcp");
        a.add("--variants");
        a.add(FixtureVariants.class.getName());
        a.add("--approved");
        a.add(tmp.getRoot() + "/approved");
        a.add("--received");
        a.add(tmp.getRoot() + "/received");
        for (String m : more) a.add(m);
        return new Args(a.toArray(new String[0]));
    }

    private static String call(int id, String tool, String arguments) {
        return "{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"method\":\"tools/call\",\"params\":{\"name\":\"" + tool + "\",\"arguments\":" + arguments + "}}";
    }

    private static Map<?, ?> result(Map<?, ?> reply) {
        return (Map<?, ?>) reply.get("result");
    }

    private static String text(Map<?, ?> reply) {
        StringBuilder b = new StringBuilder();
        for (Object c : (List<?>) result(reply).get("content")) {
            if ("text".equals(((Map<?, ?>) c).get("type"))) b.append(((Map<?, ?>) c).get("text"));
        }
        return b.toString();
    }

    private static long images(Map<?, ?> reply) {
        return ((List<?>) result(reply).get("content")).stream().filter(c -> "image".equals(((Map<?, ?>) c).get("type"))).count();
    }

    @Test
    public void initializes_listsTheTools_andAnswersWhatItDoesNotKnow() throws Exception {
        List<Map<?, ?>> r = talk(options(),
                "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2025-06-18\",\"capabilities\":{}}}",
                "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}",
                "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}",
                "{\"jsonrpc\":\"2.0\",\"id\":\"three\",\"method\":\"ping\"}",
                "{\"jsonrpc\":\"2.0\",\"id\":4,\"method\":\"resources/list\"}",
                "not json",
                "{\"jsonrpc\":\"2.0\",\"id\":5,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"1999-01-01\"}}");
        assertEquals("no answer to a notification", 6, r.size());
        assertEquals(1.0, r.get(0).get("id"));
        assertEquals("2025-06-18", result(r.get(0)).get("protocolVersion"));
        assertTrue(String.valueOf(result(r.get(0)).get("instructions")).contains("approved by a person"));

        List<String> names = new ArrayList<>();
        for (Object t : (List<?>) result(r.get(1)).get("tools")) names.add((String) ((Map<?, ?>) t).get("name"));
        assertTrue(names.toString(), names.contains("render_variant") && names.contains("check_variants") && names.contains("export_site"));
        assertFalse("a person approves", names.toString().contains("approve"));
        // acceptance only reads: no tool accepts a component
        assertTrue(names.toString(), names.contains("acceptance"));
        for (String n : names) assertFalse(n, n.startsWith("accept") && !n.equals("acceptance"));

        assertEquals("three", r.get(2).get("id"));
        assertEquals(-32601.0, ((Map<?, ?>) r.get(3).get("error")).get("code"));
        assertEquals(-32700.0, ((Map<?, ?>) r.get(4).get("error")).get("code"));
        assertEquals(McpServer.PROTOCOLS.get(0), result(r.get(5)).get("protocolVersion"));
    }

    @Test
    public void toolsRunTheCommands() throws Exception {
        List<Map<?, ?>> r = talk(options(),
                call(1, "render_variant", "{\"id\":\"Fixture/Field/Live\",\"inputs\":{\"Text\":\"Bye\",\"Width\":200,\"Disabled\":true},\"width\":300}"),
                call(2, "render_variant", "{\"id\":\"Fixture/Field/Live\",\"inputs\":{\"Nope\":\"x\"}}"),
                call(3, "manifest", "{\"only\":[\"Fixture/Field\"]}"),
                call(4, "check_variants", "{}"),
                call(5, "list_variants", "{\"only\":\"Fixture/Broken\"}"),
                call(6, "guide", "{}"),
                call(7, "render_variant", "{}"),
                call(8, "dance", "{}"));
        assertEquals(text(r.get(0)), false, result(r.get(0)).get("isError"));
        assertEquals(1, images(r.get(0)));
        assertTrue(text(r.get(0)), text(r.get(0)).contains("(300×"));

        assertEquals(true, result(r.get(1)).get("isError"));
        assertTrue(text(r.get(1)), text(r.get(1)).contains("has no input Nope"));

        assertTrue(text(r.get(2)), text(r.get(2)).contains("\"name\": \"Tone\"") && !text(r.get(2)).contains("Broken"));

        assertEquals("failures are the check's answer", false, result(r.get(3)).get("isError"));
        assertTrue(text(r.get(3)), text(r.get(3)).contains("\"id\": \"Fixture/Broken/Throws\""));

        assertTrue(text(r.get(4)), text(r.get(4)).contains("Fixture/Broken") && !text(r.get(4)).contains("Fixture/Field"));
        assertTrue(text(r.get(5)).contains("# Building a component with Abanico"));
        assertEquals(-32602.0, ((Map<?, ?>) r.get(6).get("error")).get("code"));
        assertEquals(-32602.0, ((Map<?, ?>) r.get(7).get("error")).get("code"));
    }

    @Test
    public void aChangedPictureComesWithWhatChanged() throws Exception {
        assertEquals(0, new Main(new PrintStream(new ByteArrayOutputStream()), System.err).run("check", "--variants", FixtureVariants.class.getName(),
                "--only", "Fixture/Field", "--approved", tmp.getRoot() + "/approved", "--received", tmp.getRoot() + "/received"));
        assertEquals(0, new Main(new PrintStream(new ByteArrayOutputStream()), System.err).run("approve", "Fixture/Field/Live", "--by", "Ada",
                "--variants", FixtureVariants.class.getName(), "--approved", tmp.getRoot() + "/approved", "--received", tmp.getRoot() + "/received"));
        // approved at 640, checked at 400: it changed
        List<Map<?, ?>> r = talk(options("--width", "400"), call(1, "check_variants", "{\"only\":[\"Fixture/Field\"]}"));
        assertTrue(text(r.get(0)), text(r.get(0)).contains("\"status\": \"changed\""));
        assertTrue(text(r.get(0)), text(r.get(0)).contains("what changed, in pink"));
        assertEquals(1, images(r.get(0)));
    }

    @Test
    public void theServersPicturesOff_reachesCheckVariants() throws Exception {
        List<Map<?, ?>> r = talk(options("--pictures", "false"), call(1, "check_variants", "{\"only\":[\"Fixture/Field\"]}"));
        assertTrue(text(r.get(0)), text(r.get(0)).contains("\"status\": \"not_taken\""));
        assertEquals(0, images(r.get(0)));
    }

    @Test
    public void aLibrarysServer_startsComponentsInTheLibrary() throws Exception {
        String missing = tmp.getRoot() + "/no-such-module";
        List<Map<?, ?>> r = talk(options("--library", missing),
                "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{}}", "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}",
                call(3, "new_component", "{\"component\":\"Status/Pill\",\"package\":\"com.acme.pill\"}"));
        assertTrue(String.valueOf(result(r.get(0)).get("instructions")).contains("Nothing is promoted here"));
        assertTrue(String.valueOf(result(r.get(1)).get("tools")).contains("test go in the library's module"));
        // the option reached the command, which found no module there and wrote nothing
        assertTrue(text(r.get(2)), text(r.get(2)).contains("No library module at"));
    }

    @Test
    public void readsTheProjectsClassesAgain_whenTheyChange() throws Exception {
        Path classes = tmp.newFolder("classes").toPath(), src = tmp.newFolder("src").toPath();
        Files.createDirectories(classes.resolve("META-INF/services"));
        Files.write(classes.resolve("META-INF/services/co.vimagox.abanico.VariantSet"), "reload.ReloadVariants\n".getBytes(StandardCharsets.UTF_8));
        compile(src, classes, "First");
        Args options = new Args("mcp", "--classpath", classes.toString(), "--approved", tmp.getRoot() + "/a", "--received", tmp.getRoot() + "/r");

        // one server, two calls, the class recompiled between them
        String in1 = call(1, "list_variants", "{\"only\":[\"Reload\"]}");
        McpServer server = new McpServer(new ByteArrayInputStream(new byte[0]), new PrintStream(new ByteArrayOutputStream()), System.err, options);
        String first = text((Map<?, ?>) server.handle(in1));
        assertTrue(first, first.contains("First"));
        compile(src, classes, "Second");
        String second = text((Map<?, ?>) server.handle(in1));
        assertTrue(second, second.contains("Second") && !second.contains("First"));
        assertNull("not on the server's own classpath", getClass().getClassLoader().getResource("reload/ReloadVariants.class"));
    }

    @Test
    public void readsAJarBuiltAgain_andWhatIsInIt() throws Exception {
        Path jar = tmp.getRoot().toPath().resolve("library.jar");
        jar(jar, "first");
        McpServer server = new McpServer(new ByteArrayInputStream(new byte[0]), new PrintStream(new ByteArrayOutputStream()), System.err,
                new Args("mcp", "--classpath", jar.toString()));
        java.net.URL sheet = new java.net.URL("jar:" + jar.toUri() + "!/acme.css");
        assertEquals("first", firstLine(sheet));
        jar(jar, "the second, longer");
        assertEquals("the second, longer", firstLine(sheet));
        assertNotNull(server);
    }

    private static void jar(Path jar, String css) throws Exception {
        try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(Files.newOutputStream(jar))) {
            zip.putNextEntry(new java.util.zip.ZipEntry("acme.css"));
            zip.write(css.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
    }

    private static String firstLine(java.net.URL url) throws Exception {
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(url.openStream(), StandardCharsets.UTF_8))) {
            return r.readLine();
        }
    }

    @Test
    public void aProjectThatDoesNotCompile_saysWhy() throws Exception {
        Assume.assumeFalse(System.getProperty("os.name").toLowerCase().contains("win"));
        List<Map<?, ?>> r = talk(options("--compile", "echo 'Badge.java:3: error: oops'; exit 3"), call(1, "list_variants", "{}"), call(2, "guide", "{}"));
        assertEquals(true, result(r.get(0)).get("isError"));
        assertTrue(text(r.get(0)), text(r.get(0)).contains("Badge.java:3: error: oops"));
        assertEquals("the guide needs no classes", false, result(r.get(1)).get("isError"));
    }

    private static void compile(Path src, Path classes, String title) throws Exception {
        Path file = src.resolve("reload/ReloadVariants.java");
        Files.createDirectories(file.getParent());
        Files.write(file, ("package reload;\n"
                + "public final class ReloadVariants implements co.vimagox.abanico.VariantSet {\n"
                + "    public void describe(co.vimagox.abanico.Catalog c) {\n"
                + "        c.component(\"Reload\", \"Box\").variant(\"" + title + "\", javafx.scene.layout.Pane::new);\n"
                + "    }\n"
                + "}\n").getBytes(StandardCharsets.UTF_8));
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        ByteArrayOutputStream errors = new ByteArrayOutputStream();
        int code = javac.run(null, null, errors, "-d", classes.toString(), "-cp", System.getProperty("java.class.path"), file.toString());
        assertEquals(new String(errors.toByteArray(), StandardCharsets.UTF_8), 0, code);
        // a time of its own, whatever the file system's resolution
        Path cls = classes.resolve("reload/ReloadVariants.class");
        Files.setLastModifiedTime(cls, FileTime.fromMillis(System.currentTimeMillis() + ("Second".equals(title) ? 10_000 : 0)));
        assertTrue(new File(cls.toString()).exists());
    }
}
