package co.vimagox.abanico.app;

import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class BrandTest extends FxTest {

    private static WritableImage shot(Node n) {
        SnapshotParameters p = new SnapshotParameters();
        p.setFill(Color.TRANSPARENT);
        return n.snapshot(p, null);
    }

    @Test
    public void theMark_isAsTallAsAsked_hasFourBlades_andThePinIsCutOut() throws Exception {
        fx(() -> {
            Node mark = Brand.mark(104);
            assertEquals(104, mark.getLayoutBounds().getHeight(), 0.5);
            assertEquals(112, mark.getLayoutBounds().getWidth(), 0.5);
            WritableImage img = shot(mark);
            // the pin: (60, 91) in the SVG, (56, 77) once its viewBox (4 14) is at 0, 0
            double ox = mark.getLayoutBounds().getMinX(), oy = mark.getLayoutBounds().getMinY();
            Color pin = img.getPixelReader().getColor((int) Math.round(56 - ox), (int) Math.round(77 - oy));
            assertTrue("the pin is see-through: " + pin, pin.getOpacity() < 0.2);
            // just above the pin, the Orange or Pink blades
            Color blade = img.getPixelReader().getColor((int) Math.round(56 - ox), (int) Math.round(60 - oy));
            assertTrue("a blade above the pin: " + blade, blade.getOpacity() > 0.9);
        });
    }

    @Test
    public void theLogo_keepsTheSvgsProportions() throws Exception {
        fx(() -> {
            Node logo = Brand.logo(97.9, false);
            double w = logo.getLayoutBounds().getWidth(), h = logo.getLayoutBounds().getHeight();
            assertEquals(97.9, h, 0.5);
            assertEquals(385.9, w, 0.5);
        });
    }

    @Test
    public void windowIcons_areSquareFrom16To256() throws Exception {
        List<Image> icons = fx(Brand::windowIcons);
        assertEquals(7, icons.size());
        assertEquals(16, icons.get(0).getWidth(), 1);
        assertEquals(256, icons.get(icons.size() - 1).getWidth(), 1);
        for (Image i : icons) assertEquals(i.getWidth(), i.getHeight(), 1);
        // the corner is outside the rounded square: see-through
        assertTrue(icons.get(icons.size() - 1).getPixelReader().getColor(1, 1).getOpacity() < 0.2);
    }
}
