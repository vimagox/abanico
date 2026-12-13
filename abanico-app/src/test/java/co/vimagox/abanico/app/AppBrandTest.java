package co.vimagox.abanico.app;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.check.Picture;
import javafx.scene.Node;
import javafx.scene.layout.HBox;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class AppBrandTest extends FxTest {
    static final String KEY = "abanico-app-brand-test";

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Before
    public void fresh() {
        new State(KEY).clear();
    }

    @After
    public void forget() throws Exception {
        fx(() -> stage.hide());
        new State(KEY).clear();
    }

    /** A PNG [w] by [h] of one colour, written to the temporary folder. */
    private Path png(String name, int w, int h, Color colour) throws Exception {
        Path file = tmp.getRoot().toPath().resolve(name);
        Picture p = fx(() -> Picture.of(new Rectangle(w, h, colour).snapshot(null, null)));
        p.write(file);
        return file;
    }

    private AbanicoWindow show(Abanico a) throws Exception {
        return fx(() -> {
            AbanicoWindow w = a.title("Acme components").stateKey(KEY).console(false).catalog(Catalog::new)
                    .add(new AbanicoWindowTest.Set()).window();
            stage.setScene(new Scene(w, 1100, 700));
            stage.show();
            w.applyCss();
            w.layout();
            return w;
        });
    }

    /** The pictures in [n] (a button's graphic is also a child of its skin: each counted once). */
    private static List<ImageView> images(Node n) {
        java.util.Set<ImageView> found = new java.util.LinkedHashSet<>();
        collect(n, found);
        return new ArrayList<>(found);
    }

    private static void collect(Node n, java.util.Set<ImageView> into) {
        if (n instanceof ImageView) into.add((ImageView) n);
        if (n instanceof Labeled && ((Labeled) n).getGraphic() != null) collect(((Labeled) n).getGraphic(), into);
        if (n instanceof Parent) for (Node c : ((Parent) n).getChildrenUnmodifiable()) collect(c, into);
    }

    private static Node home(AbanicoWindow w) {
        return w.lookup(".abanico-home");
    }

    @Test
    public void theAppsLogo_isWhereAbanicosWas_andAbanicoIsSaidQuietly() throws Exception {
        Path logo = png("acme.png", 200, 52, Color.TEAL);
        AbanicoWindow w = show(Abanico.create().brand("Acme", logo.toString()));
        Button homeButton = fx(() -> (Button) w.sidebar().lookup(".abanico-home-button"));
        List<ImageView> inSidebar = images(homeButton);
        assertEquals(1, inSidebar.size());
        // shown as it is, at the sidebar's height, its proportions kept
        assertEquals(26, inSidebar.get(0).getFitHeight(), 0.01);
        assertEquals(100, inSidebar.get(0).getBoundsInLocal().getWidth(), 1);
        assertEquals("Acme, home", homeButton.getAccessibleText());
        assertNull("no Abanico logo in the sidebar", homeButton.lookup(".abanico-logo"));

        Node page = fx(() -> home(w));
        assertEquals(1, images(page).size());
        assertEquals(44, images(page).get(0).getFitHeight(), 0.01);
        // at the left of the page, as Abanico's logo is
        ImageView big = images(page).get(0);
        double left = fx(() -> big.localToScene(big.getBoundsInLocal()).getMinX() - page.localToScene(page.getBoundsInLocal()).getMinX());
        assertTrue("the logo is at the left: " + left, left < 60);
        assertNull(page.lookup(".abanico-logo"));
        // Abanico's line on every page, under the sidebar's tree, at the right
        Node built = fx(() -> w.sidebar().lookup(".abanico-built-with"));
        assertNotNull(built);
        assertEquals(javafx.geometry.Pos.CENTER_RIGHT, ((HBox) built).getAlignment());
        assertNotNull("Built with Abanico", built);
        assertEquals("the words, then the fan", 2, (int) fx(() -> ((javafx.scene.Parent) built).getChildrenUnmodifiable().size()));
        assertTrue(fx(() -> ((Label) built.lookup(".abanico-muted")).getText()).contains("Abanico"));
    }

    @Test
    public void withoutABrand_AbanicosLogoStays_andNoBuiltWithLine() throws Exception {
        AbanicoWindow w = show(Abanico.create());
        assertNotNull(fx(() -> w.sidebar().lookup(".abanico-logo")));
        assertNull(fx(() -> w.lookup(".abanico-built-with")));
    }

    @Test
    public void aDarkLogo_showsInTheDarkApp_only() throws Exception {
        Path light = png("light.png", 100, 52, Color.BLACK), dark = png("dark.png", 100, 52, Color.WHITE);
        AbanicoWindow w = show(Abanico.create().brand("Acme", light.toString(), dark.toUri().toString()));
        Node l = fx(() -> w.sidebar().lookup(".abanico-brand-light")), d = fx(() -> w.sidebar().lookup(".abanico-brand-dark"));
        assertTrue(l.isVisible());
        assertFalse(d.isVisible());
        fx(() -> {
            w.darkProperty().set(true);
            w.applyCss();
        });
        assertFalse(l.isVisible());
        assertTrue(d.isVisible());
        fx(() -> w.darkProperty().set(false));
    }

    @Test
    public void noLogo_orOneThatCannotBeRead_showsTheName() throws Exception {
        Path broken = tmp.newFile("broken.png").toPath();
        Files.write(broken, "not a picture".getBytes("UTF-8"));
        for (Abanico a : new Abanico[] {Abanico.create().brand("Acme", null), Abanico.create().brand("Acme", broken.toString())}) {
            AbanicoWindow w = show(a);
            Label name = fx(() -> (Label) w.sidebar().lookup(".abanico-brand-name"));
            assertEquals("Acme", name.getText());
            fx(() -> stage.hide());
        }
    }

    @Test
    public void anSvgOrAMissingFile_isRefused_withWhy() {
        try {
            Abanico.create().brand("Acme", "/acme/logo.svg");
            fail("an SVG");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("PNG"));
        }
        try {
            Abanico.create().brand("Acme", tmp.getRoot() + "/nowhere.png");
            fail("a missing file");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("No logo"));
        }
        try {
            Abanico.create().brand(" ", null);
            fail("no name");
        } catch (IllegalArgumentException expected) {
            // a brand needs a name
        }
    }

    @Test
    public void anAppStylesheet_setsTheAccentAndTheFaces_butNotTheVariants() throws Exception {
        AbanicoWindow w = show(Abanico.create().appStylesheet("/co/vimagox/abanico/app/app-look.css"));
        Button theme = fx(() -> {
            for (Node n : w.sidebar().lookupAll(".abanico-link")) if ("Dark".equals(((Button) n).getText())) return (Button) n;
            return null;
        });
        assertEquals(Color.web("#00AA00"), theme.getTextFill());
        assertEquals("Monospaced", theme.getFont().getFamily());
        fx(() -> w.open("Controls/Text/Label"));
        Label variant = fx(() -> {
            Label l = (Label) w.cards().get(0).component();
            l.applyCss();
            return l;
        });
        assertFalse("the variants keep their own face", "Monospaced".equals(variant.getFont().getFamily()));
    }
}
