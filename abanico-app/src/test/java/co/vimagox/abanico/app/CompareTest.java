package co.vimagox.abanico.app;

import co.vimagox.abanico.Catalog;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** Compare: the variant side by side in each condition, each made again in it. */
public class CompareTest extends FxTest {
    static final String KEY = "abanico-compare-test";
    private static final String DARK = CompareTest.class.getResource("/co/vimagox/abanico/app/red-buttons.css").toExternalForm();

    private AbanicoWindow window;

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
    public void showsTheVariantInEachCondition_madeAgainWithTheInputsNow() throws Exception {
        window = fx(() -> {
            AbanicoWindow w = Abanico.create().title("Test").stateKey(KEY).console(false).catalog(Catalog::new)
                    .add(new InputsOutputsPluginsTest.Set()).theme("Dark", DARK).window();
            stage.setScene(new Scene(w, 1100, 800));
            stage.show();
            return w;
        });
        fx(() -> window.open("Controls/Counter"));
        VariantCard live = window.cards().get(0);
        // not made until it is shown
        FlowPane tiles = fx(() -> (FlowPane) live.panel("Compare").lookup(".abanico-compare-tiles"));
        assertTrue(tiles.getChildren().isEmpty());

        fx(() -> tab(live, "Compare").fire());
        assertEquals(Arrays.asList("As it starts", "Dark", "200% text", "Right to left"), fx(() -> names(tiles)));
        // each a stage of its own, in its condition from the start
        assertTrue(fx(() -> stageOf(tiles, "Dark").getStylesheets().contains(DARK)));
        assertTrue(fx(() -> !stageOf(tiles, "As it starts").getStylesheets().contains(DARK)));
        assertTrue(fx(() -> stageOf(tiles, "200% text").getStyle().contains("-fx-font-size")));
        assertEquals(NodeOrientation.RIGHT_TO_LEFT, fx(() -> stageOf(tiles, "Right to left").getNodeOrientation()));
        assertEquals("Clicks", fx(() -> ((Label) stageOf(tiles, "Dark").lookup("#label")).getText()));

        // Again makes them with the inputs' values now
        fx(() -> ((TextField) live.panel("Inputs").lookup("#input-text")).setText("Taps"));
        fx(() -> again(live).fire());
        assertEquals("Taps", fx(() -> ((Label) stageOf(tiles, "Right to left").lookup("#label")).getText()));
    }

    private static Button tab(VariantCard card, String name) {
        for (Node n : card.lookupAll(".abanico-tabs .toggle-button")) {
            if (n instanceof javafx.scene.control.ToggleButton && ((javafx.scene.control.ToggleButton) n).getText().startsWith(name)) {
                javafx.scene.control.ToggleButton t = (javafx.scene.control.ToggleButton) n;
                Button b = new Button();
                b.setOnAction(e -> t.fire());
                return b;
            }
        }
        throw new AssertionError("no tab " + name);
    }

    private static Button again(VariantCard card) {
        for (Node n : card.panel("Compare").lookupAll(".abanico-link")) if (n instanceof Button && "Again".equals(((Button) n).getText())) return (Button) n;
        throw new AssertionError("no Again");
    }

    private static List<String> names(FlowPane tiles) {
        List<String> names = new ArrayList<>();
        for (Node t : tiles.getChildren()) names.add((String) t.getUserData());
        return names;
    }

    private static Region stageOf(FlowPane tiles, String name) {
        for (Node t : tiles.getChildren()) if (name.equals(t.getUserData())) return (StackPane) t.lookup(".abanico-compare-stage");
        throw new AssertionError("no tile " + name);
    }
}
