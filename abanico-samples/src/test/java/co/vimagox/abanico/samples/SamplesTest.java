package co.vimagox.abanico.samples;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import co.vimagox.abanico.VariantSpec;
import co.vimagox.abanico.app.Abanico;
import co.vimagox.abanico.app.AbanicoWindow;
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
        // name, component (none: home), fan, source, dark
        Object[][] pages = {{"home", null, false, false, false}, {"badge-list", "Samples/Status/Badge", false, false, false},
                {"badge-fan-source", "Samples/Status/Badge", true, true, false}, {"progress-dark", "Samples/Status/ProgressBar", false, false, true}};
        for (Object[] page : pages) {
            WaitForAsyncUtils.asyncFx(() -> {
                AbanicoWindow w = Abanico.create().title("Abanico samples").stateKey("abanico-samples-test").console(false)
                        .stylesheet("/co/vimagox/abanico/samples/samples.css").sourceRoot("src/main/java").window();
                stage.setScene(new Scene(w, 1280, 820));
                stage.show();
                if (page[1] == null) w.home(); else w.open((String) page[1]);
                setToggles(w, (Boolean) page[2], (Boolean) page[3], (Boolean) page[4]);
            }).get(20, TimeUnit.SECONDS);
            WaitForAsyncUtils.waitForFxEvents();
            Thread.sleep(300);
            WritableImage image = WaitForAsyncUtils.asyncFx(() -> stage.getScene().snapshot(null)).get(20, TimeUnit.SECONDS);
            write(image, new File(dir, page[0] + ".png"));
        }
    }

    private static void setToggles(AbanicoWindow w, boolean fan, boolean source, boolean dark) {
        w.fanLayoutProperty().set(fan);
        w.sourceShownProperty().set(source);
        w.darkProperty().set(dark);
    }

    private static void write(WritableImage image, File file) throws Exception {
        int w = (int) image.getWidth(), h = (int) image.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        PixelReader r = image.getPixelReader();
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) out.setRGB(x, y, r.getArgb(x, y));
        ImageIO.write(out, "png", file);
    }
}
