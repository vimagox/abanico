package co.vimagox.abanico.cli;

import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * A project's classes (its folders of classes and resources, and its jars), read again once they change: a long-lived server shows what was
 * compiled last, not what was there when it started.
 *
 * <p>Abanico, JavaFX and the JDK come from the parent, as do any other classes the server itself was started with: put only the project's
 * classpath here, and Abanico's on the server's own. A class both have comes from the parent, once.
 */
final class ProjectLoader {
    private final List<Path> entries = new ArrayList<>();
    private final ClassLoader parent;
    private URLClassLoader current;
    private String stamp;

    /** [classpath]: entries separated by the platform's path separator. */
    ProjectLoader(String classpath, ClassLoader parent) {
        for (String e : classpath.split(File.pathSeparator)) if (!e.trim().isEmpty()) entries.add(Paths.get(e.trim()).toAbsolutePath());
        this.parent = parent;
    }

    /** The loader of the classes as they are now: the last one while nothing changed, else a new one. */
    synchronized ClassLoader get() throws IOException {
        String now = stamp();
        if (current == null || !now.equals(stamp)) {
            if (current != null) current.close();
            List<URL> urls = new ArrayList<>();
            for (Path p : entries) {
                try {
                    urls.add(p.toUri().toURL());
                } catch (MalformedURLException e) {
                    throw new IOException(e);
                }
            }
            current = new URLClassLoader(urls.toArray(new URL[0]), parent);
            stamp = now;
        }
        return current;
    }

    /** What the entries are now: every file's path, size and time, in a few numbers. */
    private String stamp() throws IOException {
        long count = 0, size = 0, newest = 0, hash = 0;
        for (Path p : entries) {
            if (Files.isDirectory(p)) {
                try (Stream<Path> files = Files.walk(p)) {
                    for (Path f : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator) {
                        count++;
                        size += Files.size(f);
                        long t = Files.getLastModifiedTime(f).toMillis();
                        newest = Math.max(newest, t);
                        hash = hash * 31 + f.toString().hashCode() + t;
                    }
                }
            } else if (Files.exists(p)) {
                count++;
                size += Files.size(p);
                newest = Math.max(newest, Files.getLastModifiedTime(p).toMillis());
            }
        }
        return count + ":" + size + ":" + newest + ":" + hash;
    }
}
