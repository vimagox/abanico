package co.vimagox.abanico.cli;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ExportTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void writesAPageWithEveryVariant() throws Exception {
        Path site = tmp.getRoot().toPath().resolve("site");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int code = new Main(new PrintStream(out, true), System.err).run("export", "--out", site.toString(), "--title", "Fixtures <&>", "--variants",
                FixtureVariants.class.getName(), "--only", "Fixture", "--approved", tmp.getRoot() + "/approved", "--received", tmp.getRoot() + "/received");
        assertEquals(new String(out.toByteArray(), StandardCharsets.UTF_8), 0, code);
        String page = new String(Files.readAllBytes(site.resolve("index.html")), StandardCharsets.UTF_8);
        assertTrue(page.contains("<title>Fixtures &lt;&amp;&gt;</title>"));
        assertFalse("every marker filled", page.contains("{{"));
        assertTrue(page.contains("id=\"fixture-field-live\""));
        assertTrue(page.contains("src=\"pictures/fixture/field/live.png\""));
        assertTrue(Files.exists(site.resolve("pictures/fixture/field/live.png")));
        assertTrue(page.contains("Waiting for approval"));
        assertTrue("its inputs", page.contains("<td>Tone</td><td>choice: CALM, LOUD</td>"));
        assertTrue("its outputs", page.contains("<code>action</code>"));
        assertTrue("a variant that throws", page.contains("Does not build: java.lang.IllegalStateException: on purpose"));
        assertTrue(page.contains("2 variants of 2 components · 0 approved · 1 failing"));
        assertTrue(Files.exists(site.resolve("manifest.json")));
    }

    @Test
    public void withPicturesOffShowsThePicturesButCountsNoApprovals() throws Exception {
        Path site = tmp.getRoot().toPath().resolve("site");
        int code = new Main(new PrintStream(new ByteArrayOutputStream(), true), System.err).run("export", "--out", site.toString(), "--variants",
                FixtureVariants.class.getName(), "--only", "Fixture", "--pictures", "false", "--approved", tmp.getRoot() + "/approved",
                "--received", tmp.getRoot() + "/received");
        assertEquals(0, code);
        String page = new String(Files.readAllBytes(site.resolve("index.html")), StandardCharsets.UTF_8);
        assertTrue("the picture, still", page.contains("src=\"pictures/fixture/field/live.png\""));
        assertTrue(page.contains("Passes its checks"));
        assertFalse(page.contains("Waiting for approval"));
        assertFalse(page.contains("approved"));
        assertTrue(page.contains("2 variants of 2 components · 1 failing"));
        assertFalse("nothing compared, so nothing received", Files.exists(tmp.getRoot().toPath().resolve("received")));
    }

    @Test
    public void withAcceptances_eachComponentSaysWhetherAPersonAcceptedIt() throws Exception {
        Path site = tmp.getRoot().toPath().resolve("site");
        Path accepted = tmp.getRoot().toPath().resolve("accepted.txt");
        Files.write(accepted, java.util.Arrays.asList("Fixture/Field = Ada, 2026-12-13T10:00:00Z"), StandardCharsets.UTF_8);
        String[] argv = {"export", "--out", site.toString(), "--variants", FixtureVariants.class.getName(), "--only", "Fixture", "--pictures",
                "false", "--accepted", accepted.toString()};
        assertEquals(0, new Main(new PrintStream(new ByteArrayOutputStream(), true), System.err).run(argv));
        String page = new String(Files.readAllBytes(site.resolve("index.html")), StandardCharsets.UTF_8);
        assertTrue(page, page.contains("<span class=\"chip good\" title=\"Accepted by Ada on 2026-12-13\">Accepted</span>"));
        assertTrue(page.contains("Not accepted yet"));
        assertTrue(page.contains("1 of 2 accepted"));

        // a look kept that is not the one now: changed since
        Files.write(accepted, java.util.Arrays.asList("Fixture/Field = Ada, 2026-12-13T10:00:00Z, "
                + co.vimagox.abanico.check.LookPrint.version() + ":0000000000000000"), StandardCharsets.UTF_8);
        assertEquals(0, new Main(new PrintStream(new ByteArrayOutputStream(), true), System.err).run(argv));
        page = new String(Files.readAllBytes(site.resolve("index.html")), StandardCharsets.UTF_8);
        assertTrue(page.contains("Changed since accepted"));
        assertTrue(page.contains("0 of 2 accepted"));

        // no file of acceptances: nothing is said of them
        Files.delete(accepted);
        assertEquals(0, new Main(new PrintStream(new ByteArrayOutputStream(), true), System.err).run(argv));
        page = new String(Files.readAllBytes(site.resolve("index.html")), StandardCharsets.UTF_8);
        assertFalse(page.contains("Not accepted yet"));
        assertFalse(page.contains("of 2 accepted"));
    }

    @Test
    public void escapes() {
        assertEquals("a &lt;b&gt; &amp; &quot;c&quot; &#39;d&#39; &#123;&#123;x}}", Export.h("a <b> & \"c\" 'd' {{x}}"));
        assertEquals("status-badge-a-long-label", Export.anchor("Status/Badge/A long label"));
    }
}
