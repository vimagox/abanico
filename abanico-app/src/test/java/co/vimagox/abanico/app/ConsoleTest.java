package co.vimagox.abanico.app;

import co.vimagox.abanico.Catalog;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.StackPane;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ConsoleTest extends FxTest {
    @BeforeClass
    public static void install() {
        Console.install();
    }

    private static int count(String text, String part) {
        int n = 0;
        for (int at = text.indexOf(part); at >= 0; at = text.indexOf(part, at + 1)) n++;
        return n;
    }

    @Test
    public void whatIsPrinted_showsInTheConsole() {
        System.out.println("printed to out");
        System.err.println("printed to err");
        assertTrue(Console.log().contains("printed to out"));
        assertTrue(Console.log().contains("printed to err"));
    }

    @Test
    public void whatIsLogged_showsOnce() {
        java.util.logging.Logger.getLogger("abanico.console.test").warning("logged once");
        assertEquals(1, count(Console.log(), "logged once"));
    }

    @Test
    public void aStyleSheetsMistake_showsInTheConsole() throws Exception {
        fx(() -> {
            StackPane p = new StackPane();
            p.getStyleClass().add("abanico-console-test");
            p.getStylesheets().add(ConsoleTest.class.getResource("console-mistake.css").toExternalForm());
            stage.setScene(new Scene(p, 100, 100));
            stage.show();
            p.applyCss();
        });
        assertTrue(Console.log(), Console.log().contains("console-mistake.css"));
    }

    private static Console.Line line(String text) {
        for (Console.Line l : Console.snapshot()) if (l.text.equals(text)) return l;
        return null;
    }

    @Test
    public void anErrorLine_standsApart() {
        System.err.println("an error line");
        System.out.println("a plain line");
        assertTrue(line("an error line").error);
        assertFalse(line("a plain line").error);
    }

    @Test
    public void whatAVariantPrints_carriesItsName_andTheConsoleCanShowItAlone() throws Exception {
        AbanicoWindow w = fx(() -> {
            AbanicoWindow made = Abanico.create().title("Console test").stateKey("abanico-console-test")
                    .catalog(Catalog::new).add(c -> {
                        c.component("Printer").variant("Loud", () -> {
                            System.out.println("built loud");
                            Button b = new Button("Print");
                            b.setOnAction(e -> System.out.println("clicked loud"));
                            return b;
                        });
                        c.component("Printer").variant("Quiet", () -> new Button("Nothing"));
                    }).window();
            stage.setScene(new Scene(made, 900, 600));
            stage.show();
            made.open("Printer");
            return made;
        });
        fx(() -> ((Button) w.cards().get(0).component()).fire());
        System.out.println("printed outside");

        assertEquals("Printer › Loud", line("built loud").tag.label);
        assertEquals("Printer › Loud", line("clicked loud").tag.label);
        assertTrue(Console.log().contains("[Printer › Loud] clicked loud"));
        assertNull("no variant at work", line("printed outside").tag);

        fx(() -> w.consoleShownProperty().set(true));
        Console console = fx(() -> (Console) w.lookup(".abanico-console"));
        fx(() -> console.filter(line("clicked loud").tag));
        java.util.List<Console.Line> shown = fx(() -> new java.util.ArrayList<>(console.shownLines()));
        assertEquals(2, shown.size());
        for (Console.Line l : shown) assertEquals("Printer/Loud", l.tag.variant);
        fx(() -> console.filter(null));
        assertTrue(fx(() -> console.shownLines().size()) > 2);
        new State("abanico-console-test").clear();
    }
}
