package co.vimagox.abanico.samples;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import co.vimagox.abanico.VariantSpec;
import co.vimagox.abanico.app.Abanico;
import co.vimagox.abanico.app.AbanicoWindow;
import co.vimagox.abanico.app.VariantStage;
import co.vimagox.abanico.app.plugins.Direction;
import co.vimagox.abanico.app.plugins.Outlines;
import co.vimagox.abanico.app.plugins.TextSize;
import co.vimagox.abanico.app.plugins.Themes;
import javafx.scene.Scene;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;
import org.junit.BeforeClass;
import org.junit.Test;
import org.testfx.api.FxToolkit;
import org.testfx.util.WaitForAsyncUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static org.junit.Assert.assertEquals;

/** Every sample variant builds (but the one that is meant to fail), and the window is saved as pictures in build/screenshots. */
public class SamplesTest {
    private static Stage stage;

    @BeforeClass
    public static void toolkit() throws Exception {
        stage = FxToolkit.registerPrimaryStage();
    }

    @Test
    public void everyVariantBuilds_butTheBrokenOne() throws Exception {
        List<String> failed = WaitForAsyncUtils.asyncFx(() -> {
            List<String> out = new ArrayList<>();
            for (ComponentSpec c : Catalog.discover().components()) {
                for (VariantSpec v : c.variants()) {
                    try {
                        v.create();
                    } catch (RuntimeException e) {
                        out.add(v.id());
                    }
                }
            }
            return out;
        }).get(20, TimeUnit.SECONDS);
        assertEquals(java.util.Collections.singletonList("Samples/Status/ProgressBar/Broken"), failed);
    }

    @Test
    public void screenshots() throws Exception {
        File dir = new File("build/screenshots");
        dir.mkdirs();
        forget();
        shot(dir, "home", null, w -> { });
        shot(dir, "badge-list", "Samples/Status/Badge", w -> { });
        shot(dir, "badge-fan-source", "Samples/Status/Badge", w -> {
            w.fanLayoutProperty().set(true);
            w.sourceShownProperty().set(true);
        });
        shot(dir, "progress-dark", "Samples/Status/ProgressBar", w -> w.darkProperty().set(true));
        // inputs and outputs: a changed input, and outputs put out
        shot(dir, "slider-inputs-outputs", "Samples/Input/Slider", w -> {
            VariantStage volume = w.stages().get(1);
            volume.context().input("Value").setValue(8);
            volume.context().input("Value").setValue(9);
        });
        shot(dir, "button-fan-dark", "Samples/Input/Button", w -> {
            w.darkProperty().set(true);
            w.fanLayoutProperty().set(true);
            ((javafx.scene.control.Button) w.stages().get(0).node()).fire();
        });
        // the plugins: a theme, right to left, larger text, outlines
        shot(dir, "badge-plugins", "Samples/Status/Badge", w -> {
            w.plugin(Themes.class).theme("Dark");
            w.plugin(Direction.class).rightToLeft(true);
            w.plugin(TextSize.class).size("150%");
            w.plugin(Outlines.class).on(true);
            w.refreshPlugins();
        });
        forget();
    }

    /** Forgets what the windows of this test remembered (the plugins' choices too), so each run starts the same. */
    private static void forget() throws Exception {
        java.util.prefs.Preferences node = java.util.prefs.Preferences.userRoot().node("co/vimagox/abanico/abanico-samples-test");
        node.removeNode();
        java.util.prefs.Preferences.userRoot().flush();
    }

    private static void shot(File dir, String name, String component, Consumer<AbanicoWindow> setUp) throws Exception {
        WaitForAsyncUtils.asyncFx(() -> {
            AbanicoWindow w = Abanico.create().title("Abanico samples").stateKey("abanico-samples-test").console(false)
                    .stylesheet("/co/vimagox/abanico/samples/samples.css")
                    .theme("Dark", "/co/vimagox/abanico/samples/samples-dark.css")
                    .sourceRoot("src/main/java").window();
            stage.setScene(new Scene(w, 1280, 820));
            stage.show();
            w.fanLayoutProperty().set(false);
            w.sourceShownProperty().set(false);
            w.darkProperty().set(false);
            if (component == null) w.home(); else w.open(component);
            setUp.accept(w);
        }).get(20, TimeUnit.SECONDS);
        WaitForAsyncUtils.waitForFxEvents();
        Thread.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
        WritableImage image = WaitForAsyncUtils.asyncFx(() -> stage.getScene().snapshot(null)).get(20, TimeUnit.SECONDS);
        write(image, new File(dir, name + ".png"));
    }

    private static void write(WritableImage image, File file) throws Exception {
        int w = (int) image.getWidth(), h = (int) image.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        PixelReader r = image.getPixelReader();
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) out.setRGB(x, y, r.getArgb(x, y));
        ImageIO.write(out, "png", file);
    }
}
