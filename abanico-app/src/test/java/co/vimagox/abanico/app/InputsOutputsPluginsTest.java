package co.vimagox.abanico.app;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import co.vimagox.abanico.VariantSet;
import co.vimagox.abanico.app.plugins.Backdrop;
import co.vimagox.abanico.app.plugins.Direction;
import co.vimagox.abanico.app.plugins.Inspect;
import co.vimagox.abanico.app.plugins.Outlines;
import co.vimagox.abanico.app.plugins.TextSize;
import co.vimagox.abanico.app.plugins.Themes;
import co.vimagox.abanico.app.plugins.Width;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class InputsOutputsPluginsTest extends FxTest {
    static final String KEY = "abanico-inputs-test";

    enum Size { SMALL, LARGE }

    /** A counter variant: a label that reads its inputs, and a button that puts out its clicks. */
    public static final class Set implements VariantSet {
        @Override
        public void describe(Catalog catalog) {
            ComponentSpec counter = catalog.component("Controls", "Counter");
            counter.variantWith("Live", ctx -> {
                Label label = new Label();
                label.setId("label");
                label.textProperty().bind(ctx.text("Text", "Clicks"));
                label.disableProperty().bind(ctx.bool("Disabled", false));
                ctx.choice("Size", Size.SMALL);
                Button button = new Button("+1");
                button.setId("plus");
                button.setOnAction(ctx.handler("action"));
                ctx.input("Button text", button.textProperty());
                return new HBox(8, label, button);
            });
            counter.variantWith("Read once", ctx -> new Label("x" + ctx.integer("Times", 2, 1, 5).get()));
            counter.variant("Plain", () -> new Label("No inputs"));
        }
    }

    /** A plugin of a user's own: a tool, a change to each stage, a panel. */
    static final class Mark implements Plugin {
        int applied;

        @Override
        public String name() {
            return "Mark";
        }

        @Override
        public Node toolbar(PluginHost host) {
            return Tool.toggle("Mark", false, on -> host.refresh());
        }

        @Override
        public void apply(VariantStage stage) {
            applied++;
            stage.style("mark", "-fx-border-color: lime");
        }

        @Override
        public Node panel(VariantStage stage) {
            return new Label("Marked " + stage.variant().title());
        }
    }

    private AbanicoWindow window;
    private Mark mark;

    private AbanicoWindow show() throws Exception {
        mark = new Mark();
        return fx(() -> {
            AbanicoWindow w = Abanico.create().title("Test").stateKey(KEY).console(false)
                    .catalog(Catalog::new).add(new Set())
                    .theme("Red", "/co/vimagox/abanico/app/red-buttons.css")
                    .plugin(mark)
                    .sourceRoot("src/test/java")
                    .window();
            stage.setScene(new Scene(w, 1100, 800));
            stage.show();
            w.open("Controls/Counter");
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

    private VariantCard card(int i) {
        return window.cards().get(i);
    }

    @Test
    public void aVariantWithInputs_opensWithThem_andTheirControlsChangeIt() throws Exception {
        window = show();
        VariantCard live = card(0);
        assertEquals(Arrays.asList("Inputs", "Outputs", "Source", "Checks", "Compare", "Inspect", "Mark"), live.tabNames());
        assertEquals("Inputs", live.selected());
        assertEquals(Arrays.asList("Source", "Checks", "Compare", "Inspect", "Mark"), card(2).tabNames());
        assertNull(card(2).selected());

        Label label = (Label) live.stage().lookup("#label");
        Node inputs = live.panel("Inputs");
        fx(() -> {
            ((TextField) inputs.lookup("#input-text")).setText("Taps");
            ((CheckBox) inputs.lookup("#input-disabled")).setSelected(true);
            @SuppressWarnings("unchecked")
            ChoiceBox<Object> size = (ChoiceBox<Object>) inputs.lookup("#input-size");
            size.setValue(Size.LARGE);
            ((TextField) inputs.lookup("#input-button-text")).setText("Add");
        });
        assertEquals("Taps", label.getText());
        assertTrue(label.isDisable());
        assertSame(Size.LARGE, live.context().input("Size").get());
        assertEquals("Add", ((Button) live.stage().lookup("#plus")).getText());

        fx(() -> live.context().reset());
        assertEquals("Clicks", label.getText());
        assertEquals("+1", ((Button) live.stage().lookup("#plus")).getText());
    }

    @Test
    public void outputsAreLogged_andCountedOnTheirTab() throws Exception {
        window = show();
        VariantCard live = card(0);
        fx(() -> {
            Button plus = (Button) live.stage().lookup("#plus");
            plus.fire();
            plus.fire();
        });
        assertEquals(2, live.context().outputs("action").size());
        assertEquals("ACTION", live.context().outputs().get(0).text());
        OutputsPane outputs = (OutputsPane) live.panel("Outputs");
        assertEquals(2, outputs.log().getItems().size());
        assertTrue(OutputsPane.line(live.context().outputs().get(1)).contains("action"));
        javafx.scene.control.ToggleButton tab = (javafx.scene.control.ToggleButton) live.lookupAll(".abanico-tab").stream()
                .filter(n -> "Outputs".equals(((javafx.scene.control.ToggleButton) n).getUserData())).findFirst().get();
        assertEquals("Outputs  2", tab.getText());
    }

    @Test
    public void rebuildMakesTheVariantAgain_withTheValuesItsInputsHave() throws Exception {
        window = show();
        VariantCard once = card(1);
        assertEquals("x2", ((Label) once.component()).getText());
        fx(() -> once.context().input("Times").setValue(4));
        assertEquals("x2", ((Label) once.component()).getText());
        fx(() -> once.view().rebuild());
        assertEquals("x4", ((Label) once.component()).getText());
        assertEquals(4, ((Number) once.context().input("Times").get()).intValue());
        assertEquals("Inputs", once.selected());
    }

    @Test
    public void theSourceToggle_opensEveryCardsSource_andGivesBackTheirFirstTab() throws Exception {
        window = show();
        fx(() -> window.sourceShownProperty().set(true));
        for (VariantCard c : window.cards()) assertEquals("Source", c.selected());
        assertNotNull(card(0).source());
        fx(() -> window.sourceShownProperty().set(false));
        assertEquals("Inputs", card(0).selected());
        assertNull(card(2).selected());
    }

    @Test
    public void theSourceTab_showsTheVariantsOwnCode_andTheWholeFileWhenAsked() throws Exception {
        window = show();
        fx(() -> window.sourceShownProperty().set(true));
        VariantCard plain = card(2);
        assertEquals("new Label(\"No inputs\")", plain.source().getText());
        assertTrue(card(0).source().getText().startsWith("Label label = new Label();"));
        ToggleButton whole = (ToggleButton) plain.panel("Source").lookup(".abanico-whole-file");
        fx(whole::fire);
        assertTrue(plain.source().getText().contains("class InputsOutputsPluginsTest"));
        fx(whole::fire);
        assertEquals("new Label(\"No inputs\")", plain.source().getText());
    }

    @Test
    public void builtInPlugins_changeEveryStage_andAPluginOfOnesOwnIsThere() throws Exception {
        window = show();
        List<Plugin> plugins = window.plugins();
        assertEquals(10, plugins.size());
        assertTrue(mark.applied >= 3);
        fx(() -> {
            window.plugin(Width.class).width("320");
            window.plugin(TextSize.class).size("150%");
            window.plugin(Direction.class).rightToLeft(true);
            window.plugin(Backdrop.class).backdrop("Dark");
            window.plugin(Themes.class).theme("Red");
            window.refreshPlugins();
        });
        StackPane s = card(0).stage();
        assertEquals(320, s.getMaxWidth(), 0);
        assertEquals(NodeOrientation.RIGHT_TO_LEFT, s.getNodeOrientation());
        assertTrue(s.getStyle(), s.getStyle().contains("-fx-font-size"));
        assertTrue(s.getStyle(), s.getStyle().contains("#1C1C1E"));
        assertTrue(s.getStyle(), s.getStyle().contains("lime"));
        assertEquals(1, s.getStylesheets().size());
        assertTrue(s.getStylesheets().get(0).endsWith("red-buttons.css"));
        assertEquals(320, s.getWidth(), 0.5);

        fx(() -> {
            window.plugin(Width.class).width("Auto");
            window.plugin(TextSize.class).size("100%");
            window.plugin(Direction.class).rightToLeft(false);
            window.plugin(Backdrop.class).backdrop("Default");
            window.plugin(Themes.class).theme("Default");
            window.refreshPlugins();
        });
        assertEquals(Double.MAX_VALUE, s.getMaxWidth(), 0);
        assertEquals("-fx-border-color: lime;", s.getStyle());
        assertTrue(s.getStylesheets().isEmpty());
        assertEquals(NodeOrientation.INHERIT, s.getNodeOrientation());
    }

    @Test
    public void thePluginsChoicesAreKept_andShownByTheirTools() throws Exception {
        window = show();
        fx(() -> {
            window.plugin(Width.class).width("480");
            window.plugin(Direction.class).rightToLeft(true);
            window.refreshPlugins();
        });
        javafx.scene.control.MenuButton width = (javafx.scene.control.MenuButton) window.lookupAll(".abanico-tool").stream()
                .filter(n -> ((javafx.scene.control.MenuButton) n).getText().startsWith("Width")).findFirst().get();
        assertEquals("Width: 480", width.getText());
        window = show();
        assertEquals("480", window.plugin(Width.class).width());
        assertTrue(window.plugin(Direction.class).rightToLeft());
        assertEquals(480, card(0).stage().getMaxWidth(), 0);
    }

    @Test
    public void outlinesAreDrawnAroundEveryRegion_andGoWhenTurnedOff() throws Exception {
        window = show();
        fx(() -> {
            window.plugin(Outlines.class).on(true);
            window.refreshPlugins();
        });
        fx(() -> { });
        StackPane s = card(0).stage();
        assertTrue(s.lookupAll(".abanico-outline").size() >= 3);
        fx(() -> {
            window.plugin(Outlines.class).on(false);
            window.refreshPlugins();
        });
        assertEquals(0, s.lookupAll(".abanico-outline").size());
    }

    @Test
    public void theInspectorDescribesANode() throws Exception {
        window = show();
        Node button = card(0).stage().lookup("#plus");
        String text = Inspect.describe(button, card(0).component());
        assertTrue(text, text.startsWith("HBox › Button#plus"));
        assertTrue(text, text.contains(".button"));
        assertTrue(text, text.contains("text      \"+1\""));
        assertEquals(Arrays.asList("Inputs", "Outputs", "Source", "Checks", "Compare", "Inspect", "Mark"), card(0).tabNames());
        assertNotNull(card(0).panel("Inspect"));
    }

    @Test
    public void aPluginThatThrows_leavesTheOthersWorking() throws Exception {
        Plugin broken = new Plugin() {
            @Override
            public String name() {
                return "Broken";
            }

            @Override
            public void apply(VariantStage stage) {
                throw new IllegalStateException("no");
            }
        };
        window = fx(() -> {
            AbanicoWindow w = Abanico.create().stateKey(KEY).console(false).catalog(Catalog::new).add(new Set())
                    .builtInPlugins(false).plugin(broken).window();
            stage.setScene(new Scene(w, 900, 700));
            stage.show();
            w.open("Controls/Counter");
            return w;
        });
        assertEquals(1, window.plugins().size());
        assertEquals(3, window.cards().size());
        assertNotNull(card(0).component());
        assertFalse(card(0).tabNames().contains("Inspect"));
    }
}
