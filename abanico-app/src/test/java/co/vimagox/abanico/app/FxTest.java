package co.vimagox.abanico.app;

import javafx.stage.Stage;
import org.junit.BeforeClass;
import org.testfx.api.FxToolkit;
import org.testfx.util.WaitForAsyncUtils;

import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;

/** Starts the JavaFX toolkit (headless under Gradle) and runs code on its thread. */
abstract class FxTest {
    static Stage stage;

    @BeforeClass
    public static void toolkit() throws Exception {
        stage = FxToolkit.registerPrimaryStage();
    }

    static <T> T fx(Callable<T> work) throws Exception {
        return WaitForAsyncUtils.asyncFx(work).get(20, TimeUnit.SECONDS);
    }

    static void fx(Runnable work) throws Exception {
        fx(() -> {
            work.run();
            return null;
        });
        WaitForAsyncUtils.waitForFxEvents();
    }
}
