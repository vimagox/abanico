package co.vimagox.abanico.app;

import javafx.application.Platform;
import javafx.collections.ObservableList;
import javafx.scene.Node;
import javafx.scene.Parent;

import java.io.File;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Reloads the variants' style sheets when their source files are saved, without a build. A sheet loaded from a build's output
 * ({@code build/resources/main}, {@code build/libs/*.jar}, {@code target/classes}) or from a jar is traced back to
 * {@code src/main/resources} of its module, or to a {@code resources} folder beside a source root. Such files are polled; on a change
 * every sheet list in the window that names one is pointed at the source file, under a new URL so JavaFX parses it again.
 */
final class LiveStyles {
    private static final long POLL_MS = 250;
    private static final String[] OUTPUTS = {"/build/resources/main/", "/target/classes/"};

    private final Parent window;
    private final List<Path> resourceRoots = new ArrayList<>();
    // FX thread only: a sheet's URL (without a query) to its source file, or to null when it has none
    private final Map<String, Path> sourceOf = new HashMap<>();
    private final Map<Path, String> current = new HashMap<>();
    private final Map<Path, Long> stamps = new ConcurrentHashMap<>();
    private ScheduledExecutorService poller;
    private int version;

    private final boolean on;
    private Runnable reloaded = () -> {};

    LiveStyles(Parent window, List<Path> sourceRoots, boolean on) {
        this.window = window;
        this.on = on;
        for (Path root : sourceRoots) {
            Path parent = root.getParent();
            if (parent != null) resourceRoots.add(parent.resolve("resources"));
        }
    }

    /** Told after a sheet is reloaded. */
    void onReload(Runnable reloaded) {
        this.reloaded = reloaded;
    }

    /** The URL to read [url]'s content from: its source file when it has one, else itself. */
    String readFrom(String url) {
        String key = url.indexOf('?') < 0 ? url : url.substring(0, url.indexOf('?'));
        Path file = find(key);
        return file != null ? file.toUri().toString() : key;
    }

    /** Watches the source files of the sheets under [root], and points them at the latest version of those already changed. */
    void adopt(Node root) {
        if (on) walk(root);
    }

    private void walk(Node node) {
        if (!(node instanceof Parent)) return;
        Parent p = (Parent) node;
        ObservableList<String> sheets = p.getStylesheets();
        for (int i = 0; i < sheets.size(); i++) {
            String sheet = sheets.get(i);
            Path file = source(sheet);
            if (file == null) continue;
            String latest = current.get(file);
            if (latest != null && !latest.equals(sheet)) sheets.set(i, latest);
        }
        for (Node child : p.getChildrenUnmodifiable()) walk(child);
    }

    private Path source(String sheet) {
        String key = sheet.indexOf('?') < 0 ? sheet : sheet.substring(0, sheet.indexOf('?'));
        if (sourceOf.containsKey(key)) return sourceOf.get(key);
        Path file = find(key);
        sourceOf.put(key, file);
        if (file != null) watch(file);
        return file;
    }

    /** The source file of a sheet's URL, or null. */
    Path find(String url) {
        try {
            String relative;
            Path module = null;
            if (url.startsWith("jar:file:") && url.contains("!/")) {
                int bang = url.indexOf("!/");
                Path jar = Paths.get(new URI(url.substring(4, bang)));
                relative = url.substring(bang + 2);
                Path libs = jar.getParent();
                if (libs != null && libs.getFileName().toString().equals("libs") && libs.getParent() != null
                        && libs.getParent().getFileName().toString().equals("build")) {
                    module = libs.getParent().getParent();
                }
            } else if (url.startsWith("file:")) {
                String path = new File(new URI(url)).getPath().replace(File.separatorChar, '/');
                relative = null;
                for (String output : OUTPUTS) {
                    int at = path.indexOf(output);
                    if (at >= 0) {
                        module = Paths.get(path.substring(0, at));
                        relative = path.substring(at + output.length());
                        break;
                    }
                }
                // a sheet given straight from the sources is its own source
                if (relative == null) return path.contains("/src/") && Files.isRegularFile(Paths.get(path)) ? Paths.get(path) : null;
            } else {
                return null;
            }
            List<Path> candidates = new ArrayList<>();
            if (module != null) candidates.add(module.resolve("src/main/resources"));
            candidates.addAll(resourceRoots);
            for (Path root : candidates) {
                Path file = root.resolve(relative).normalize();
                if (Files.isRegularFile(file)) return file.toAbsolutePath();
            }
        } catch (Exception e) {
            // not a URL to a file we can read: nothing to watch
        }
        return null;
    }

    private void watch(Path file) {
        stamps.put(file, file.toFile().lastModified());
        if (poller != null) return;
        poller = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "abanico-live-styles");
            t.setDaemon(true);
            return t;
        });
        poller.scheduleWithFixedDelay(this::poll, POLL_MS, POLL_MS, TimeUnit.MILLISECONDS);
    }

    private void poll() {
        for (Map.Entry<Path, Long> e : stamps.entrySet()) {
            long now = e.getKey().toFile().lastModified();
            if (now != 0 && now != e.getValue()) {
                e.setValue(now);
                Path file = e.getKey();
                Platform.runLater(() -> reload(file));
            }
        }
    }

    /** Points every sheet list that names [file] at its saved text. */
    void reload(Path file) {
        String latest = file.toUri() + "?v=" + (++version);
        current.put(file, latest);
        sourceOf.put(file.toUri().toString(), file);
        walk(window);
        reloaded.run();
        System.err.println("Abanico: reloaded " + file.getFileName());
    }
}
