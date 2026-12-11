package co.vimagox.abanico.app;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Finds the source of a class for the Source tab: {@code <root>/<package as folders>/<OuterClass>.java} under each source root given to the
 * app, then a {@code .java} next to the class on the classpath (a library may ship its variants' sources as resources).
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
            if (in == null) return null;
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    /** Where to look, for the message when nothing is found. */
    List<Path> roots() {
        return roots;
    }
}
