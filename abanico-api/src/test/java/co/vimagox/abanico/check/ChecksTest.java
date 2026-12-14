package co.vimagox.abanico.check;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.VariantSpec;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.testfx.api.FxToolkit;
import org.testfx.util.WaitForAsyncUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ChecksTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @BeforeClass
    public static void toolkit() throws Exception {
        FxToolkit.registerPrimaryStage();
    }

    static <T> T fx(Callable<T> work) throws Exception {
        return WaitForAsyncUtils.asyncFx(work).get(20, TimeUnit.SECONDS);
    }

    private static Picture solid(int w, int h, int argb) {
        int[] px = new int[w * h];
        java.util.Arrays.fill(px, argb);
        return new Picture(w, h, px);
    }

    @Test
    public void picturesCompareWithinATolerance_andWriteAndReadBack() throws Exception {
        Picture a = solid(10, 10, 0xFF808080);
        Picture near = solid(10, 10, 0xFF848484);
        assertTrue(near.compare(a, 8, 0).same());
        assertFalse(near.compare(a, 2, 0).same());
        int[] px = new int[100];
        java.util.Arrays.fill(px, 0xFF808080);
        px[5] = 0xFF000000;
        Picture onePixel = new Picture(10, 10, px);
        assertEquals(1, onePixel.compare(a, 8, 0).differing());
        assertTrue(onePixel.compare(a, 8, 0.01).same());
        assertFalse(solid(10, 11, 0xFF808080).compare(a, 8, 1).same());
        assertEquals(0xFFF2465B, onePixel.diff(a, 8).argb(5, 0));

        Path f = tmp.getRoot().toPath().resolve("deep/a.png");
        onePixel.write(f);
        Picture back = Picture.read(f);
        assertEquals(onePixel.sha256(), back.sha256());
        assertNotEquals(a.sha256(), back.sha256());
    }

    @Test
    public void anApprovalIsKeptAsJson_andReadBack() {
        Map<String, String> inputs = new LinkedHashMap<>();
        inputs.put("Text", "say \"hi\"\n");
        Approval a = new Approval("A/B/c", "Ada", "2026-12-11T10:00:00Z", "abc", "mac-fx21", inputs);
        Approval b = Approval.fromJson(a.toJson());
        assertEquals("A/B/c", b.variant());
        assertEquals("Ada", b.by());
        assertEquals("abc", b.sha256());
        assertEquals("say \"hi\"\n", b.inputs().get("Text"));
        assertEquals(0, Approval.fromJson(new Approval("x", null, "t", "s", "p", Collections.<String, String>emptyMap()).toJson()).inputs().size());
    }

    @Test
    public void platformAndFiles() {
        String p = Approvals.platform();
        assertTrue(p, p.matches("(mac|linux|windows|[a-z0-9]+)-fx\\d+"));
        VariantSpec v = new Catalog().component("Samples", "Status", "Badge").variant("A long label!", Label::new);
        assertEquals("samples/status/badge/a-long-label", Approvals.file(v));
    }

    @Test
    public void accessibilityRules() throws Exception {
        List<String> found = fx(() -> {
            Button icon = new Button();
            icon.setGraphic(new Rectangle(8, 8));
            Button named = new Button();
            named.setGraphic(new Rectangle(8, 8));
            named.setAccessibleText("Close");
            TextField bare = new TextField();
            TextField prompted = new TextField();
            prompted.setPromptText("Name");
            TextField labelled = new TextField();
            Label forIt = new Label("City");
            forIt.setLabelFor(labelled);
            Label pale = new Label("pale");
            pale.setTextFill(Color.web("#BBBBBB"));
            Label dark = new Label("dark");
            dark.setTextFill(Color.web("#222222"));
            Label disabledPale = new Label("off");
            disabledPale.setTextFill(Color.web("#DDDDDD"));
            disabledPale.setDisable(true);
            DatePicker date = new DatePicker();
            date.setAccessibleText("Day");
            HBox box = new HBox(icon, named, bare, prompted, forIt, labelled, pale, dark, disabledPale, date);
            box.setStyle("-fx-background-color: white;");
            Region root = (Region) VariantCheck.stage(box, Collections.<String>emptyList());
            new javafx.scene.Scene(root, 1200, 100);
            root.applyCss();
            root.layout();
            List<String> out = new ArrayList<>();
            for (Accessibility.Finding f : Accessibility.check(box)) if (f.level() == Accessibility.Finding.Level.ERROR) out.add(f.rule() + " " + f.where());
            return out;
        });
        assertTrue(found.toString(), found.contains("name Button"));
        assertTrue(found.toString(), found.contains("label TextField"));
        assertTrue(found.toString(), found.contains("contrast Label \"pale\""));
        assertEquals(found.toString(), 3, found.size());
    }

    @Test
    public void contrastRatios() {
        assertEquals(21, Accessibility.ratio(Color.BLACK, Color.WHITE), 0.01);
        assertEquals(1, Accessibility.ratio(Color.RED, Color.RED), 0.01);
        assertEquals(4.54, Accessibility.ratio(Color.web("#767676"), Color.WHITE), 0.01);
    }

    @Test
    public void aVariantIsNew_thenApproved_thenChanged() throws Exception {
        Path approved = tmp.newFolder("approved").toPath(), received = tmp.newFolder("received").toPath();
        Approvals approvals = new Approvals(approved, received);
        VariantCheck.Options options = new VariantCheck.Options().approvals(approvals).width(200);
        Catalog catalog = new Catalog();
        double[] width = {40};
        VariantSpec box = catalog.component("Shapes", "Box").variantWith("Sized", ctx -> {
            ctx.text("Name", "box");
            return new Rectangle(width[0], 20, Color.web("#9B2C8F"));
        });

        VariantCheck.Result first = fx(() -> VariantCheck.run(box, options));
        assertEquals(VariantCheck.Status.NEW, first.status());
        assertTrue(first.passed());
        assertTrue(Files.exists(first.receivedPicture()));
        assertEquals(VariantCheck.Status.NEW, approvals.status(box, 8, 0.0005));
        assertEquals(200, first.picture().width());

        Approval a = approvals.approve(box, "Ada");
        assertEquals("box", a.inputs().get("Name"));
        assertEquals(a.sha256(), approvals.approval(box).sha256());
        VariantCheck.Result again = fx(() -> VariantCheck.run(box, options));
        assertEquals(VariantCheck.Status.APPROVED, again.status());
        assertEquals("Ada", again.approval().by());

        width[0] = 60;
        VariantCheck.Result changed = fx(() -> VariantCheck.run(box, options));
        assertEquals(VariantCheck.Status.CHANGED, changed.status());
        assertFalse(changed.passed());
        assertTrue(Files.exists(changed.diffPicture()));
        assertTrue(changed.report(), changed.report().contains("pixels differ"));
        assertEquals(VariantCheck.Status.CHANGED, approvals.status(box, 8, 0.0005));

        approvals.forget(box);
        assertNull(approvals.approval(box));
    }

    @Test
    public void aVariantThatThrows_orBreaksARule_failsIt_unlessItIsAllowed() throws Exception {
        Catalog catalog = new Catalog();
        VariantSpec broken = catalog.component("X").variant("Broken", () -> {
            throw new IllegalStateException("no");
        });
        VariantSpec icon = catalog.component("X").variant("Icon only", () -> {
            Button b = new Button();
            b.setGraphic(new Rectangle(8, 8));
            return b;
        });
        VariantSpec allowed = catalog.component("X").variant("Icon only, allowed", () -> {
            Button b = new Button();
            b.setGraphic(new Rectangle(8, 8));
            return (Node) b;
        }).allow(Accessibility.NAME, Accessibility.TARGET_SIZE);
        VariantCheck.Options o = new VariantCheck.Options().pictures(false);
        VariantCheck.Result r1 = fx(() -> VariantCheck.run(broken, o));
        assertFalse(r1.passed());
        assertNotNull(r1.failure());
        VariantCheck.Result r2 = fx(() -> VariantCheck.run(icon, o));
        assertFalse(r2.passed());
        assertEquals(Accessibility.NAME, r2.errors().get(0).rule());
        VariantCheck.Result r3 = fx(() -> VariantCheck.run(allowed, o));
        assertTrue(r3.report(), r3.passed());
        assertTrue(r3.findings().isEmpty());
        assertEquals(VariantCheck.Status.NOT_TAKEN, r3.status());
    }

    @Test
    public void aDarkTheme_andLargerText_areCheckedToo_eachFindingSayingWhere() throws Exception {
        Path dark = tmp.getRoot().toPath().resolve("dark.css");
        // a dark background, and text left dark: fine as it starts, unreadable in the theme
        Files.write(dark, ".root { -fx-background-color: #202020; }".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        Catalog c = fx(() -> {
            Catalog cat = new Catalog();
            cat.component("Conditions", "Tag").variant("Narrow", () -> {
                Label l = new Label("Saved to the cloud");
                l.setTextFill(Color.web("#333333"));
                l.setPrefWidth(160);
                l.setMaxWidth(160);
                return l;
            });
            return cat;
        });
        VariantSpec v = c.findVariant("Conditions/Tag/Narrow");
        VariantCheck.Result plain = fx(() -> VariantCheck.run(v, new VariantCheck.Options().pictures(false)));
        assertTrue(plain.report(), plain.findings().isEmpty());

        Map<String, List<String>> themes = new LinkedHashMap<>();
        themes.put("Dark", Collections.singletonList(dark.toUri().toString()));
        VariantCheck.Result r = fx(() -> VariantCheck.run(v, new VariantCheck.Options().pictures(false).themes(themes)
                .textScales(Collections.singletonList(2.0))));
        assertFalse(r.report(), r.passed());
        Accessibility.Finding contrast = r.errors().get(0);
        assertEquals(Accessibility.CONTRAST, contrast.rule());
        assertEquals("Dark", contrast.condition());
        assertTrue(r.report(), r.report().contains("[Dark] contrast"));
        boolean cut = false;
        for (Accessibility.Finding f : r.findings()) {
            if (f.rule().equals(Accessibility.TEXT_CUT)) {
                cut = true;
                assertEquals("200% text", f.condition());
                assertEquals(Accessibility.Finding.Level.WARNING, f.level());
            }
        }
        assertTrue(r.report(), cut);
        // each found on the variant made again for its condition, on a stage of its own: in the theme from the start, at the size
        Region themed = fx(() -> (Region) contrast.node().getParent());
        assertEquals(Collections.singletonList(dark.toUri().toString()), themed.getStylesheets());
        Region stage = fx(() -> (Region) cut(r).node().getParent());
        assertTrue(stage.getStyle(), stage.getStyle().contains("-fx-font-size"));
    }

    /** A cell's graphic in a theme: Modena's colours for it come from the theme's, as in an app started in that theme. */
    @Test
    public void inATheme_aCellsGraphic_takesTheThemesColours() throws Exception {
        Path dark = tmp.getRoot().toPath().resolve("dark-cells.css");
        // Modena's colours, darker, as an app's dark theme sets them
        Files.write(dark, ".root { -fx-base: #2b2b2b; -fx-background: #1e1e1e; -fx-control-inner-background: #252525; }"
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        Catalog c = fx(() -> {
            Catalog cat = new Catalog();
            cat.component("Conditions", "Pantry").variant("Counts", () -> {
                javafx.scene.control.ListView<String> list = new javafx.scene.control.ListView<>(
                        javafx.collections.FXCollections.observableArrayList("Bread", "Fruit", "Drinks"));
                list.setAccessibleText("Pantry");
                list.setPrefHeight(100);
                // each cell shows its item and a count, a label made for each item
                list.setCellFactory(l -> new javafx.scene.control.ListCell<String>() {
                    private final Label name = new Label();
                    private final javafx.scene.layout.StackPane extra = new javafx.scene.layout.StackPane();
                    private final javafx.scene.layout.HBox box = new javafx.scene.layout.HBox(6, name, extra);

                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        setText(null);
                        if (empty || item == null) {
                            setGraphic(null);
                            return;
                        }
                        name.setText(item);
                        extra.getChildren().setAll(new Label(String.valueOf(item.length())));
                        setGraphic(box);
                    }
                });
                // in a scroll pane, as a column browser's columns are
                javafx.scene.control.ScrollPane scroll = new javafx.scene.control.ScrollPane(new javafx.scene.layout.HBox(list));
                scroll.setPrefSize(300, 120);
                return scroll;
            });
            return cat;
        });
        VariantSpec v = c.findVariant("Conditions/Pantry/Counts");
        Map<String, List<String>> themes = new LinkedHashMap<>();
        themes.put("Dark", Collections.singletonList(dark.toUri().toString()));
        VariantCheck.Result r = fx(() -> VariantCheck.run(v, new VariantCheck.Options().pictures(false).themes(themes)));
        for (Accessibility.Finding f : r.findings()) assertNotEquals(r.report(), Accessibility.CONTRAST, f.rule());
    }

    private static Accessibility.Finding cut(VariantCheck.Result r) {
        for (Accessibility.Finding f : r.findings()) if (f.rule().equals(Accessibility.TEXT_CUT)) return f;
        throw new AssertionError("no text-cut in " + r.report());
    }
}
