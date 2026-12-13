package co.vimagox.abanico.app;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.VariantSet;
import javafx.scene.Scene;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class LiveStylesTest extends FxTest {
    static final String KEY = "abanico-live-styles-test";
    static volatile String sheet;

    public static final class Set implements VariantSet {
        @Override
        public void describe(Catalog catalog) {
            catalog.component("Live").variant("Box", () -> {
                Region box = new Region();
                box.getStyleClass().add("live");
                box.getStylesheets().add(sheet);
                return box;
            });
        }
    }

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @After
    public void forget() throws Exception {
        fx(() -> stage.hide());
        new State(KEY).clear();
    }

    private static Path write(Path file, String colour) throws Exception {
        Files.createDirectories(file.getParent());
        Files.write(file, (".live { -fx-background-color: " + colour + "; -fx-min-width: 20; -fx-min-height: 20; }").getBytes(StandardCharsets.UTF_8));
        return file;
    }

    private static Color fill(AbanicoWindow w) throws Exception {
        return fx(() -> {
            Region box = (Region) w.cards().get(0).stage().lookup(".live");
            box.applyCss();
            return (Color) box.getBackground().getFills().get(0).getFill();
        });
    }

    @Test
    public void aSavedSourceSheetIsShownWithoutABuild() throws Exception {
        Path module = tmp.getRoot().toPath();
        Path source = write(module.resolve("src/main/resources/x/live.css"), "red");
        Path built = write(module.resolve("build/resources/main/x/live.css"), "red");
        sheet = built.toUri().toString();
        AbanicoWindow w = fx(() -> {
            AbanicoWindow window = Abanico.create().title("Test").stateKey(KEY).console(false)
                    .catalog(Catalog::new).add(new Set()).window();
            stage.setScene(new Scene(window, 900, 600));
            stage.show();
            window.open("Live");
            return window;
        });
        assertEquals(Color.RED, fill(w));

        write(source, "blue");
        // a later stamp than the first, whatever the file system's resolution
        source.toFile().setLastModified(System.currentTimeMillis() + 5000);
        Color now = null;
        for (int i = 0; i < 40 && !Color.BLUE.equals(now); i++) {
            Thread.sleep(100);
            now = fill(w);
        }
        assertEquals(Color.BLUE, now);
        // the build's copy is left alone
        assertEquals(true, new String(Files.readAllBytes(built), StandardCharsets.UTF_8).contains("red"));
    }

    @Test
    public void findsTheSourceOfASheetInABuildJar() throws Exception {
        Path module = tmp.getRoot().toPath();
        Path source = write(module.resolve("src/main/resources/x/live.css"), "red");
        Path jar = module.resolve("build/libs/lib.jar");
        LiveStyles styles = new LiveStyles(null, Collections.<Path>emptyList(), true);
        assertEquals(source.toAbsolutePath(), styles.find("jar:" + jar.toUri() + "!/x/live.css"));
        assertNull(styles.find("jar:" + jar.toUri() + "!/x/none.css"));
        assertNull(styles.find("jar:file:/somewhere/repository/lib.jar!/x/live.css"));
    }
}
