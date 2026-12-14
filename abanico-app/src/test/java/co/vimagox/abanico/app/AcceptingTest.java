package co.vimagox.abanico.app;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TreeItem;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** Accepting components, always in a temporary folder: never for a person, in the repository. */
public class AcceptingTest extends FxTest {
    static final String KEY = "abanico-accepting-test";

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private Path accepted;
    private Path list;
    private Path css;
    private AbanicoWindow window;

    @Before
    public void fresh() throws Exception {
        new State(KEY).clear();
        System.setProperty("abanico.approver", "Tester");
        accepted = tmp.getRoot().toPath().resolve("abanico/accepted.txt");
        list = tmp.getRoot().toPath().resolve("abanico/0.1.txt");
        Files.createDirectories(list.getParent());
        Files.write(list, Arrays.asList("# the first release", "Controls/Buttons/Button", "Controls/Text/Label"), StandardCharsets.UTF_8);
        css = tmp.getRoot().toPath().resolve("components.css");
        Files.write(css, Arrays.asList(".button { -fx-background-color: #224466; }"), StandardCharsets.UTF_8);
    }

    @After
    public void forget() throws Exception {
        fx(() -> stage.hide());
        new State(KEY).clear();
        System.clearProperty("abanico.approver");
    }

    private AbanicoWindow show(boolean accepting) throws Exception {
        return fx(() -> {
            Abanico a = Abanico.create().title("Test").stateKey(KEY).console(false).catalog(Catalog::new).add(new AbanicoWindowTest.Set())
                    .stylesheet(css.toUri().toString());
            if (accepting) a.accepted(accepted.toString()).toAccept("0.1", list.toString());
            AbanicoWindow w = a.window();
            stage.setScene(new Scene(w, 1100, 700));
            stage.show();
            return w;
        });
    }

    @Test
    public void withoutAFile_nothingIsSaidOfAccepting() throws Exception {
        window = show(false);
        fx(() -> window.open("Controls/Buttons/Button"));
        assertNull(fx(() -> window.sidebar().lookup(".abanico-accept-row")));
        assertNull(fx(() -> window.lookup(".abanico-acceptance")));
    }

    @Test
    public void accept_writesTheComponent_marksItInTheTree_andWithdrawTakesItBack() throws Exception {
        window = show(true);
        fx(() -> window.open("Controls/Buttons/Button"));
        assertEquals("0 of 3 accepted", progress());
        assertEquals("Accept as Tester", fx(() -> buttons().get(0).getText()));

        fx(() -> buttons().get(0).fire());
        List<String> lines = Files.readAllLines(accepted, StandardCharsets.UTF_8);
        assertTrue(lines.toString(), lines.get(lines.size() - 1).startsWith("Controls/Buttons/Button = Tester, 20"));
        assertEquals("1 of 3 accepted", progress());
        assertTrue(fx(() -> ((Label) window.lookup(".abanico-accepted")).getText()).startsWith("✓ Accepted by Tester on 20"));
        assertTrue(checked("Controls/Buttons/Button"));
        assertFalse(checked("Controls/Text/Label"));

        // the page now offers to take it back
        assertEquals("Withdraw", fx(() -> buttons().get(0).getText()));
    }

    @Test
    public void withdraw_takesTheLineAway() throws Exception {
        Files.createDirectories(accepted.getParent());
        Files.write(accepted, Arrays.asList("Controls/Buttons/Button = Ada, 2026-12-13T10:00:00Z"), StandardCharsets.UTF_8);
        window = show(true);
        fx(() -> window.open("Controls/Buttons/Button"));
        assertEquals("✓ Accepted by Ada on 2026-12-13", fx(() -> ((Label) window.lookup(".abanico-accepted")).getText()));
        Button withdraw = fx(() -> find("Withdraw"));
        fx(withdraw::fire);
        for (String line : Files.readAllLines(accepted, StandardCharsets.UTF_8)) assertTrue(line, line.startsWith("#"));
        assertEquals("Accept as Tester", fx(() -> buttons().get(0).getText()));
        assertEquals("0 of 3 accepted", progress());
    }

    @Test
    public void aListNotYetAccepted_showsOnlyWhatIsLeft_andNextGoesThroughIt() throws Exception {
        window = show(true);
        fx(() -> window.accepting().view("0.1, not yet accepted"));
        assertEquals(Arrays.asList("Controls/Buttons/Button", "Controls/Text/Label"), fx(this::shown));
        assertEquals("0.1: 0 of 2 accepted", progress());

        fx(() -> window.open("Controls/Buttons/Button"));
        fx(() -> buttons().get(0).fire());
        // accepted, it leaves the view, and the page offers the list's next one
        assertEquals(Arrays.asList("Controls/Text/Label"), fx(this::shown));
        assertEquals("0.1: 1 of 2 accepted", progress());
        Button next = fx(() -> find("Next to accept: Label ›"));
        fx(next::fire);
        assertEquals("Controls/Text/Label", window.current());
        // Previous goes back to where Next was pressed, once
        fx(() -> find("\u2039 Previous").fire());
        assertEquals("Controls/Buttons/Button", window.current());
        assertNull(fx(() -> find("\u2039 Previous")));
        fx(() -> find("Next to accept: Label ›").fire());

        fx(() -> buttons().get(0).fire());
        assertTrue(fx(this::shown).isEmpty());
        assertEquals("0.1: 2 of 2 accepted", progress());
        // the list done, there is no next one
        assertNull(fx(() -> find("Next to accept")));
    }

    @Test
    public void notYetAccepted_isTheWorkbenchsOwn_inTheTreesOrder() throws Exception {
        Files.createDirectories(accepted.getParent());
        Files.write(accepted, Arrays.asList("Controls/Text/Label = Ada, 2026-12-13T10:00:00Z"), StandardCharsets.UTF_8);
        window = show(true);
        fx(() -> window.accepting().view(Accepting.NOT_YET));
        assertEquals(Arrays.asList("Charts/Gauge", "Controls/Buttons/Button"), fx(this::shown));
        assertEquals("1 of 3 accepted", progress());
        fx(() -> window.open("Charts/Gauge"));
        assertNotNull(fx(() -> find("Next to accept: Button ›")));
        // what the sidebar shows is remembered
        assertEquals(Accepting.NOT_YET, new State(KEY).get("acceptView", null));
    }

    @Test
    public void aComponentWhoseLookChanged_saysWhichVariants_untilAcceptedAgain() throws Exception {
        window = show(true);
        fx(() -> window.open("Controls/Buttons/Button"));
        fx(() -> buttons().get(0).fire());
        // the look is kept with the acceptance: the whole, the sheets, and each variant
        String line = Files.readAllLines(accepted, StandardCharsets.UTF_8).get(2);
        assertTrue(line, line.matches("Controls/Buttons/Button = Tester, \\S+, fx\\d+:[0-9a-f]{16}/sheets=[0-9a-f]{8}(/[0-9a-f]{6}=[0-9a-f]{8}){3}"));

        // a rule only the default button takes
        Files.write(css, Arrays.asList(".button { -fx-background-color: #224466; }", ".button:default { -fx-background-color: #884422; }"),
                StandardCharsets.UTF_8);
        fx(() -> window.accepting().relook());
        settle();
        fx(() -> window.open("Controls/Text/Label"));
        fx(() -> window.open("Controls/Buttons/Button"));
        assertEquals("changed", mark("Controls/Buttons/Button"));
        assertEquals("0 of 3 accepted, 1 changed", progress());
        String said = fx(() -> ((Label) window.lookup(".abanico-changed")).getText());
        assertTrue(said, said.startsWith("Changed since Tester accepted it on 20"));
        assertTrue(said, said.endsWith(": the variant Default button; look at it again"));
        assertEquals(Arrays.asList(false, false, true), fx(() -> {
            List<Boolean> marks = new ArrayList<>();
            for (VariantCard c : window.cards()) marks.add(c.changedSinceAccepted());
            return marks;
        }));
        fx(() -> window.accepting().view(Accepting.NOT_YET));
        assertTrue(fx(this::shown).contains("Controls/Buttons/Button"));

        fx(() -> find("Accept again as Tester").fire());
        assertFalse(fx(this::shown).contains("Controls/Buttons/Button"));
        fx(() -> window.accepting().view(Accepting.ALL));
        assertEquals("\u2713", mark("Controls/Buttons/Button"));
        assertEquals("1 of 3 accepted", progress());
        assertFalse(fx(() -> window.cards().get(2).changedSinceAccepted()));

        // a sheet edit that no variant shows (a size): the sheets changed, no variant did
        Files.write(css, Arrays.asList(".button { -fx-background-color: #224466; -fx-padding: 9; }",
                ".button:default { -fx-background-color: #884422; }"), StandardCharsets.UTF_8);
        fx(() -> window.accepting().relook());
        settle();
        fx(() -> window.open("Controls/Text/Label"));
        fx(() -> window.open("Controls/Buttons/Button"));
        said = fx(() -> ((Label) window.lookup(".abanico-changed")).getText());
        assertTrue(said, said.endsWith(": its style sheets changed; look at it again"));
    }

    @Test
    public void next_goesToAChangedComponentFirst() throws Exception {
        Files.createDirectories(accepted.getParent());
        // Label accepted with a look that is not its own now: changed; Gauge and Button not yet accepted
        Files.write(accepted, Arrays.asList("Controls/Text/Label = Ada, 2026-12-13T10:00:00Z, "
                + co.vimagox.abanico.check.LookPrint.version() + ":0000000000000000"), StandardCharsets.UTF_8);
        window = show(true);
        fx(() -> window.open("Charts/Gauge"));
        fx(() -> window.accepting().statusNow(window.catalog().find("Controls/Text/Label")));
        fx(() -> window.open("Charts/Gauge"));
        assertNotNull(fx(() -> find("Next to accept: Label ›")));
    }

    private static void settle() throws Exception {
        for (int i = 0; i < 20; i++) org.testfx.util.WaitForAsyncUtils.waitForFxEvents();
    }

    @Test
    public void aList_needsTheFileOfAcceptances() throws Exception {
        try {
            fx(() -> Abanico.create().stateKey(KEY).console(false).catalog(Catalog::new).toAccept("0.1", list.toString()).window());
            fail("a list without accepted(file)");
        } catch (Exception e) {
            Throwable t = e;
            while (t.getCause() != null && !(t instanceof IllegalStateException)) t = t.getCause();
            assertTrue(String.valueOf(t), t instanceof IllegalStateException);
        }
    }

    private String progress() throws Exception {
        return fx(() -> {
            return ((Label) window.sidebar().lookup(".abanico-counts")).getText();
        });
    }

    /** The buttons of the page's acceptance row, in order. */
    private List<Button> buttons() {
        List<Button> found = new ArrayList<>();
        Node row = window.lookup(".abanico-acceptance");
        for (Node n : ((javafx.scene.layout.Pane) row).getChildren()) if (n instanceof Button) found.add((Button) n);
        return found;
    }

    /** The acceptance row's button whose text starts with [text], or {@code null}. */
    private Button find(String text) {
        for (Button b : buttons()) if (b.getText().startsWith(text)) return b;
        return null;
    }

    /** The ids of the components the tree shows, in order. */
    private List<String> shown() {
        List<String> ids = new ArrayList<>();
        collect(window.sidebar().tree().getRoot(), ids);
        return ids;
    }

    private static void collect(TreeItem<Object> item, List<String> ids) {
        if (item.getValue() instanceof ComponentSpec) ids.add(((ComponentSpec) item.getValue()).id());
        for (TreeItem<Object> c : item.getChildren()) collect(c, ids);
    }

    /** Whether the tree's row of [id] shows the check. */
    private boolean checked(String id) throws Exception {
        return "\u2713".equals(mark(id));
    }

    /** What the tree's row of [id] shows after its name and count: the check, "changed", or {@code null}. */
    private String mark(String id) throws Exception {
        // the tree makes its rows on the next pulse
        fx(() -> window.sidebar().select(id));
        settle();
        return fx(() -> {
            for (Node n : window.sidebar().tree().lookupAll(".abanico-tree-component")) {
                javafx.scene.control.TreeCell<?> cell = (javafx.scene.control.TreeCell<?>) n;
                if (cell.getItem() instanceof ComponentSpec && ((ComponentSpec) cell.getItem()).id().equals(id)) {
                    for (String mark : new String[] {".abanico-tree-accepted", ".abanico-tree-changed"}) {
                        Node m = cell.lookup(mark);
                        if (m != null && m.isVisible()) return ((Label) m).getText();
                    }
                    return null;
                }
            }
            throw new AssertionError("no row for " + id + " in " + shown());
        });
    }
}
