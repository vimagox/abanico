package co.vimagox.abanico.app;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.net.URISyntaxException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Finds the source of a class for the Source tab: {@code <root>/<package as folders>/<OuterClass>.java} under each source root given to the
 * app, then a {@code .java} next to the class on the classpath (a library may ship its variants' sources as resources, and a sources jar
 * on the classpath is read so too), then the sources jar of the jar the class comes from: {@code name-1.0-sources.jar} beside
 * {@code name-1.0.jar} (a Maven repository, a build's {@code build/libs}) or in a folder next to its folder (Gradle's cache keeps each file
 * of a version in a folder of its own).
 */
final class Sources {
    private final List<Path> roots;

    Sources(List<Path> roots) {
        this.roots = new ArrayList<>(roots);
    }

    /** The source text of [cls]'s file, or {@code null} when it cannot be found. */
    String of(Class<?> cls) {
        if (cls == null) return null;
        Class<?> outer = cls;
        while (outer.getEnclosingClass() != null) outer = outer.getEnclosingClass();
        String relative = outer.getName().replace('.', '/') + ".java";
        for (Path root : roots) {
            Path file = root.resolve(relative);
            if (Files.isRegularFile(file)) {
                try {
                    return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                } catch (IOException e) {
                    return null;
                }
            }
        }
        try (InputStream in = outer.getResourceAsStream("/" + relative)) {
            if (in != null) return read(in);
        } catch (IOException e) {
            return null;
        }
        Path jar = jarOf(outer);
        if (jar == null) return null;
        for (Path sources : sourcesJars(jar)) {
            try (ZipFile zip = new ZipFile(sources.toFile())) {
                ZipEntry entry = zip.getEntry(relative);
                if (entry != null) {
                    try (InputStream in = zip.getInputStream(entry)) {
                        return read(in);
                    }
                }
            } catch (IOException e) {
                // not a jar to read: try the next
            }
        }
        return null;
    }

    /** What to say when [cls] has no source: where it was looked for, and what to do. */
    String missing(Class<?> cls) {
        Class<?> outer = cls;
        while (outer.getEnclosingClass() != null) outer = outer.getEnclosingClass();
        StringBuilder b = new StringBuilder("// No source for ").append(cls.getName()).append(".");
        Path jar = jarOf(outer);
        if (jar != null) {
            String name = jar.getFileName().toString();
            String sources = name.substring(0, name.length() - ".jar".length()) + "-sources.jar";
            b.append("\n// It comes from ").append(name).append(", and its sources jar, ").append(sources).append(",")
                    .append("\n// is neither beside it nor on the classpath.")
                    .append("\n// Add the sources jar to the classpath (in Gradle: runtimeOnly(\"group:name:version:sources\")),")
                    .append("\n// or have the library put its variants' .java files in its variants jar.");
            return b.toString();
        }
        b.append("\n// Looked in:");
        for (Path p : roots) b.append("\n//   ").append(p);
        b.append("\n//   the classpath, next to the class");
        b.append("\n// Give the app its source folder: Abanico.create().sourceRoot(\"src/main/java\")");
        return b.toString();
    }

    /** The jar [cls] was loaded from, or {@code null} (a folder of classes, or no location). */
    static Path jarOf(Class<?> cls) {
        try {
            CodeSource source = cls.getProtectionDomain().getCodeSource();
            if (source == null || source.getLocation() == null) return null;
            Path p = Paths.get(source.getLocation().toURI());
            return Files.isRegularFile(p) && p.getFileName().toString().endsWith(".jar") ? p : null;
        } catch (URISyntaxException | RuntimeException e) {
            return null;
        }
    }

    /** Where [jar]'s sources jar may be: beside it, then in the folders next to its folder. */
    static List<Path> sourcesJars(Path jar) {
        String name = jar.getFileName().toString();
        String sources = name.substring(0, name.length() - ".jar".length()) + "-sources.jar";
        List<Path> found = new ArrayList<>();
        Path beside = jar.resolveSibling(sources);
        if (Files.isRegularFile(beside)) found.add(beside);
        Path folder = jar.getParent(), up = folder == null ? null : folder.getParent();
        if (up != null) {
            try (DirectoryStream<Path> siblings = Files.newDirectoryStream(up)) {
                for (Path d : siblings) {
                    Path p = d.resolve(sources);
                    if (!d.equals(folder) && Files.isRegularFile(p)) found.add(p);
                }
            } catch (IOException | RuntimeException e) {
                // no folders to look in
            }
        }
        return found;
    }

    private static String read(InputStream in) throws IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
