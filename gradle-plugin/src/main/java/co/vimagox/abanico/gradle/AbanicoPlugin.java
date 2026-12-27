package co.vimagox.abanico.gradle;

import org.gradle.api.GradleException;
import org.gradle.api.JavaVersion;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.artifacts.dsl.DependencyHandler;
import org.gradle.api.plugins.JavaPluginExtension;
import org.gradle.api.tasks.JavaExec;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.jvm.toolchain.JavaToolchainService;
import org.gradle.process.CommandLineArgumentProvider;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * {@code co.vimagox.abanico}: Abanico's command line as tasks of a project, run with the project's classes and resources, so its variants are
 * found. Values come from Gradle properties, {@code -Pvariant=...}:
 *
 * <ul>
 *     <li>{@code abanicoList}: the components and their variants.</li>
 *     <li>{@code abanicoManifest}: the catalog as JSON, in {@code build/abanico/manifest.json}.</li>
 *     <li>{@code abanicoRender -Pvariant=Status/Badge/Tones [-Pset=Text=Late,Tone=BAD] [-Pout=file.png]}: a variant as a picture.</li>
 *     <li>{@code abanicoCheck [-Ponly=Status/Badge]}: every variant checked; fails when one fails.</li>
 *     <li>{@code abanicoApprove -Pvariant=... [-Papprover=name]}: keeps a variant's received picture as approved.</li>
 *     <li>{@code abanicoAccepted}: which components a person accepted, which changed since, which are not yet, and the lists'.</li>
 *     <li>{@code abanicoRequireAccepted}: fails unless {@code abanico.requireAccepted} (all, by default) is accepted and unchanged: for a
 *     release to depend on.</li>
 *     <li>{@code abanicoNew -Pcomponent=Status/Badge -Ppackage=com.acme.badge}: a component's first files; in the library's module, when
 *     {@code abanico.library} names it.</li>
 *     <li>{@code abanicoPromote -Ppackage=com.acme.badge -Pto=../library [-PdryRun=true] [-Pforce=true]}: a done component to its library.</li>
 *     <li>{@code abanicoExport [-Pout=dir] [-Ptitle=name]}: the catalog as a static web site, in {@code build/abanico/site}.</li>
 *     <li>{@code abanicoMcp}: writes {@code build/abanico/mcp/abanico-mcp} (and {@code .bat}), which starts Abanico's MCP server for this
 *     project, and says how to give it to an agent.</li>
 *     <li>{@code abanicoGuide}: how to build a component with Abanico.</li>
 * </ul>
 */
public class AbanicoPlugin implements Plugin<Project> {
    static final String GROUP = "abanico";
    static final String MAIN = "co.vimagox.abanico.cli.Main";

    @Override
    public void apply(Project project) {
        project.getPluginManager().apply("java");
        AbanicoExtension ext = project.getExtensions().create("abanico", AbanicoExtension.class);
        ext.getApproved().convention("src/test/abanico");
        ext.getReceived().convention("build/abanico");
        ext.getWidth().convention(640.0);
        ext.getHeadless().convention(true);
        ext.getPictures().convention(true);
        ext.getTitle().convention(project.getName());
        ext.getAccepted().convention("abanico/accepted.txt");
        JavaPluginExtension java = project.getExtensions().getByType(JavaPluginExtension.class);
        ext.getJavaVersion().convention(project.provider(() -> java.getToolchain().getLanguageVersion().isPresent()
                ? java.getToolchain().getLanguageVersion().get().asInt() : Integer.parseInt(JavaVersion.current().getMajorVersion())));

        Configuration tools = project.getConfigurations().create("abanico", c -> {
            c.setDescription("Abanico's command line, and the JavaFX and Monocle it runs with");
            c.setCanBeConsumed(false);
            c.setCanBeResolved(true);
        });
        tools.defaultDependencies(deps -> {
            DependencyHandler d = project.getDependencies();
            Project cli = project.getRootProject().findProject(":abanico-cli");
            deps.add(cli != null ? d.project(Collections.singletonMap("path", ":abanico-cli"))
                    : d.create("co.vimagox.abanico:abanico-cli:" + version()));
            int jv = ext.getJavaVersion().get();
            if (jv >= 9) {
                String fx = jv >= 23 ? "25.0.5" : jv >= 17 ? "21.0.13" : "17.0.13";
                for (String m : Arrays.asList("base", "graphics", "controls")) deps.add(d.create("org.openjfx:javafx-" + m + ":" + fx + ":" + platform()));
            }
            if (ext.getHeadless().get()) {
                deps.add(d.create("org.testfx:testfx-core:4.0.18"));
                String monocle = jv <= 8 ? "8u76-b04" : jv < 17 ? "jdk-12.0.1+2" : jv < 21 ? "17.0.10" : "21.0.2";
                deps.add(d.create("org.testfx:openjfx-monocle:" + monocle));
            }
        });

        task(project, ext, tools, "abanicoList", "The components and their variants.", p -> list("list"));
        task(project, ext, tools, "abanicoManifest", "The catalog as JSON, in build/abanico/manifest.json.",
                p -> list("manifest", "--out", project.getLayout().getBuildDirectory().file("abanico/manifest.json").get().getAsFile().getPath()));
        task(project, ext, tools, "abanicoRender", "A variant as a picture: -Pvariant=<id> [-Pset=Name=value,...] [-Pout=file.png].", p -> {
            List<String> a = list("render", required(p, "variant"), "--out",
                    optional(p, "out", project.getLayout().getBuildDirectory().file("abanico/render.png").get().getAsFile().getPath()));
            for (String s : split(optional(p, "set", ""))) a.addAll(list("--set", s));
            return a;
        });
        task(project, ext, tools, "abanicoCheck",
                "Every variant: builds, keeps the accessibility rules, is its approved picture (unless abanico.pictures is false). [-Ponly=<id>,...]",
                p -> check(ext, p));
        task(project, ext, tools, "abanicoApprove", "Keeps a variant's received picture as approved: -Pvariant=<id> [-Papprover=name].", p -> {
            List<String> a = list("approve", required(p, "variant"));
            String by = optional(p, "approver", null);
            if (by != null) a.addAll(list("--by", by));
            return a;
        });
        task(project, ext, tools, "abanicoAccepted",
                "Which components a person accepted, which changed since, which are not yet; the lists' too.", p -> list("accepted"));
        task(project, ext, tools, "abanicoRequireAccepted",
                "Fails unless abanico.requireAccepted (every list named, or all) is accepted and unchanged: for a release to depend on.", p -> {
                    List<String> require = ext.getRequireAccepted().get();
                    return list("accepted", "--require", require.isEmpty() ? "all" : String.join(",", require));
                });
        task(project, ext, tools, "abanicoNew", "A new component's files: -Pcomponent=Section/Name -Ppackage=com.acme.name.",
                p -> list("new", required(p, "component"), "--package", required(p, "package")));
        task(project, ext, tools, "abanicoPromote",
                "Moves a checked, approved component to its library: -Ppackage=com.acme.name -Pto=<module> [-PdryRun=true] [-Pforce=true].", p -> {
                    List<String> a = list("promote", "--package", required(p, "package"), "--to", project.file(required(p, "to")).getPath(), "--from",
                            project.getProjectDir().getPath());
                    if (Boolean.parseBoolean(optional(p, "dryRun", "false"))) a.add("--dry-run");
                    if (Boolean.parseBoolean(optional(p, "force", "false"))) a.add("--force");
                    return a;
                });
        task(project, ext, tools, "abanicoExport", "The catalog as a static web site, in build/abanico/site. [-Pout=dir] [-Ptitle=name]", p -> {
            List<String> a = list("export", "--out", project.file(optional(p, "out", "build/abanico/site")).getPath(), "--title",
                    optional(p, "title", ext.getTitle().get()));
            for (String s : ext.getExcept().get()) a.addAll(list("--except", s));
            return a;
        });
        task(project, ext, tools, "abanicoGuide", "How to build a component with Abanico.", p -> list("guide"));
        McpScript.register(project, ext, tools);
    }

    /** abanicoCheck's own options: -Ponly and the extension's except. */
    static List<String> check(AbanicoExtension ext, Project p) {
        List<String> a = list("check");
        for (String s : split(optional(p, "only", ""))) a.addAll(list("--only", s));
        for (String s : ext.getExcept().get()) a.addAll(list("--except", s));
        return a;
    }

    /** The JVM options of headless JavaFX. */
    static List<String> headless() {
        return Arrays.asList("-Djava.awt.headless=true", "-Dtestfx.headless=true", "-Dtestfx.robot=glass", "-Dglass.platform=Monocle",
                "-Dmonocle.platform=Headless", "-Dprism.order=sw", "-Dprism.text=t2k");
    }

    /** The options every command takes from the extension (the MCP server's too). */
    static List<String> shared(AbanicoExtension ext) {
        List<String> a = new ArrayList<>();
        for (String s : ext.getStylesheets().get()) a.addAll(list("--stylesheet", s));
        for (String s : ext.getVariantSets().get()) a.addAll(list("--variants", s));
        a.addAll(list("--approved", ext.getApproved().get(), "--received", ext.getReceived().get(), "--width", String.valueOf(ext.getWidth().get())));
        // check reads it (abanicoCheck, and the MCP server's check_variants), and export, which then compares no picture; promote
        // always wants approved pictures
        if (!ext.getPictures().get()) a.addAll(list("--pictures", "false"));
        for (java.util.Map.Entry<String, String> t : ext.getThemes().get().entrySet()) a.addAll(list("--theme", t.getKey() + "=" + t.getValue()));
        for (Double s : ext.getTextScales().get()) a.addAll(list("--text-scale", String.valueOf(s)));
        a.addAll(list("--accepted", ext.getAccepted().get()));
        for (java.util.Map.Entry<String, String> l : ext.getToAccept().get().entrySet()) a.addAll(list("--list", l.getKey() + "=" + l.getValue()));
        if (ext.getLibrary().isPresent()) a.addAll(list("--library", ext.getLibrary().get()));
        return a;
    }

    private interface Command {
        List<String> args(Project project);
    }

    private static void task(Project project, AbanicoExtension ext, Configuration tools, String name, String description, Command command) {
        project.getTasks().register(name, JavaExec.class, t -> {
            t.setGroup(GROUP);
            t.setDescription(description);
            t.dependsOn("classes");
            SourceSetContainer sets = project.getExtensions().getByType(SourceSetContainer.class);
            t.setClasspath(sets.getByName("main").getRuntimeClasspath().plus(tools));
            t.getMainClass().set(MAIN);
            t.setWorkingDir(project.getProjectDir());
            JavaToolchainService toolchains = project.getExtensions().getByType(JavaToolchainService.class);
            JavaPluginExtension java = project.getExtensions().getByType(JavaPluginExtension.class);
            if (java.getToolchain().getLanguageVersion().isPresent()) t.getJavaLauncher().set(toolchains.launcherFor(java.getToolchain()));
            t.getArgumentProviders().add((CommandLineArgumentProvider) () -> {
                List<String> a = new ArrayList<>(command.args(project));
                a.addAll(shared(ext));
                return a;
            });
            t.getJvmArgumentProviders().add((CommandLineArgumentProvider) () -> {
                List<String> a = new ArrayList<>();
                if (ext.getHeadless().get()) a.addAll(headless());
                String by = optional(project, "approver", null);
                if (by != null) a.add("-Dabanico.approver=" + by);
                return a;
            });
        });
    }

    static List<String> list(String... items) {
        return new ArrayList<>(Arrays.asList(items));
    }

    private static List<String> split(String value) {
        List<String> parts = new ArrayList<>();
        for (String s : value.split(",")) if (!s.trim().isEmpty()) parts.add(s.trim());
        return parts;
    }

    private static String required(Project p, String name) {
        Object v = p.findProperty(name);
        if (v == null || v.toString().trim().isEmpty()) throw new GradleException("Give -P" + name + "=...");
        return v.toString();
    }

    private static String optional(Project p, String name, String fallback) {
        Object v = p.findProperty(name);
        return v == null ? fallback : v.toString();
    }

    static String platform() {
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        String arch = System.getProperty("os.arch");
        boolean arm = "aarch64".equals(arch) || "arm64".equals(arch);
        if (os.contains("win")) return "win";
        if (os.contains("mac")) return arm ? "mac-aarch64" : "mac";
        return arm ? "linux-aarch64" : "linux";
    }

    static String version() {
        try (InputStream in = AbanicoPlugin.class.getResourceAsStream("plugin.properties")) {
            Properties p = new Properties();
            p.load(in);
            return p.getProperty("version");
        } catch (IOException | RuntimeException e) {
            throw new GradleException("Abanico's plugin does not know its version", e);
        }
    }
}
