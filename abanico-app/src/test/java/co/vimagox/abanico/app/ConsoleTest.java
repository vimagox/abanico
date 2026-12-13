package co.vimagox.abanico.app;

import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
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
}
