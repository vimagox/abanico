package co.vimagox.abanico.samples;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import co.vimagox.abanico.check.LookPrint;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;
import org.testfx.api.FxToolkit;
import org.testfx.util.WaitForAsyncUtils;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

/**
 * A component's look fingerprint is the same on every system for one JavaFX version: the samples' fingerprints, taken on another system
 * and kept in {@code look-prints.txt}, are the ones taken here. Each run writes what it took to {@code build/look-prints/}; a JavaFX version
 * with none kept yet is skipped, and fails in CI.
 */
public class LookPrintsTest {
    private static final String KEPT = "/co/vimagox/abanico/samples/look-prints.txt";

    @BeforeClass
    public static void toolkit() throws Exception {
        FxToolkit.registerPrimaryStage();
    }

    private static Map<String, String> take() throws Exception {
        List<String> sheets = Collections.singletonList(LookPrintsTest.class.getResource("/co/vimagox/abanico/samples/samples.css").toExternalForm());
        return WaitForAsyncUtils.asyncFx(() -> {
            Map<String, String> prints = new LinkedHashMap<>();
            for (ComponentSpec c : Catalog.discover().ownComponents()) prints.put(c.id(), LookPrint.of(c, sheets));
            return prints;
        }).get(60, TimeUnit.SECONDS);
    }

    @Test
    public void theSamplesLooks_areTheFingerprintsKept_forThisJavaFx() throws Exception {
        Map<String, String> now = take();
        // the same twice in one run: nothing in a fingerprint moves on its own
        assertEquals(now, take());

        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, String> e : now.entrySet()) lines.add(e.getKey() + " = " + e.getValue());
        Path out = Paths.get("build/look-prints/" + LookPrint.version() + ".txt");
        Files.createDirectories(out.getParent());
        Files.write(out, lines, StandardCharsets.UTF_8);

        Map<String, String> kept = kept(LookPrint.version());
        String none = "no fingerprints kept for " + LookPrint.version() + " yet: add those taken here, " + out.toAbsolutePath();
        // in CI every JavaFX version it runs on is compared; a new one is added by a person, from a run on their own system
        if (System.getenv("CI") != null) assertFalse(none, kept.isEmpty());
        Assume.assumeFalse(none, kept.isEmpty());
        assertEquals("the samples' fingerprints on " + LookPrint.version() + " (taken here: " + out.toAbsolutePath() + ")", kept, now);
    }

    /** The fingerprints kept for the JavaFX [version], by component id, in the catalog's order. */
    private static Map<String, String> kept(String version) throws Exception {
        Map<String, String> m = new LinkedHashMap<>();
        try (InputStream in = LookPrintsTest.class.getResourceAsStream(KEPT)) {
            if (in == null) return m;
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line; (line = r.readLine()) != null; ) {
                int eq = line.indexOf(" = ");
                if (line.startsWith("#") || eq < 0) continue;
                String print = line.substring(eq + 3).trim();
                if (LookPrint.versionOf(print).equals(version)) m.put(line.substring(0, eq).trim(), print);
            }
        }
        return m;
    }
}
