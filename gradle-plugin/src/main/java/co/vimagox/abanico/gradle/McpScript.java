package co.vimagox.abanico.gradle;

import org.gradle.api.DefaultTask;
import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.FileCollection;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.plugins.JavaPluginExtension;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Classpath;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;
import org.gradle.jvm.toolchain.JavaToolchainService;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * {@code abanicoMcp}: writes the scripts that start Abanico's MCP server for this project ({@code build/abanico/mcp/abanico-mcp}, and
 * {@code abanico-mcp.bat}), and prints what to add to an agent's MCP settings. The server runs on Abanico's classpath; it reads the
 * project's classes from their folders, again when they change, and compiles them with this build before each tool that reads them.
 */
@DisableCachingByDefault(because = "Writes two small scripts with this machine's paths")
public abstract class McpScript extends DefaultTask {

    @Classpath
    public abstract ConfigurableFileCollection getTools();

    /**
     * The project's classpath, Abanico's taken out: paths only, as the script names them.
     *
     * @return the property
     */
    @Input
    public abstract ListProperty<String> getProjectClasspath();

    @Input
    public abstract Property<String> getJava();

    @Input
    public abstract ListProperty<String> getJvmArgs();

    @Input
    public abstract ListProperty<String> getArgs();

    @Input
    public abstract Property<String> getWorkingDir();

    @Input
    public abstract Property<String> getCompile();

    @OutputFile
    public abstract RegularFileProperty getScript();

    @OutputFile
    public abstract RegularFileProperty getWindowsScript();

    static void register(Project project, AbanicoExtension ext, Configuration tools) {
        // the server reads the jars of the build's other modules (a library's), which the classes task leaves as they were
        project.getTasks().register("abanicoClasses", t -> {
            t.setGroup(AbanicoPlugin.GROUP);
            t.setDescription("Builds all the MCP server reads: this project's classes, and the modules it depends on.");
            t.dependsOn(project.getExtensions().getByType(SourceSetContainer.class).getByName("main").getRuntimeClasspath());
        });
        project.getTasks().register("abanicoMcp", McpScript.class, t -> {
            t.setGroup(AbanicoPlugin.GROUP);
            t.setDescription("Writes build/abanico/mcp/abanico-mcp, which starts Abanico's MCP server for this project, for AI agents.");
            t.getTools().from(tools);
            SourceSetContainer sets = project.getExtensions().getByType(SourceSetContainer.class);
            FileCollection runtime = sets.getByName("main").getRuntimeClasspath();
            // the project's own: what Abanico's classpath does not have already. Built first, so the server finds it.
            t.dependsOn(runtime);
            t.getProjectClasspath().set(project.provider(() -> {
                Set<File> own = new LinkedHashSet<>(runtime.getFiles());
                own.removeAll(tools.getFiles());
                List<String> paths = new ArrayList<>();
                for (File f : own) paths.add(f.getAbsolutePath());
                return paths;
            }));
            JavaPluginExtension java = project.getExtensions().getByType(JavaPluginExtension.class);
            JavaToolchainService toolchains = project.getExtensions().getByType(JavaToolchainService.class);
            t.getJava().set(project.provider(() -> java.getToolchain().getLanguageVersion().isPresent()
                    ? toolchains.launcherFor(java.getToolchain()).get().getExecutablePath().getAsFile().getAbsolutePath()
                    : new File(System.getProperty("java.home"), "bin/java").getAbsolutePath()));
            t.getJvmArgs().set(project.provider(() -> ext.getHeadless().get() ? AbanicoPlugin.headless() : new ArrayList<String>()));
            t.getArgs().set(project.provider(() -> AbanicoPlugin.shared(ext)));
            t.getWorkingDir().set(project.getProjectDir().getAbsolutePath());
            boolean windows = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
            File wrapper = new File(project.getRootDir(), windows ? "gradlew.bat" : "gradlew");
            String classes = (project.getPath().equals(":") ? "" : project.getPath()) + ":abanicoClasses";
            t.getCompile().set(wrapper.exists() ? quote(wrapper.getAbsolutePath()) + " -q --offline " + classes : "");
            t.getScript().set(project.getLayout().getBuildDirectory().file("abanico/mcp/abanico-mcp"));
            t.getWindowsScript().set(project.getLayout().getBuildDirectory().file("abanico/mcp/abanico-mcp.bat"));
        });
    }

    @TaskAction
    public void write() throws IOException {
        List<String> cmd = new ArrayList<>();
        cmd.add(getJava().get());
        cmd.addAll(getJvmArgs().get());
        cmd.add("-cp");
        cmd.add(join(getTools().getFiles()));
        cmd.add(AbanicoPlugin.MAIN);
        cmd.add("mcp");
        cmd.add("--classpath");
        cmd.add(String.join(File.pathSeparator, getProjectClasspath().get()));
        if (!getCompile().get().isEmpty()) {
            cmd.add("--compile");
            cmd.add(getCompile().get());
        }
        cmd.addAll(getArgs().get());

        File sh = getScript().get().getAsFile(), bat = getWindowsScript().get().getAsFile();
        Files.createDirectories(sh.getParentFile().toPath());
        StringBuilder unix = new StringBuilder("#!/bin/sh\n# Abanico's MCP server for this project, written by abanicoMcp: write it again after the build changes.\ncd ")
                .append(shell(getWorkingDir().get())).append(" || exit 1\nexec");
        for (String c : cmd) unix.append(' ').append(shell(c));
        Files.write(sh.toPath(), unix.append('\n').toString().getBytes(StandardCharsets.UTF_8));
        sh.setExecutable(true);
        StringBuilder win = new StringBuilder("@echo off\r\nrem Abanico's MCP server for this project, written by abanicoMcp\r\ncd /d \"")
                .append(getWorkingDir().get()).append("\" || exit /b 1\r\n");
        for (String c : cmd) win.append(quote(c)).append(' ');
        Files.write(bat.toPath(), win.append("\r\n").toString().getBytes(StandardCharsets.UTF_8));

        getLogger().lifecycle("Wrote " + sh + " (and .bat). To give it to an agent, add to its MCP settings (.mcp.json):\n\n"
                + "{\n  \"mcpServers\": {\n    \"abanico\": { \"command\": \"" + sh.getAbsolutePath().replace("\\", "\\\\") + "\" }\n  }\n}\n\n"
                + "It compiles the project before each tool that reads it; write it again (abanicoMcp) when the dependencies change.");
    }

    private static String join(Set<File> files) {
        List<String> paths = new ArrayList<>();
        for (File f : files) paths.add(f.getAbsolutePath());
        return String.join(File.pathSeparator, paths);
    }

    /** [s] for sh, in single quotes. */
    static String shell(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }

    /** [s] in double quotes, for cmd and for the compile command. */
    static String quote(String s) {
        return s.matches("[A-Za-z0-9_./:\\\\=+-]+") ? s : "\"" + s + "\"";
    }
}
