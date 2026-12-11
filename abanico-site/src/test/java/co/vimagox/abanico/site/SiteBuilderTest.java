package co.vimagox.abanico.site;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SiteBuilderTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private Path write(Path p, String text) throws Exception {
        Files.createDirectories(p.getParent());
        Files.write(p, text.getBytes(StandardCharsets.UTF_8));
        return p;
    }

    private static String read(Path p) throws Exception {
        return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
    }

    @Test
    public void writesTheHomeTheDocsAndTheCatalog() throws Exception {
        Path root = tmp.getRoot().toPath(), site = root.resolve("site"), docs = root.resolve("docs"), brand = root.resolve("brand");
        Path catalog = root.resolve("catalog"), out = root.resolve("out");
        write(site.resolve("template.html"), "<title>{{title}}</title><link href=\"{{root}}assets/site.css\">{{docs-current}}|{{content}}");
        write(site.resolve("site.css"), "body {}");
        write(site.resolve("index.html"), "<a href=\"{{root}}docs/start.md\">Home</a>");
        write(site.resolve("docs.txt"), "# order\nStart\nstart.md\nMore\nnext.md\n");
        write(site.resolve("assets/fonts/x.woff2"), "font");
        write(brand.resolve("abanico-logo.svg"), "<svg/>");
        write(docs.resolve("start.md"), "# Start here\n\nThe first <words> & more.\n\n## Setup\n\nSee [next](next.md#a-part), [the code](../abanico-api/), "
                + "[the readme](../README.md), [the web](https://example.com) and ![a picture](shot.png).\n");
        write(docs.resolve("next.md"), "# Next\n\n## A part\n\n| a | b |\n|---|---|\n| 1 | 2 |\n");
        write(docs.resolve("shot.png"), "png");
        write(catalog.resolve("index.html"), "<head></head><div class=\"top\"><!-- abanico:home --></div>");
        write(catalog.resolve("pictures/a.png"), "png");

        new SiteBuilder(site, docs, brand, catalog, out).build();

        String home = read(out.resolve("index.html"));
        assertTrue(home, home.contains("href=\"assets/site.css\""));
        String start = read(out.resolve("docs/start.html"));
        assertTrue(start, start.contains("<title>Start here · Abanico</title>"));
        assertTrue("its root", start.contains("href=\"../assets/site.css\""));
        assertTrue("a doc's link goes to its page", start.contains("href=\"next.html#a-part\""));
        assertTrue("a folder of the repository's, on GitHub", start.contains("href=\"https://github.com/vimagox/abanico/tree/main/abanico-api\""));
        assertTrue("a file of the repository's, on GitHub", start.contains("href=\"https://github.com/vimagox/abanico/blob/main/README.md\""));
        assertTrue(start.contains("href=\"https://example.com\""));
        assertTrue(start.contains("src=\"shot.png\""));
        assertTrue("the navigation, with this page", start.contains("<a href=\"start.html\" aria-current=\"page\">Start here</a>"));
        assertTrue(start.contains("<p>More</p>"));
        assertTrue("on this page", start.contains("<a href=\"#setup\">Setup</a>"));
        assertTrue("next", start.contains("class=\"next\" href=\"next.html\""));
        assertFalse("no previous on the first", start.contains("class=\"prev\""));
        assertTrue(start.contains(" aria-current=\"page\"|"));
        assertTrue("tables", read(out.resolve("docs/next.html")).contains("<table>"));
        assertTrue(Files.exists(out.resolve("docs/shot.png")));
        assertTrue(Files.exists(out.resolve("docs/index.html")));
        assertTrue(Files.exists(out.resolve("assets/abanico-logo.svg")));
        assertTrue(Files.exists(out.resolve("assets/fonts/x.woff2")));

        String cat = read(out.resolve("catalog/index.html"));
        assertTrue(cat, cat.contains("<a class=\"home\" href=\"../\">← Abanico</a>"));
        assertTrue(cat.contains("../assets/favicon.svg"));
        assertTrue(Files.exists(out.resolve("catalog/pictures/a.png")));
    }

    @Test
    public void escapes() {
        assertTrue(SiteBuilder.h("<a & \"b\">").equals("&lt;a &amp; &quot;b&quot;&gt;"));
    }
}
