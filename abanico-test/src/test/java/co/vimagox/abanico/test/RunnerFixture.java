package co.vimagox.abanico.test;

import co.vimagox.abanico.Catalog;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.shape.Rectangle;
import org.junit.runner.RunWith;

/** Variants for {@link AbanicoRunnerTest}: one that is fine, one that throws, one that breaks a rule. */
@RunWith(AbanicoRunner.class)
@AbanicoChecks(approved = "build/runner-test/approved", received = "build/runner-test/received", width = 200)
public class RunnerFixture {
    static String text = "Hello";

    public static Catalog catalog() {
        Catalog c = new Catalog();
        c.component("Fixture", "Label").variant("Plain", () -> new Label(text));
        c.component("Fixture", "Label").variant("Broken", () -> {
            throw new IllegalStateException("on purpose");
        });
        c.component("Fixture", "Button").variant("Icon only", () -> {
            Button b = new Button();
            b.setGraphic(new Rectangle(10, 10));
            return b;
        });
        return c;
    }
}
