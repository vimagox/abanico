package co.vimagox.abanico.samples;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import co.vimagox.abanico.VariantSpec;
import co.vimagox.abanico.app.Abanico;
import co.vimagox.abanico.app.AbanicoWindow;
import co.vimagox.abanico.app.VariantStage;
import co.vimagox.abanico.check.Approvals;
import co.vimagox.abanico.check.VariantCheck;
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
        shot(dir, "badge-one-at-a-time", "Samples/Status/Badge", w -> {
            w.oneAtATimeProperty().set(true);
            // the page's scroll pane holds the cards once it is skinned
            w.applyCss();
            w.layout();
            ((javafx.scene.control.ToggleButton) w.lookupAll(".abanico-card-fold").toArray()[2]).setSelected(true);
        });
        // the Console, with the lines of the variant that fails to build under its name
        shot(dir, "progress-console", "Samples/Status/ProgressBar", w -> {
            w.consoleShownProperty().set(true);
            w.applyCss();
            w.layout();
            // scroll to the broken variant's lines and click its name, as a person would
            @SuppressWarnings("unchecked")
            javafx.scene.control.ListView<Object> list = (javafx.scene.control.ListView<Object>) w.lookup(".abanico-console-list");
            for (int i = 0; i < list.getItems().size(); i++) {
                if (list.getItems().get(i).toString().startsWith("[ProgressBar › Broken]")) {
                    list.scrollTo(i);
                    break;
                }
            }
            w.layout();
            for (javafx.scene.Node n : w.lookupAll(".abanico-console-tag")) {
                if (n.isVisible() && ((javafx.scene.control.Button) n).getText().equals("ProgressBar › Broken")) {
                    ((javafx.scene.control.Button) n).fire();
                    break;
                }
            }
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
        // the Checks tab: pictures the checks made, one approved, one changed, the others waiting
        forget();
        System.setProperty("abanico.approver", "Ada");
        java.nio.file.Path approved = java.nio.file.Files.createTempDirectory("abanico-approved");
        java.nio.file.Path received = java.nio.file.Files.createTempDirectory("abanico-received");
        Approvals approvals = new Approvals(approved, received);
        WaitForAsyncUtils.asyncFx(() -> {
            VariantCheck.Options o = new VariantCheck.Options().approvals(approvals)
                    .stylesheets(java.util.Collections.singletonList(SamplesTest.class.getResource("/co/vimagox/abanico/samples/samples.css").toExternalForm()));
            for (VariantSpec v : Catalog.discover().find("Samples/Status/Badge").variants()) VariantCheck.run(v, o);
            return null;
        }).get(20, TimeUnit.SECONDS);
        ComponentSpec badge = WaitForAsyncUtils.asyncFx(() -> Catalog.discover().find("Samples/Status/Badge")).get(20, TimeUnit.SECONDS);
        approvals.approve(badge.variant("Tones"), "Ada");
        approvals.approve(badge.variant("On a button"), "Ada");
        // as if the button had changed since: its approved picture is another's
        java.nio.file.Files.copy(approvals.receivedPicture(badge.variant("Tones")), approvals.approvedPicture(badge.variant("On a button")),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        shot(dir, "badge-checks", "Samples/Status/Badge", w -> w.openTab("Checks"), approved.toString(), received.toString());
        // accepting, in a temporary file: the badge accepted, then the view of what is left
        java.nio.file.Path acceptances = java.nio.file.Files.createTempDirectory("abanico-accepted");
        // the progress bar with a look that is not its own now: changed since accepted
        java.nio.file.Files.write(acceptances.resolve("accepted.txt"), java.util.Arrays.asList(
                "Samples/Status/Badge = Ada, 2026-12-13T10:00:00Z",
                "Samples/Status/ProgressBar = Ada, 2026-12-13T10:00:00Z, " + co.vimagox.abanico.check.LookPrint.version() + ":0000000000000000"),
                java.nio.charset.StandardCharsets.UTF_8);
        acceptedFile = acceptances.resolve("accepted.txt").toString();
        shot(dir, "badge-accepted", "Samples/Status/Badge", w -> { });
        shot(dir, "progress-changed-since-accepted", "Samples/Status/ProgressBar", w -> { });
        // Compare: the first badge in each condition, side by side
        // (the page's content is in the scene from the next pulse on)
        shot(dir, "badge-compare", "Samples/Status/Badge", w -> javafx.application.Platform.runLater(() -> {
            for (javafx.scene.Node n : w.lookupAll(".abanico-tabs .toggle-button")) {
                if (((javafx.scene.control.ToggleButton) n).getText().startsWith("Compare")) {
                    ((javafx.scene.control.ToggleButton) n).fire();
                    break;
                }
            }
        }));
        shot(dir, "slider-not-yet-accepted", "Samples/Input/Slider", w -> {
            javafx.scene.control.MenuButton view = (javafx.scene.control.MenuButton) w.lookup(".abanico-accept-view");
            view.getItems().get(1).fire();
        });
        acceptedFile = null;
        try (java.util.stream.Stream<java.nio.file.Path> files = java.nio.file.Files.walk(acceptances)) {
            files.sorted(java.util.Comparator.reverseOrder()).map(java.nio.file.Path::toFile).forEach(File::delete);
        }
        java.nio.file.Files.copy(approvals.diffPicture(badge.variant("On a button")), new File(dir, "badge-checks-diff.png").toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        forget();
        System.clearProperty("abanico.approver");
        for (java.nio.file.Path root : new java.nio.file.Path[] {approved, received}) {
            try (java.util.stream.Stream<java.nio.file.Path> files = java.nio.file.Files.walk(root)) {
                files.sorted(java.util.Comparator.reverseOrder()).map(java.nio.file.Path::toFile).forEach(File::delete);
            }
        }
    }

    /** Forgets what the windows of this test remembered (the plugins' choices too), so each run starts the same. */
    private static void forget() throws Exception {
        java.util.prefs.Preferences node = java.util.prefs.Preferences.userRoot().node("co/vimagox/abanico/abanico-samples-test");
        node.removeNode();
        java.util.prefs.Preferences.userRoot().flush();
    }

    /** Where the window keeps acceptances, or {@code null} for none. */
    private static String acceptedFile;

    private static void shot(File dir, String name, String component, Consumer<AbanicoWindow> setUp) throws Exception {
        shot(dir, name, component, setUp, "build/no-approvals", "build/no-received");
    }

    private static void shot(File dir, String name, String component, Consumer<AbanicoWindow> setUp, String approved, String received)
            throws Exception {
        // each picture starts from nothing remembered: no folds, no scroll
        java.util.prefs.Preferences.userRoot().node("co/vimagox/abanico/abanico-samples-test").clear();
        WaitForAsyncUtils.asyncFx(() -> {
            Abanico a = Abanico.create().title("Abanico samples").stateKey("abanico-samples-test")
                    .stylesheet("/co/vimagox/abanico/samples/samples.css")
                    .theme("Dark", "/co/vimagox/abanico/samples/samples-dark.css")
                    .checks(approved, received)
                    .sourceRoot("src/main/java");
            if (acceptedFile != null) a.accepted(acceptedFile);
            AbanicoWindow w = a.window();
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
