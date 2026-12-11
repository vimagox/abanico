package co.vimagox.abanico.check;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.stage.Stage;

import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Starts the JavaFX toolkit once, if it is not running, on JavaFX 8 and 9+, and runs work on its thread.
 *
 * <p>With TestFX on the classpath it starts it through TestFX ({@code FxToolkit.registerPrimaryStage()}), which can also put JavaFX 8 on
 * Monocle, headless: JavaFX 8 is in the JDK and cannot find Monocle on the classpath by itself. For headless checks, add
 * {@code org.testfx:testfx-core} and {@code org.testfx:openjfx-monocle} to the test classpath and run with
 * {@code -Dtestfx.headless=true -Dglass.platform=Monocle -Dmonocle.platform=Headless -Dprism.order=sw}.
 */
public final class FxStarter {
    private static final CountDownLatch STARTED = new CountDownLatch(1);
    private static volatile Throwable launchFailed;
    private static volatile boolean ours;

    private FxStarter() {}

    public static synchronized void start() throws InterruptedException {
        if (ours) {
            if (STARTED.getCount() == 0) return;
            throw new IllegalStateException("JavaFX did not start", launchFailed);
        }
        try {
            Platform.runLater(() -> { });
            return;
        } catch (IllegalStateException notYet) {
            // start it below
        }
        ours = true;
        try {
            Class<?> testfx = Class.forName("org.testfx.api.FxToolkit");
            testfx.getMethod("registerPrimaryStage").invoke(null);
            STARTED.countDown();
            Platform.setImplicitExit(false);
            return;
        } catch (ClassNotFoundException noTestFx) {
            // start it ourselves
        } catch (ReflectiveOperationException e) {
            launchFailed = e.getCause() != null ? e.getCause() : e;
            throw new IllegalStateException("TestFX could not start JavaFX", launchFailed);
        }
        try {
            // JavaFX 9+
            Platform.class.getMethod("startup", Runnable.class).invoke(null, (Runnable) STARTED::countDown);
        } catch (NoSuchMethodException e) {
            Thread t = new Thread(() -> {
                try {
                    Application.launch(Holder.class);
                } catch (Throwable failed) {
                    launchFailed = failed;
                }
            }, "abanico-fx-launcher");
            t.setDaemon(true);
            t.start();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not start JavaFX", e.getCause() != null ? e.getCause() : e);
        }
        if (!STARTED.await(30, TimeUnit.SECONDS)) throw new IllegalStateException("JavaFX did not start in 30 s", launchFailed);
        Platform.setImplicitExit(false);
    }

    /** Runs [work] on the JavaFX thread and returns what it returns, or throws what it throws. */
    public static <T> T call(Callable<T> work, long seconds) throws Exception {
        start();
        FutureTask<T> task = new FutureTask<>(work);
        Platform.runLater(task);
        try {
            return task.get(seconds, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof Exception) throw (Exception) cause;
            if (cause instanceof Error) throw (Error) cause;
            throw e;
        } catch (TimeoutException e) {
            throw new IllegalStateException("The JavaFX thread did not finish in " + seconds + " s");
        }
    }

    /** The application launched on JavaFX 8, which has no {@code Platform.startup}. */
    public static final class Holder extends Application {
        @Override
        public void start(Stage stage) {
            STARTED.countDown();
        }
    }
}
