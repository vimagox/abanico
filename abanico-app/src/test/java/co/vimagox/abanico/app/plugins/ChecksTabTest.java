package co.vimagox.abanico.app.plugins;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.VariantSpec;
import co.vimagox.abanico.app.Abanico;
import co.vimagox.abanico.app.AbanicoWindow;
import co.vimagox.abanico.app.VariantStage;
import co.vimagox.abanico.check.Approvals;
import co.vimagox.abanico.check.VariantCheck;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.testfx.api.FxToolkit;
import org.testfx.util.WaitForAsyncUtils;

import java.util.Arrays;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** The Checks tab: a picture the checks made waits for approval, is approved, and shows when it changes; the rules broken are listed. */
public class ChecksTabTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    static double width = 40;

    static <T> T fx(Callable<T> work) throws Exception {
        T t = WaitForAsyncUtils.asyncFx(work).get(20, TimeUnit.SECONDS);
        WaitForAsyncUtils.waitForFxEvents();
        return t;
    }

    @Test
    public void anotherLibrarysVariant_hasNoPictureToApprove_here() throws Exception {
        Stage stage = FxToolkit.registerPrimaryStage();
        String approved = tmp.newFolder("approved-kit").getPath(), received = tmp.newFolder("received-kit").getPath();
        Catalog catalog = new Catalog().addLibrary(new co.vimagox.abanico.VariantSet() {
            @Override
            public void describe(Catalog c) {
                c.component("Shapes", "Dot").variant("Plum", () -> new Rectangle(10, 10, Color.web("#9B2C8F")));
            }

            @Override
            public String library() {
                return "Kit";
            }
        });
        AbanicoWindow w = fx(() -> {
            AbanicoWindow win = Abanico.create().stateKey("abanico-checks-tab-test").console(false).catalog(() -> catalog)
                    .checks(approved, received).window();
            stage.setScene(new Scene(win, 1000, 700));
            stage.show();
            win.open("Kit/Shapes/Dot");
            return win;
        });
        Checks checks = w.plugin(Checks.class);
        Checks.Panel panel = fx(() -> (Checks.Panel) checks.panel(w.stages().get(0)));
        assertTrue(panel.statusText(), panel.statusText().startsWith("A variant of the library Kit"));
        assertFalse(panel.approveButton().isVisible());
        assertTrue(panel.pictureTitles().isEmpty());
        fx(() -> {
            java.util.prefs.Preferences.userRoot().node("co/vimagox/abanico/abanico-checks-tab-test").removeNode();
            stage.hide();
            return null;
        });
    }

    @Test
    public void approveAReceivedPicture_thenSeeItChange() throws Exception {
        Stage stage = FxToolkit.registerPrimaryStage();
        String approved = tmp.newFolder("approved").getPath(), received = tmp.newFolder("received").getPath();
        Catalog catalog = new Catalog();
        VariantSpec box = catalog.component("Shapes", "Box").variant("Purple", () -> new Rectangle(width, 20, Color.web("#9B2C8F")));
        catalog.component("Shapes", "Box").variant("Icon button", () -> {
            Button b = new Button();
            b.setGraphic(new Rectangle(8, 8));
            return b;
        });
        AbanicoWindow w = fx(() -> {
            AbanicoWindow win = Abanico.create().stateKey("abanico-checks-tab-test").console(false).catalog(() -> catalog)
                    .checks(approved, received).window();
            stage.setScene(new Scene(win, 1000, 700));
            stage.show();
            win.open("Shapes/Box");
            return win;
        });
        Checks checks = w.plugin(Checks.class);
        Approvals approvals = checks.approvals();
        VariantStage purple = w.stages().get(0);
        Checks.Panel panel = fx(() -> (Checks.Panel) checks.panel(purple));
        assertTrue(panel.statusText(), panel.statusText().startsWith("No picture"));

        VariantCheck.Options options = new VariantCheck.Options().approvals(approvals).width(200);
        fx(() -> VariantCheck.run(box, options));
        fx(() -> {
            panel.refresh();
            return null;
        });
        assertTrue(panel.statusText(), panel.statusText().startsWith("Not approved"));
        assertTrue(panel.approveButton().isVisible());
        assertEquals(Arrays.asList("Received"), panel.pictureTitles());

        fx(() -> {
            panel.approveButton().fire();
            return null;
        });
        assertTrue(panel.statusText(), panel.statusText().startsWith("Approved by " + Approvals.approver()));
        assertFalse(panel.approveButton().isVisible());
        assertEquals(Arrays.asList("Approved", "Received"), panel.pictureTitles());

        width = 80;
        fx(() -> VariantCheck.run(box, options));
        fx(() -> {
            panel.refresh();
            return null;
        });
        assertTrue(panel.statusText(), panel.statusText().startsWith("Changed since"));
        assertEquals(Arrays.asList("Approved", "Received", "What differs"), panel.pictureTitles());

        Checks.Panel icon = fx(() -> (Checks.Panel) checks.panel(w.stages().get(1)));
        assertTrue(icon.lookupAll(".abanico-check-error").size() >= 1);
        fx(() -> {
            java.util.prefs.Preferences.userRoot().node("co/vimagox/abanico/abanico-checks-tab-test").removeNode();
            stage.hide();
            return null;
        });
    }
}
