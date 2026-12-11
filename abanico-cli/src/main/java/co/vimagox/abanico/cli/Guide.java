package co.vimagox.abanico.cli;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** How to build a component with Abanico, step by step: {@code abanico guide}. The same text is the repository's docs/guide.md. */
final class Guide {
    private Guide() {}

    static String text() throws IOException {
        try (InputStream in = Guide.class.getResourceAsStream("guide.md")) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            return new String(b.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
