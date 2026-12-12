package co.vimagox.abanico.app;

import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Reloads the code shown in the window when a build writes new classes. The classpath's build folders ({@code build/classes/<lang>/main},
 * {@code build/resources/main}, {@code target/classes}, and those of a module whose {@code build/libs} jar is on the classpath) are polled;
 * once a change has settled, they are loaded again in a new class loader that looks in them first, and that loader is handed on to remake
 * the catalog. Abanico's own modules are never reloaded: their types are shared by the old and new classes.
 */
final class LiveCode {
    private static final long POLL_MS = 300;
    private static final long SETTLE_MS = 600;

    private final List<Path> roots;
    private final ClassLoader parent;
    private final Consumer<ClassLoader> reload;
    private ScheduledExecutorService poller;
    private long stamp;
    private long changedAt;

    LiveCode(List<Path> roots, ClassLoader parent, Consumer<ClassLoader> reload) {
        this.roots = roots;
        this.parent = parent;
        this.reload = reload;
    }

    List<Path> roots() {
        return roots;
    }

    /** Starts polling, when there is anything to poll. */
    void start() {
        if (roots.isEmpty() || poller != null) return;
        stamp = stamp();
        poller = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "abanico-live-code");
            t.setDaemon(true);
            return t;
        });
        poller.scheduleWithFixedDelay(this::poll, POLL_MS, POLL_MS, TimeUnit.MILLISECONDS);
    }

    private void poll() {
        long now = stamp();
        if (now != stamp) {
            stamp = now;
            changedAt = System.currentTimeMillis();
        } else if (changedAt != 0 && System.currentTimeMillis() - changedAt >= SETTLE_MS) {
            changedAt = 0;
            reload.accept(loader());
        }
    }

    /** A new loader of the build folders, in front of the app's. */
    ClassLoader loader() {
        List<URL> urls = new ArrayList<>();
        for (Path root : roots) {
            try {
                urls.add(root.toUri().toURL());
            } catch (MalformedURLException e) {
                // a path is always a URL
            }
        }
        return new FirstLoader(urls.toArray(new URL[0]), parent);
    }

    /** Changes when any file under the roots is added, removed or written. */
    private long stamp() {
        long h = 1;
        for (Path root : roots) {
            try (Stream<Path> files = Files.walk(root)) {
                Iterator<Path> it = files.iterator();
                while (it.hasNext()) {
                    Path f = it.next();
                    h = 31 * h + f.hashCode();
                    h = 31 * h + f.toFile().lastModified();
                }
            } catch (IOException | RuntimeException e) {
                // a folder being rewritten: the next poll sees it
                h = 31 * h + 7;
            }
        }
        return h;
    }

    /** The build folders of [classPath], but those holding Abanico itself. */
    static List<Path> roots(String classPath, Class<?>... abanico) {
        Set<Path> own = new LinkedHashSet<>();
        for (Class<?> c : abanico) {
            Path module = module(location(c));
            if (module != null) own.add(module);
        }
        Set<Path> roots = new LinkedHashSet<>();
        if (classPath == null) return new ArrayList<>(roots);
        for (String entry : classPath.split(File.pathSeparator)) {
            if (entry.isEmpty()) continue;
            Path p = Paths.get(entry).toAbsolutePath().normalize();
            Path module = module(p);
            if (module == null || own.contains(module)) continue;
            if (Files.isDirectory(p)) {
                roots.add(p);
            } else {
                // a module's jar: its classes and resources folders, which a continuous build keeps up to date
                Path classes = module.resolve("build/classes");
                if (Files.isDirectory(classes)) {
                    try (DirectoryStream<Path> langs = Files.newDirectoryStream(classes)) {
                        for (Path lang : langs) if (Files.isDirectory(lang.resolve("main"))) roots.add(lang.resolve("main"));
                    } catch (IOException e) {
                        // no classes to watch
                    }
                }
                Path resources = module.resolve("build/resources/main");
                if (Files.isDirectory(resources)) roots.add(resources);
            }
        }
        return new ArrayList<>(roots);
    }

    /** The module a build folder or a {@code build/libs} jar belongs to, or {@code null} when [p] is neither. */
    static Path module(Path p) {
        if (p == null) return null;
        String s = p.toString().replace(File.separatorChar, '/');
        for (String output : new String[]{"/build/classes/", "/build/resources/", "/target/classes"}) {
            int at = s.indexOf(output);
            if (at > 0 && !s.endsWith(".jar")) return Paths.get(s.substring(0, at).replace('/', File.separatorChar));
        }
        Path libs = p.getParent();
        if (s.endsWith(".jar") && libs != null && libs.getFileName() != null && libs.getFileName().toString().equals("libs")
                && libs.getParent() != null && libs.getParent().getFileName().toString().equals("build")) {
            return libs.getParent().getParent();
        }
        return null;
    }

    private static Path location(Class<?> c) {
        try {
            CodeSource source = c.getProtectionDomain().getCodeSource();
            return source == null ? null : Paths.get(source.getLocation().toURI()).toAbsolutePath().normalize();
        } catch (URISyntaxException | RuntimeException e) {
            return null;
        }
    }

    /** Looks in its own folders before its parent, so a class rebuilt there is loaded anew. */
    static final class FirstLoader extends URLClassLoader {
        FirstLoader(URL[] urls, ClassLoader parent) {
            super(urls, parent);
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                Class<?> c = findLoadedClass(name);
                if (c == null) {
                    try {
                        c = findClass(name);
                    } catch (ClassNotFoundException e) {
                        return super.loadClass(name, resolve);
                    }
                }
                if (resolve) resolveClass(c);
                return c;
            }
        }

        @Override
        public URL getResource(String name) {
            URL own = findResource(name);
            return own != null ? own : super.getResource(name);
        }
    }
}
