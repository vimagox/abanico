package co.vimagox.abanico.check;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import javafx.scene.control.Button;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.testfx.api.FxToolkit;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

import static co.vimagox.abanico.check.ChecksTest.fx;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class LookPrintTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @BeforeClass
    public static void toolkit() throws Exception {
        FxToolkit.registerPrimaryStage();
    }

    /** A component of one button, with [text] and [styleClass], and a variant that moves (no picture), made with [moving]. */
    private static ComponentSpec button(String text, String styleClass, String moving) throws Exception {
        return fx(() -> {
            Catalog c = new Catalog();
            ComponentSpec b = c.component("Controls", "Button");
            b.variant("Plain", () -> {
                Button x = new Button(text);
                x.getStyleClass().add(styleClass);
                return x;
            });
            b.variant("Moving", () -> new Button(moving)).picture(false);
            return b;
        });
    }

    private Path sheet(String css) throws Exception {
        Path f = tmp.getRoot().toPath().resolve("look.css");
        Files.write(f, css.getBytes(StandardCharsets.UTF_8));
        return f;
    }

    private static String print(ComponentSpec c, Path sheet) throws Exception {
        List<String> sheets = Collections.singletonList(sheet.toUri().toString());
        return fx(() -> LookPrint.of(c, sheets));
    }

    @Test
    public void theSameLook_isTheSamePrint_andNamesItsJavaFx() throws Exception {
        Path css = sheet(".plain { -fx-background-color: #224466; }");
        String a = print(button("Save", "plain", "x"), css);
        assertEquals(a, print(button("Save", "plain", "x"), css));
        // the whole, the sheets, and the one variant with a picture
        assertTrue(a, a.matches("fx\\d+:[0-9a-f]{16}/sheets=[0-9a-f]{8}/[0-9a-f]{6}=[0-9a-f]{8}"));
        assertTrue(LookPrint.comparable(a, LookPrint.version() + ":0"));
    }

    @Test
    public void anEditOfAStyleSheet_orAnotherStyleClass_changesIt() throws Exception {
        String before = print(button("Save", "plain", "x"), sheet(".plain { -fx-background-color: #224466; }"));
        // a rule that applies to nothing here still counts: the sheet changed
        assertNotEquals(before, print(button("Save", "plain", "x"), sheet(".plain { -fx-background-color: #224466; }\n.other { }")));
        assertNotEquals(before, print(button("Save", "bold", "x"), sheet(".plain { -fx-background-color: #224466; }")));
    }

    @Test
    public void aChange_saysWhichVariantsItShowsIn_orThatOnlyASheetChanged() throws Exception {
        ComponentSpec plain = button("Save", "plain", "x");
        String before = print(plain, sheet(".plain { -fx-background-color: #224466; }"));
        String recoloured = print(plain, sheet(".plain { -fx-background-color: #884422; }"));
        assertEquals(java.util.Arrays.asList("Plain"), LookPrint.changedVariants(plain, before, recoloured));
        assertTrue(LookPrint.sheetsChanged(before, recoloured));
        assertTrue(LookPrint.same(before, before + "/more=0"));
        // a size is not read: the sheet changed, no variant did
        String padded = print(plain, sheet(".plain { -fx-background-color: #224466; -fx-padding: 9; }"));
        assertNotEquals(before, padded);
        assertTrue(LookPrint.changedVariants(plain, before, padded).isEmpty());
        assertTrue(LookPrint.sheetsChanged(before, padded));
        // a fingerprint with no parts: changed or not, which variants is not known
        assertTrue(LookPrint.changedVariants(plain, LookPrint.whole(before), recoloured).isEmpty());
    }

    @Test
    public void text_andAVariantThatMoves_leaveItAsItIs() throws Exception {
        Path css = sheet(".plain { -fx-background-color: #224466; }");
        // text is drawn differently on each system: it is not read; a variant without a picture is left out
        assertEquals(print(button("Save", "plain", "x"), css), print(button("Save all the files", "plain", "y"), css));
    }

    @Test
    public void aCRLFCheckout_readsTheSameAsLF() throws Exception {
        String lf = print(button("Save", "plain", "x"), sheet(".plain {\n  -fx-background-color: #224466;\n}\n"));
        assertEquals(lf, print(button("Save", "plain", "x"), sheet(".plain {\r\n  -fx-background-color: #224466;\r\n}\r\n")));
    }
}
