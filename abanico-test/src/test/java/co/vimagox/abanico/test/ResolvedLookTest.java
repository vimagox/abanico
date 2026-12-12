package co.vimagox.abanico.test;

import javafx.scene.Cursor;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.paint.Color;
import org.junit.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class ResolvedLookTest {
    private static final String SHEET = "/co/vimagox/abanico/test/look.css";

    /** Made on the JavaFX thread, as some skins want. */
    private static <T> T make(java.util.concurrent.Callable<T> make) throws Exception {
        return co.vimagox.abanico.check.FxStarter.call(make, 30);
    }

    @Test
    public void aFieldOfItsOwnLook_readsItsBorderInnerAndTextColours() throws Exception {
        TextField f = make(() -> {
            TextField t = new TextField("2.5");
            t.getStyleClass().add("plain-look");
            return t;
        });
        ResolvedLook look = ResolvedLook.of(f, SHEET);
        assertEquals("#112233", look.border());
        assertEquals(look.toString(), "#445566", look.fill());
        assertEquals("#F0F0F0", look.text());
        assertTrue(look.borderFrom(), look.borderFrom().startsWith("fill 1 of 2"));
        assertEquals(2, look.fills().size());
        assertEquals("1", look.fills().get(1).insets());
        assertFalse(look.fills().get(0).isGradient());
        assertEquals("TextField", look.what());
    }

    @Test
    public void aStateOfItsOwn_isReadWhileSet_andTakenOffAfter() throws Exception {
        TextField f = make(() -> {
            TextField t = new TextField("12");
            t.getStyleClass().add("plain-look");
            return t;
        });
        ResolvedLook warning = ResolvedLook.read(f).stylesheets(SHEET).states("warning").look();
        assertEquals("#B26A00", warning.border());
        assertTrue(warning.pseudoClasses().contains("warning"));
        assertTrue(warning.what(), warning.what().endsWith(":warning"));
        ResolvedLook after = ResolvedLook.of(f);
        assertEquals("#112233", after.border());
        assertFalse(after.pseudoClasses().contains("warning"));
    }

    @Test
    public void aBorderStroke_cursorAndTextAreRead() throws Exception {
        Label l = make(() -> {
            Label x = new Label("Hello");
            x.getStyleClass().add("stroked");
            return x;
        });
        ResolvedLook look = ResolvedLook.of(l, SHEET);
        assertEquals("#00AA00", look.border());
        assertEquals("the border's top stroke", look.borderFrom());
        assertEquals("#FFFFFF", look.fill());
        assertEquals("#222222", look.text());
        assertEquals(Cursor.HAND, look.cursor());
        assertNotNull(look.font());
    }

    @Test
    public void modenasTextField_hasABorderAndAnInnerColour_andFocusChangesTheBorder() throws Exception {
        TextField f = make(() -> new TextField("text"));
        ResolvedLook rest = ResolvedLook.of(f);
        assertNotNull(rest.toString(), rest.border());
        assertNotEquals(rest.border(), rest.fill());
        ResolvedLook focused = ResolvedLook.read(f).states("focused").look();
        assertNotEquals("focus changes the border: " + focused, rest.border(), focused.border());
        assertNotNull(rest.text());
    }

    @Test
    public void modenasButton_hasAGradientBody_namedByItsStops() throws Exception {
        Button b = make(() -> new Button("Save"));
        ResolvedLook rest = ResolvedLook.of(b);
        assertTrue(rest.toString(), rest.fills().size() >= 3);
        ResolvedLook.Fill body = rest.fills().get(rest.fills().size() - 1);
        assertTrue("Modena's button body is a gradient: " + body, body.isGradient());
        assertTrue(body.toString(), body.toString().startsWith("gradient(#"));
        // its colour is the last stop
        String last = body.stops().get(body.stops().size() - 1);
        assertEquals(body.colour(), last.substring(0, 7));
        assertNotNull(rest.border());
        ResolvedLook armed = ResolvedLook.read(b).states("armed").look();
        assertNotEquals(rest.fill(), armed.fill());
    }

    @Test
    public void modenasCheckBox_isReadInItsBox_andEveryStateLooksApart() throws Exception {
        CheckBox plain = make(() -> new CheckBox("Remember"));
        CheckBox disabled = make(() -> {
            CheckBox c = new CheckBox("Remember");
            c.setDisable(true);
            return c;
        });
        Map<String, ResolvedLook> looks = new LinkedHashMap<>();
        looks.put("rest", ResolvedLook.read(plain).part(".box").look());
        looks.put("hover", ResolvedLook.read(plain).part(".box").states("hover").look());
        looks.put("focused", ResolvedLook.read(plain).part(".box").states("focused").look());
        looks.put("armed", ResolvedLook.read(plain).part(".box").states("armed").look());
        ResolvedLook.assertLooksApart(looks);
        assertEquals("CheckBox .box", looks.get("rest").what());
        assertNotNull(looks.get("rest").border());
        // disabled fades the whole check box
        assertTrue(ResolvedLook.of(disabled).opacity() < 1);
        assertEquals(1, ResolvedLook.of(plain).opacity(), 0);
    }

    @Test
    public void twoStatesThatLookTheSame_failByName() throws Exception {
        Map<String, ResolvedLook> looks = new LinkedHashMap<>();
        looks.put("one", ResolvedLook.of(make(() -> new Button("A"))));
        looks.put("two", ResolvedLook.of(make(() -> new Button("B"))));
        try {
            ResolvedLook.assertLooksApart(looks);
            fail("the same look");
        } catch (AssertionError e) {
            assertTrue(e.getMessage(), e.getMessage().startsWith("one and two look the same"));
        }
    }

    @Test
    public void mistakesAreSaid() throws Exception {
        Label l = make(() -> new Label("x"));
        try {
            ResolvedLook.read(l).part(".nothing-here").look();
            fail("no part");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("no part .nothing-here"));
        }
        try {
            ResolvedLook.of(l, "/no/such.css");
            fail("no sheet");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("No style sheet"));
        }
        ResolvedLook plain = ResolvedLook.of(l);
        assertNull("a label has no fills in Modena", plain.fill());
        assertNull(plain.border());
    }

    @Test
    public void hex_addsTheAlphaOnlyWhenNotOpaque() {
        assertEquals("#FF8000", ResolvedLook.hex(Color.web("#FF8000")));
        assertEquals("#FF800080", ResolvedLook.hex(Color.web("#FF8000", 128 / 255.0)));
    }
}
