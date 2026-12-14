package co.vimagox.abanico.cli;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import co.vimagox.abanico.VariantSpec;
import co.vimagox.abanico.check.Accessibility;
import co.vimagox.abanico.check.Approvals;
import co.vimagox.abanico.check.FxStarter;
import co.vimagox.abanico.check.Picture;
import co.vimagox.abanico.check.VariantCheck;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * {@code export --out build/abanico/site}: the catalog as a static web site, one page that needs no server and no script (a little, to
 * filter): every component with its description, and every variant with its picture, what the checks say of it, its inputs and outputs and
 * where it is described. Also the manifest, as manifest.json. Each variant is checked, so its received picture is updated, as by check.
 */
final class Export {
    /** Where the link home goes when --home is not given: a site that puts the catalog in its pages writes its own link there. */
    static final String HOME = "<!-- abanico:home -->";

    private final Args args;
    private final Main main;

    Export(Args args, Main main) {
        this.args = args;
        this.main = main;
    }

    int run() throws Exception {
        Path site = Paths.get(args.get("out", "build/abanico/site")).toAbsolutePath().normalize();
        String title = args.get("title", "Components");
        String home = args.get("home", null);
        Catalog catalog = main.catalog(args);
        // the workbench's own: another library's variants are that library's to check and to publish
        catalog.removeLibraries();
        // --pictures false: a library that checks its looks otherwise; its pictures are shown, never compared or counted as approved
        boolean pictures = Main.pictures(args);
        VariantCheck.Options options = main.options(args).pictures(pictures);
        List<String> only = args.all("only"), except = args.all("except");

        Files.createDirectories(site);
        clean(site.resolve("pictures"));
        Map<String, Object> manifest = FxStarter.call(() -> Manifest.of(catalog, id -> Main.wanted(id, only, except)), 120);
        Files.write(site.resolve("manifest.json"), JsonOut.write(manifest).getBytes(StandardCharsets.UTF_8));

        // a person's acceptances, when the workbench keeps them: each component says whether it is accepted, and changed since
        java.nio.file.Path acceptedFile = Paths.get(args.get("accepted", "abanico/accepted.txt"));
        co.vimagox.abanico.check.Acceptances acceptances = Files.isRegularFile(acceptedFile)
                ? new co.vimagox.abanico.check.Acceptances(acceptedFile) : null;
        StringBuilder nav = new StringBuilder(), body = new StringBuilder();
        int variants = 0, approved = 0, failed = 0, components = 0, accepted = 0;
        String section = null;
        for (ComponentSpec c : catalog.components()) {
            List<VariantSpec> shown = new ArrayList<>();
            for (VariantSpec v : c.variants()) if (Main.wanted(v.id(), only, except)) shown.add(v);
            if (shown.isEmpty()) continue;
            String group = c.path().size() > 1 ? String.join(" / ", c.path().subList(0, c.path().size() - 1)) : "";
            if (!group.equals(section)) {
                if (section != null) nav.append("</ul>\n");
                nav.append("<p class=\"group\">").append(h(group.isEmpty() ? "Components" : group)).append("</p>\n<ul>\n");
                section = group;
            }
            String anchor = anchor(c.id());
            components++;
            String acceptance = acceptances == null ? null : acceptance(c, acceptances.of(c.id()), options.stylesheets());
            boolean isAccepted = acceptance != null && acceptance.startsWith("<span class=\"chip good\"");
            if (isAccepted) accepted++;
            nav.append("<li data-filter=\"").append(h(c.id().toLowerCase(Locale.ROOT))).append("\"><a href=\"#").append(anchor).append("\">")
                    .append(h(c.name())).append(isAccepted ? " <span class=\"accepted\" title=\"Accepted\">\u2713</span>" : "").append("</a></li>\n");

            body.append("<section class=\"component\" id=\"").append(anchor).append("\" data-filter=\"").append(h(c.id().toLowerCase(Locale.ROOT)))
                    .append("\">\n<header>\n<p class=\"path\">").append(h(group)).append("</p>\n<h2>").append(h(c.name()))
                    .append(acceptance == null ? "" : " " + acceptance).append("</h2>\n");
            if (c.description() != null) body.append("<p class=\"description\">").append(h(c.description())).append("</p>\n");
            body.append("</header>\n");
            for (VariantSpec v : shown) {
                variants++;
                VariantCheck.Result r = check(v, options);
                if (!r.passed()) failed++;
                if (r.status() == VariantCheck.Status.APPROVED) approved++;
                body.append(variant(site, v, r, manifestOf(manifest, v.id()), pictures));
            }
            body.append("</section>\n");
        }
        if (section != null) nav.append("</ul>\n");

        String page = template()
                .replace("{{home}}", home == null ? HOME : "<a class=\"home\" href=\"" + h(home) + "\">← " + h(args.get("home-label", "Home")) + "</a>")
                .replace("{{title}}", h(title))
                .replace("{{summary}}", h(variants + " variants of " + countComponents(manifest) + " components · "
                        + (acceptances == null ? "" : accepted + " of " + components + " accepted · ")
                        + (pictures ? approved + " approved · " : "") + failed + " failing · " + Approvals.platform()))
                .replace("{{nav}}", nav.toString())
                .replace("{{body}}", body.toString());
        Files.write(site.resolve("index.html"), page.getBytes(StandardCharsets.UTF_8));
        main.out.println("Wrote " + site.resolve("index.html") + " (" + variants + " variants, " + (pictures ? approved + " approved, " : "")
                + failed + " failing)");
        return 0;
    }

    /** [c]'s chip: accepted, by whom and when; changed since, and which variants; or not accepted yet. Only a person accepts. */
    private String acceptance(ComponentSpec c, co.vimagox.abanico.check.Acceptances.Acceptance a, List<String> sheets) throws Exception {
        if (a == null) return "<span class=\"chip quiet\">Not accepted yet</span>";
        ClassLoader l = main.loader();
        String look = a.look() == null ? null : FxStarter.call(() -> {
            Thread.currentThread().setContextClassLoader(l);
            return co.vimagox.abanico.check.LookPrint.of(c, sheets);
        }, 120);
        String when = a.day().isEmpty() ? "" : " on " + a.day();
        if (co.vimagox.abanico.check.Acceptances.status(a, look) == co.vimagox.abanico.check.Acceptances.Status.CHANGED) {
            List<String> changed = co.vimagox.abanico.check.LookPrint.changedVariants(c, a.look(), look);
            return "<span class=\"chip wait\" title=\"" + h("Accepted by " + a.by() + when + (changed.isEmpty() ? "" : "; changed since: "
                    + String.join(", ", changed))) + "\">Changed since accepted</span>";
        }
        return "<span class=\"chip good\" title=\"" + h("Accepted by " + a.by() + when) + "\">Accepted</span>";
    }

    private VariantCheck.Result check(VariantSpec v, VariantCheck.Options options) throws Exception {
        ClassLoader l = main.loader();
        return FxStarter.call(() -> {
            Thread.currentThread().setContextClassLoader(l);
            return VariantCheck.run(v, options);
        }, 120);
    }

    private String variant(Path site, VariantSpec v, VariantCheck.Result r, Map<?, ?> m, boolean pictures) throws Exception {
        StringBuilder b = new StringBuilder("<article class=\"variant\" id=\"").append(anchor(v.id())).append("\">\n");
        Picture p = r.picture();
        if (p == null && r.failure() == null) {
            try {
                p = main.picture(v, Collections.<String, String>emptyMap(), args);
            } catch (Exception notPictured) {
                p = null;
            }
        }
        b.append("<div class=\"stage\">");
        if (p != null) {
            String file = "pictures/" + Approvals.file(v) + ".png";
            Path to = site.resolve(file);
            Files.createDirectories(to.getParent());
            p.write(to);
            b.append("<img src=\"").append(h(file)).append("\" width=\"").append(p.width()).append("\" height=\"").append(p.height())
                    .append("\" loading=\"lazy\" alt=\"").append(h(v.title())).append("\">");
        } else {
            b.append("<p class=\"failure\">").append(h(r.failure() == null ? "No picture" : "Does not build: " + r.failure())).append("</p>");
        }
        b.append("</div>\n<div class=\"about\">\n<h3>").append(h(v.title())).append(" ").append(chip(v, r, pictures)).append("</h3>\n");
        if (v.description() != null) b.append("<p>").append(h(v.description())).append("</p>\n");

        List<?> inputs = m == null ? null : (List<?>) m.get("inputs");
        if (inputs != null && !inputs.isEmpty()) {
            b.append("<table>\n<caption>Inputs</caption>\n<tr><th>Name</th><th>Kind</th><th>Starts at</th></tr>\n");
            for (Object o : inputs) {
                Map<?, ?> i = (Map<?, ?>) o;
                String kind = String.valueOf(i.get("kind"));
                if (i.get("options") != null) kind += ": " + String.join(", ", strings((List<?>) i.get("options")));
                if (i.get("min") != null) kind += " " + McpServer.value(i.get("min")) + "–" + McpServer.value(i.get("max"));
                b.append("<tr><td>").append(h(String.valueOf(i.get("name")))).append("</td><td>").append(h(kind)).append("</td><td><code>")
                        .append(h(i.get("initial") == null ? "" : McpServer.value(i.get("initial")))).append("</code></td></tr>\n");
            }
            b.append("</table>\n");
        }
        List<?> outputs = m == null ? null : (List<?>) m.get("outputs");
        if (outputs != null && !outputs.isEmpty()) {
            b.append("<p class=\"outputs\"><span>Outputs</span> ");
            for (String o : strings(outputs)) b.append("<code>").append(h(o)).append("</code> ");
            b.append("</p>\n");
        }
        if (!r.findings().isEmpty()) {
            b.append("<ul class=\"findings\">\n");
            for (Accessibility.Finding f : r.findings()) {
                b.append("<li class=\"").append(f.level().name().toLowerCase(Locale.ROOT)).append("\"><strong>").append(h(f.rule())).append("</strong> ")
                        .append(h(f.message())).append("</li>\n");
            }
            b.append("</ul>\n");
        }
        b.append("<p class=\"meta\"><code>").append(h(v.id())).append("</code>");
        if (v.source() != null) b.append(" · <code>").append(h(v.source().getName())).append("</code>");
        if (r.approval() != null && r.status() == VariantCheck.Status.APPROVED) b.append(" · approved by ").append(h(r.approval().by()));
        b.append("</p>\n</div>\n</article>\n");
        return b.toString();
    }

    private static String chip(VariantSpec v, VariantCheck.Result r, boolean pictures) {
        String kind, text;
        if (r.failure() != null || !r.errors().isEmpty()) {
            kind = "bad";
            text = r.failure() != null ? "Does not build" : "Fails its checks";
        } else if (!pictures) {
            kind = "good";
            text = "Passes its checks";
        } else if (!v.picture()) {
            kind = "quiet";
            text = "Not pictured";
        } else {
            switch (r.status()) {
                case APPROVED: kind = "good"; text = "Approved"; break;
                case CHANGED: kind = "bad"; text = "Changed"; break;
                case NEW: kind = "wait"; text = "Waiting for approval"; break;
                default: kind = "quiet"; text = "Not pictured";
            }
        }
        return "<span class=\"chip " + kind + "\">" + text + "</span>";
    }

    private static Map<?, ?> manifestOf(Map<String, Object> manifest, String id) {
        for (Object c : (List<?>) manifest.get("components")) {
            for (Object v : (List<?>) ((Map<?, ?>) c).get("variants")) {
                if (id.equals(((Map<?, ?>) v).get("id"))) return (Map<?, ?>) v;
            }
        }
        return null;
    }

    private static int countComponents(Map<String, Object> manifest) {
        return ((List<?>) manifest.get("components")).size();
    }

    private static List<String> strings(List<?> l) {
        List<String> s = new ArrayList<>();
        for (Object o : l) s.add(String.valueOf(o));
        return s;
    }

    static String anchor(String id) {
        return id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    }

    /** [s] as HTML text, also inside an attribute. */
    static String h(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            switch (c) {
                case '&': b.append("&amp;"); break;
                case '<': b.append("&lt;"); break;
                case '>': b.append("&gt;"); break;
                case '"': b.append("&quot;"); break;
                case '\'': b.append("&#39;"); break;
                case '{': b.append("&#123;"); break; // no {{marker}} of the page's in what it shows
                default: b.append(c);
            }
        }
        return b.toString();
    }

    private static void clean(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        try (java.util.stream.Stream<Path> all = Files.walk(dir)) {
            List<Path> paths = new ArrayList<>();
            all.forEach(paths::add);
            Collections.reverse(paths);
            for (Path p : paths) Files.delete(p);
        }
    }

    private static String template() throws IOException {
        try (InputStream in = Export.class.getResourceAsStream("site.html")) {
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            return new String(b.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
