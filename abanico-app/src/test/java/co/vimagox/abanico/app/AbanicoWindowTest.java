package co.vimagox.abanico.app;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import co.vimagox.abanico.VariantSet;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TreeItem;
import javafx.scene.layout.Background;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class AbanicoWindowTest extends FxTest {
    static final String KEY = "abanico-window-test";

    public static final class Set implements VariantSet {
        @Override
        public void describe(Catalog catalog) {
            ComponentSpec b = catalog.component("Controls", "Buttons", "Button").description("A button.");
            b.variant("Default", () -> new Button("Save"));
            b.variant("Disabled", () -> {
                Button x = new Button("Save");
                x.setDisable(true);
                return x;
            }).description("Cannot run now.");
            b.variant("Default button", () -> {
                Button x = new Button("Save");
                x.setDefaultButton(true);
                return x;
            });
            catalog.component("Controls", "Text", "Label").variant("Plain", () -> new Label("Hello"));
            catalog.component("Charts", "Gauge").variant("Broken", () -> {
                throw new IllegalStateException("no gauge today");
            });
        }
    }

    private AbanicoWindow window;

    private AbanicoWindow show() throws Exception {
        return fx(() -> {
            AbanicoWindow w = Abanico.create().title("Test").stateKey(KEY).console(false)
                    .catalog(Catalog::new).add(new Set())
                    .stylesheet("/co/vimagox/abanico/app/red-buttons.css")
                    .window();
            stage.setScene(new Scene(w, 1100, 700));
            stage.show();
            return w;
        });
    }

    @Before
    public void fresh() {
        new State(KEY).clear();
    }

    @After
    public void forget() throws Exception {
        fx(() -> stage.hide());
        new State(KEY).clear();
    }

    @Test
    public void opensOnTheHomePage_withTheTreeOfEveryComponent() throws Exception {
        window = show();
        assertNull(window.current());
        TreeItem<Object> root = window.sidebar().tree().getRoot();
        // Charts, Controls
        assertEquals(2, root.getChildren().size());
        assertEquals("Charts", root.getChildren().get(0).getValue());
        assertEquals("Controls", root.getChildren().get(1).getValue());
    }

    @Test
    public void openingAComponent_showsACardPerVariant_andSelectsItInTheTree() throws Exception {
        window = show();
        fx(() -> window.open("Controls/Buttons/Button"));
        List<VariantCard> cards = fx(window::cards);
        assertEquals(3, cards.size());
        assertEquals("Default", cards.get(0).variant().title());
        assertTrue(cards.get(1).component() instanceof Button);
        Object chosen = fx(() -> window.sidebar().tree().getSelectionModel().getSelectedItem().getValue());
        assertEquals("Controls/Buttons/Button", ((ComponentSpec) chosen).id());
        assertEquals("Controls/Buttons/Button", window.current());
    }

    @Test
    public void aVariantThatThrows_showsWhatItThrew() throws Exception {
        window = show();
        fx(() -> window.open("Charts/Gauge"));
        VariantCard card = fx(() -> window.cards().get(0));
        assertNull(card.component());
        assertNotNull(card.failure());
        assertEquals("no gauge today", card.failure().getMessage());
        assertNotNull(card.stage().lookup(".abanico-failure"));
    }

    @Test
    public void theComponentsStyleSheet_reachesTheVariants_andNeverTheApp() throws Exception {
        window = show();
        fx(() -> window.open("Controls/Buttons/Button"));
        Paint variant = fx(() -> {
            Button b = (Button) window.cards().get(0).component();
            b.applyCss();
            return firstFill(b);
        });
        assertEquals(Color.RED, variant);
        Paint app = fx(() -> {
            Button home = (Button) window.sidebar().lookup(".abanico-home-button");
            home.applyCss();
            return firstFill(home);
        });
        assertFalse("the app's own buttons keep their look: " + app, Color.RED.equals(app));
        // and the stage is a root of its own, with the components' sheet only
        Node stageNode = fx(() -> window.cards().get(0).stage());
        assertTrue(stageNode.getStyleClass().contains("root"));
        assertEquals(1, ((Region) stageNode).getStylesheets().size());
    }

    private static Paint firstFill(Region r) {
        Background bg = r.getBackground();
        return bg == null || bg.getFills().isEmpty() ? null : bg.getFills().get(bg.getFills().size() - 1).getFill();
    }

    @Test
    public void searching_narrowsTheTree_andEnterOpensTheFirstFound() throws Exception {
        window = show();
        fx(() -> window.sidebar().search().setText("disab"));
        TreeItem<Object> root = fx(() -> window.sidebar().tree().getRoot());
        assertEquals("only Controls holds a match", 1, root.getChildren().size());
        assertTrue("groups open while searching", root.getChildren().get(0).isExpanded());
        fx(() -> window.sidebar().search().fireEvent(new javafx.event.ActionEvent()));
        assertEquals("Controls/Buttons/Button", window.current());
    }

    @Test
    public void theNextWindow_opensWhereTheLastOneWas_andRemembersTheToggles() throws Exception {
        window = show();
        fx(() -> {
            window.open("Controls/Text/Label");
            window.fanLayoutProperty().set(true);
            window.sourceShownProperty().set(true);
            window.save();
        });
        AbanicoWindow next = show();
        assertEquals("Controls/Text/Label", next.current());
        assertTrue(next.fanLayoutProperty().get());
        assertTrue(next.sourceShownProperty().get());
        assertEquals("Controls/Text/Label", next.state().recents().get(0));
    }

    @Test
    public void anIdNoLongerInTheCatalog_opensTheHomePage() throws Exception {
        new State(KEY).put("open", "Gone/Away");
        window = show();
        assertNull(window.current());
        fx(() -> window.open("Nope"));
        assertNull(window.current());
    }

    @Test
    public void theSourceTab_showsTheSetsFile_whenGivenTheSourceFolder() throws Exception {
        Sources sources = new Sources(java.util.Collections.singletonList(java.nio.file.Paths.get("src/test/java").toAbsolutePath()));
        String text = sources.of(Set.class);
        assertNotNull(text);
        assertTrue(text.contains("class AbanicoWindowTest"));
        assertNull(new Sources(java.util.Collections.<java.nio.file.Path>emptyList()).of(Set.class));
    }

    @Test
    public void theToolbarIsOneRow_andTheSegmentsAsTallAsTheirButtons() throws Exception {
        window = show();
        // room for every tool in one row
        widest();
        fx(() -> window.open("Controls/Buttons/Button"));
        org.testfx.util.WaitForAsyncUtils.waitForFxEvents();
        double[] h = fx(() -> {
            window.applyCss();
            window.layout();
            Region segments = (Region) window.lookup(".abanico-segments");
            Region segment = (Region) window.lookup(".abanico-segment");
            Region tools = (Region) window.lookup(".abanico-plugin-tools");
            Region toggle = (Region) window.lookup(".abanico-toggle");
            return new double[]{segments.getHeight(), segment.getHeight() + segments.snappedTopInset() + segments.snappedBottomInset(),
                    tools.getHeight(), toggle.getHeight(), window.lookup(".abanico-page-scroll").getLayoutBounds().getWidth()};
        });
        assertEquals("the segments' pill", h[1], h[0], 1);
        assertTrue("the plugins' tools in one row: " + h[2] + " against a tool of " + h[3] + ", in a page " + h[4] + " wide", h[2] < 2 * h[3]);
    }

    /** The widest page the headless screen (1280 wide) allows: the sidebar gives way. */
    private void widest() throws Exception {
        fx(() -> stage.setWidth(1280));
        org.testfx.util.WaitForAsyncUtils.waitForFxEvents();
        fx(() -> {
            for (javafx.scene.Node n : window.lookupAll(".abanico-split")) {
                javafx.scene.control.SplitPane split = (javafx.scene.control.SplitPane) n;
                if (split.getItems().size() == 2) split.setDividerPositions(0);
            }
        });
    }

    private ComponentView page() {
        return (ComponentView) window.lookup(".abanico-page-scroll");
    }

    private static boolean[] expanded(AbanicoWindow w) {
        List<VariantCard> cards = w.cards();
        boolean[] out = new boolean[cards.size()];
        for (int i = 0; i < out.length; i++) out[i] = cards.get(i).expandedProperty().get();
        return out;
    }

    @Test
    public void foldingEveryVariant_leavesTheirTitles_andTheNextWindowFoldsThemToo() throws Exception {
        window = show();
        fx(() -> window.open("Controls/Buttons/Button"));
        Button foldAll = fx(() -> (Button) window.lookup(".abanico-icon-button"));
        fx(foldAll::fire);
        assertFalse(expanded(window)[0] || expanded(window)[1]);
        settle();
        assertFalse("the variant is hidden, not gone", fx(() -> window.cards().get(0).stage().isVisible() && window.cards().get(0).stage().getScene() != null
                && window.cards().get(0).stage().getParent().isVisible()));
        assertNotNull(window.cards().get(0).component());
        fx(window::save);

        window = show();
        assertEquals("Controls/Buttons/Button", window.current());
        assertFalse(expanded(window)[0] || expanded(window)[1]);
        fx(() -> ((Button) window.lookup(".abanico-icon-button")).fire());
        assertTrue(expanded(window)[0] && expanded(window)[1]);
    }

    @Test
    public void oneAtATime_foldsTheOthers_andTheNextWindowOpensTheSameOne() throws Exception {
        window = show();
        fx(() -> window.open("Controls/Buttons/Button"));
        fx(() -> window.oneAtATimeProperty().set(true));
        assertTrue(expanded(window)[0]);
        assertFalse(expanded(window)[1]);
        fx(() -> window.cards().get(1).expandedProperty().set(true));
        assertFalse(expanded(window)[0]);
        assertTrue(expanded(window)[1]);
        // every card folded, then opened again: the one opened last comes back
        Button foldAll = fx(() -> (Button) window.lookup(".abanico-icon-button"));
        fx(foldAll::fire);
        assertFalse(expanded(window)[0] || expanded(window)[1]);
        fx(foldAll::fire);
        assertTrue(expanded(window)[1]);
        fx(window::save);

        window = show();
        assertTrue(window.oneAtATimeProperty().get());
        assertFalse(expanded(window)[0]);
        assertTrue(expanded(window)[1]);
    }

    @Test
    public void aLongPage_opensScrolledWhereItWasLeft() throws Exception {
        window = show();
        fx(() -> stage.setHeight(260));
        fx(() -> window.open("Controls/Buttons/Button"));
        fx(() -> page().setVvalue(1));
        double at = fx(() -> page().offset());
        assertTrue("the page scrolls: " + at, at > 0);
        fx(window::save);

        window = show();
        // the new scene is as tall as it was made; the stage is made short again
        fx(() -> stage.setHeight(700));
        fx(() -> stage.setHeight(260));
        assertEquals(at, fx(() -> page().offset()), 1);
    }

    /** Waits for the cards to finish folding. */
    private static void settle() throws Exception {
        Thread.sleep((long) VariantCard.FOLD_TIME.toMillis() + 200);
        org.testfx.util.WaitForAsyncUtils.waitForFxEvents();
    }

    private double titleY(int card) throws Exception {
        return fx(() -> window.cards().get(card).lookup(".abanico-card-title").localToScene(0, 0).getY());
    }

    @Test
    public void foldingACard_leavesItsTitleWhereItWas_inAListAndInAFan() throws Exception {
        window = show();
        fx(() -> window.open("Controls/Buttons/Button"));
        for (boolean fan : new boolean[]{false, true}) {
            fx(() -> window.fanLayoutProperty().set(fan));
            settle();
            double[] before = {titleY(0), titleY(1)};
            fx(() -> window.cards().get(1).expandedProperty().set(false));
            settle();
            assertEquals("fan " + fan, before[0], titleY(0), 0.5);
            assertEquals("fan " + fan, before[1], titleY(1), 0.5);
            fx(() -> window.cards().get(1).expandedProperty().set(true));
            settle();
            assertEquals("fan " + fan, before[1], titleY(1), 0.5);
        }
    }

    @Test
    public void aFoldedCardInAFan_isOnlyItsTitle_andTheCardUnderItMovesUp() throws Exception {
        window = show();
        widest();
        fx(() -> window.open("Controls/Buttons/Button"));
        fx(() -> window.fanLayoutProperty().set(true));
        settle();
        fx(() -> window.cards().get(0).expandedProperty().set(false));
        settle();
        double[] c = fx(() -> {
            VariantCard folded = window.cards().get(0);
            VariantCard open = window.cards().get(1);
            return new double[]{folded.getLayoutY(), open.getLayoutY(), folded.getHeight(), folded.prefHeight(folded.getWidth()),
                    open.getHeight()};
        });
        assertEquals("side by side", c[0], c[1], 0.5);
        assertEquals("the folded card's own height", c[3], c[2], 0.5);
        assertTrue("shorter than the open one: " + c[2] + " against " + c[4], c[2] < c[4]);
        // the columns stack on their own: the third card sits right under the folded first, not under the open second
        double third = fx(() -> window.cards().get(2).getLayoutY());
        assertEquals(c[0] + c[2] + 16, third, 0.5);
    }

    @Test
    public void inAFan_aCardHoldsAllItsBody_whenItsDescriptionWrapsToMoreLines() throws Exception {
        window = fx(() -> {
            AbanicoWindow w = Abanico.create().title("Test").stateKey(KEY).console(false).catalog(Catalog::new).add(catalog -> {
                ComponentSpec c = catalog.component("Panes", "Wide");
                c.variantWith("With inputs", ctx -> {
                    ctx.bool("Open", true);
                    ctx.bool("Motion", true);
                    javafx.scene.layout.Region r = new javafx.scene.layout.Region();
                    // wider than a card of the fan: the card gives it less
                    r.setPrefSize(520, 300);
                    return r;
                }).description("Press the toggle (or Tab to it and press Space): the list slides away without rewrapping and the page "
                        + "takes the room. Drag the panel's inner edge; Escape in the list shuts it.");
            }).window();
            stage.setScene(new Scene(w, 1100, 900));
            stage.show();
            return w;
        });
        fx(() -> window.open("Panes/Wide"));
        fx(() -> window.fanLayoutProperty().set(true));
        settle();
        double[] h = fx(() -> {
            Region body = (Region) window.cards().get(0).lookup(".abanico-card-description").getParent();
            Region drawer = (Region) body.getParent();
            return new double[]{body.prefHeight(drawer.getWidth()), drawer.getHeight()};
        });
        assertEquals("the card shows all its body, the Inputs' Reset included", h[0], h[1], 0.5);
    }

    @Test
    public void oneAtATime_holdsTheTitleClicked_whileTheOneAboveFolds() throws Exception {
        window = show();
        fx(() -> stage.setHeight(700));
        fx(() -> stage.setHeight(300));
        fx(() -> window.open("Controls/Buttons/Button"));
        fx(() -> window.oneAtATimeProperty().set(true));
        settle();
        fx(() -> page().setVvalue(1));
        double before = titleY(1);
        fx(() -> window.cards().get(1).expandedProperty().set(true));
        // halfway through, and at the end, the title has not moved
        Thread.sleep((long) VariantCard.FOLD_TIME.toMillis() / 2);
        assertEquals(before, titleY(1), 0.5);
        settle();
        assertFalse(expanded(window)[0]);
        assertEquals(before, titleY(1), 0.5);
    }

    @Test
    public void aLongComponentId_makesAKeyPreferencesTakes() {
        StringBuilder id = new StringBuilder();
        for (int i = 0; i < 20; i++) id.append("Folder").append(i).append('/');
        String key = State.key("folded", id.toString());
        assertTrue(key.length() <= java.util.prefs.Preferences.MAX_KEY_LENGTH);
        assertFalse(key.equals(State.key("folded", id + "x")));
    }
}
