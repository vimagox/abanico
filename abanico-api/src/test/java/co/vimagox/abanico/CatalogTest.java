package co.vimagox.abanico;

import javafx.scene.Node;
import javafx.scene.control.Label;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.fail;

public class CatalogTest {

    public static final class TwoButtons implements VariantSet {
        @Override
        public void describe(Catalog catalog) {
            ComponentSpec b = catalog.component("Controls", "Buttons", "FxButton").description("A button.");
            b.variant("Default", () -> new Label("a"));
            b.variant("Disabled", () -> new Label("b")).description("Cannot run now.").minHeight(80);
            catalog.component("Controls", "Fields", "FxTextField").variant("Empty", () -> new Label("c"));
            catalog.component("Charts", "FxGauge").variant(new GaugeDanger());
        }
    }

    public static final class GaugeDanger implements Variant {
        @Override public String getTitle() { return "Danger"; }
        @Override public String getDescription() { return "Past the limit."; }
        @Override public Node getComponent() { return new Label("gauge"); }
        @Override public int getMinHeight() { return 120; }
    }

    private static List<String> ids(List<ComponentSpec> cs) {
        List<String> out = new ArrayList<>();
        for (ComponentSpec c : cs) out.add(c.id());
        return out;
    }

    @Test
    public void componentsAreByPath_andVariantsInTheOrderTheyWereAdded() {
        Catalog c = new Catalog().add(new TwoButtons());
        assertEquals(java.util.Arrays.asList("Charts/FxGauge", "Controls/Buttons/FxButton", "Controls/Fields/FxTextField"), ids(c.components()));
        ComponentSpec button = c.find("Controls/Buttons/FxButton");
        assertEquals("FxButton", button.name());
        assertEquals("Default", button.variants().get(0).title());
        assertEquals("Disabled", button.variants().get(1).title());
        assertEquals(80, button.variants().get(1).minHeight());
        assertEquals(4, c.variantCount());
    }

    @Test
    public void aLambdaVariantsSourceIsItsSet_aClassVariantsIsItsClass() {
        Catalog c = new Catalog().add(new TwoButtons());
        assertSame(TwoButtons.class, c.findVariant("Controls/Buttons/FxButton/Default").source());
        VariantSpec danger = c.findVariant("Charts/FxGauge/Danger");
        assertSame(GaugeDanger.class, danger.source());
        assertEquals("Past the limit.", danger.description());
        assertEquals(120, danger.minHeight());
    }

    @Test
    public void theSamePathIsTheSameComponent_andATitleIsUsedOnce() {
        Catalog c = new Catalog();
        ComponentSpec a = c.component("A", "B");
        assertSame(a, c.component(" A ", "B"));
        a.variant("One", Label::new);
        try {
            a.variant("One", Label::new);
            fail("a title used twice");
        } catch (IllegalArgumentException expected) {
            // one title, one variant
        }
    }

    @Test
    public void aPathPartIsNeverEmpty_orASlash() {
        Catalog c = new Catalog();
        for (String[] bad : new String[][] {{}, {"A", ""}, {"A/B"}, {"A", null}}) {
            try {
                c.component(bad);
                fail("accepted " + java.util.Arrays.toString(bad));
            } catch (IllegalArgumentException expected) {
                // refused
            }
        }
    }

    @Test
    public void aComponentWithNoVariant_isNotListed() {
        Catalog c = new Catalog();
        c.component("Empty");
        c.component("Full").variant("One", Label::new);
        assertEquals(java.util.Collections.singletonList("Full"), ids(c.components()));
    }

    @Test
    public void searchFindsEveryWord_inTheNamePathOrAVariant_nameMatchesFirst() {
        Catalog c = new Catalog().add(new TwoButtons());
        assertEquals(java.util.Arrays.asList("Controls/Buttons/FxButton"), ids(c.search("button disab")));
        assertEquals(java.util.Arrays.asList("Charts/FxGauge"), ids(c.search("danger")));
        assertEquals(3, c.search("  ").size());
        // "fx" is in every name; FxButton's name does not start with "fxt", FxTextField's does
        assertEquals("Controls/Fields/FxTextField", c.search("fxt").get(0).id());
    }

    @Test
    public void findVariant_byItsId() {
        Catalog c = new Catalog().add(new TwoButtons());
        assertEquals("Disabled", c.findVariant("Controls/Buttons/FxButton/Disabled").title());
        assertNull(c.findVariant("Controls/Buttons/FxButton/Nope"));
        assertNull(c.findVariant("nothing"));
    }

    @Test
    public void discover_findsTheSetsTheServiceLoaderNames() {
        Catalog c = Catalog.discover(CatalogTest.class.getClassLoader());
        assertEquals("Danger", c.findVariant("Charts/FxGauge/Danger").title());
    }
}
