package co.vimagox.abanico.app;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.Variant;
import co.vimagox.abanico.VariantSet;
import javafx.scene.Node;
import javafx.scene.control.Label;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** The part of a file the Source tab shows for a variant. The texts are what a set's file could say; no variant is built. */
public class VariantCodeTest {

    /** The code of the variant [title] of the component at [path], in [file]. */
    private static VariantCode code(String file, String title, String... path) {
        VariantSet set = catalog -> catalog.component(path).variant(title, Label::new);
        return VariantCode.of(new Catalog().add(set).findVariant(String.join("/", path) + "/" + title), file);
    }

    private static String text(String file, String title, String... path) {
        VariantCode code = code(file, title, path);
        return code == null ? null : code.text;
    }

    private static final String TAG = ""
            + "        ComponentSpec tag = catalog.component(\"Status\", \"Tag\")\n"
            + "                .description(\"A word; (short) {boxed}.\");\n"
            + "        tag.variant(\"Tones\", () -> new HBox(8,\n"
            + "                new Tag(\"Draft :)\"),\n"
            + "                new Tag(\"New\")))\n"
            + "                .description(\"Side by side.\");\n"
            + "        tag.variantWith(\"Any text\", ctx -> {\n"
            + "            Tag node = new Tag();       // it's empty }\n"
            + "            if (true) {\n"
            + "                node.setText(\"}\");\n"
            + "            }\n"
            + "            return node;\n"
            + "        }).description(\"Longer.\");\n";

    @Test
    public void aLambda_showsWhatItReturns_withoutTheCallAroundIt() {
        assertEquals("new HBox(8,\n        new Tag(\"Draft :)\"),\n        new Tag(\"New\"))", text(TAG, "Tones", "Status", "Tag"));
    }

    @Test
    public void aLambdaWithABlock_showsWhatIsInIt() {
        VariantCode code = code(TAG, "Any text", "Status", "Tag");
        assertEquals("Tag node = new Tag();       // it's empty }\nif (true) {\n    node.setText(\"}\");\n}\nreturn node;", code.text);
        assertTrue(TAG.startsWith("Tag node", code.start));
    }

    @Test
    public void theSameTitleOnTwoComponents_isEachOnesOwn() {
        String file = "ComponentSpec a = c.component(\"A\"), b = null;\nb = c.component(\"X\", \"B\");\n"
                + "a.variant(\"Plain\", () -> new A());\nb.variant(\"Plain\", () -> new B());\n"
                + "c.component(\"C\").description(\"x\").variant(\"Plain\", C::new);\n";
        assertEquals("new A()", text(file, "Plain", "A"));
        assertEquals("new B()", text(file, "Plain", "X", "B"));
        assertEquals("C::new", text(file, "Plain", "C"));
        assertNull("no component of that path", text(file, "Plain", "D"));
    }

    @Test
    public void whatCannotBeTold_isNotGuessed() {
        assertNull("a title made in code", text("a.variant(tone.name(), () -> new A(tone));", "INFO", "A"));
        assertNull("part of a title", text("a.variant(\"IN\" + rest, () -> new A());", "IN", "A"));
        assertNull("two that fit", text("x.variant(\"One\", () -> new A()); y.variant(\"One\", () -> new B());", "One", "A"));
        assertNull("in a comment", text("// a.variant(\"One\", () -> new A());", "One", "A"));
        assertNull("cut short", text("a.variant(\"One\", () -> { new A(", "One", "A"));
        assertNull("no file", text(null, "One", "A"));
        assertEquals("one that fits", "new A()", text("x.variant(\"One\", () -> new A());", "One", "A"));
    }

    @Test
    public void quotesInATitle_areRead() {
        assertEquals("new A()", text("x.variant(\"Says \\\"hi\\\"\", () -> new A());", "Says \"hi\"", "A"));
    }

    public static final class Own implements Variant {
        @Override
        public String getTitle() {
            return "Own";
        }

        @Override
        public Node getComponent() {
            return new Label("own");
        }
    }

    @Test
    public void aVariantOfItsOwnClass_showsItsGetComponent() {
        VariantSet set = catalog -> catalog.component("A").variant(new Own());
        String file = "class Other {\n    Node getComponent() {\n        return null;\n    }\n}\n"
                + "class Own implements Variant {\n    public String getTitle() {\n        return \"Own\";\n    }\n\n"
                + "    public Node getComponent() {\n        Label l = new Label(\"own\");\n        return l;\n    }\n}\n";
        assertEquals("Label l = new Label(\"own\");\nreturn l;", VariantCode.of(new Catalog().add(set).findVariant("A/Own"), file).text);
    }
}
