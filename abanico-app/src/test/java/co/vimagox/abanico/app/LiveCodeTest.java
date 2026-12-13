package co.vimagox.abanico.app;

import co.vimagox.abanico.Catalog;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.File;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LiveCodeTest extends FxTest {
    static final String KEY = "abanico-live-code-test";

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @After
    public void forget() throws Exception {
        fx(() -> stage.hide());
        new State(KEY).clear();
    }

    /** Compiles a variant set whose one variant shows [text] into [classes], with its service file. */
    private static void compile(Path classes, Path sources, String text) throws Exception {
        Path java = sources.resolve("live/LiveSet.java");
        Files.createDirectories(java.getParent());
        Files.write(java, ("package live;\n"
                + "public class LiveSet implements co.vimagox.abanico.VariantSet {\n"
                + "  public void describe(co.vimagox.abanico.Catalog c) {\n"
                + "    c.component(\"Live\").variant(\"Text\", () -> new javafx.scene.control.Label(\"" + text + "\"));\n"
                + "  }\n"
                + "}\n").getBytes(StandardCharsets.UTF_8));
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        Files.createDirectories(classes);
        int status = javac.run(null, null, null, "-nowarn", "-classpath", System.getProperty("java.class.path"),
                "-d", classes.toString(), java.toString());
        assertEquals("javac", 0, status);
        Path services = classes.resolve("META-INF/services/co.vimagox.abanico.VariantSet");
        Files.createDirectories(services.getParent());
        Files.write(services, "live.LiveSet\n".getBytes(StandardCharsets.UTF_8));
    }

    private static ClassLoader loader(Path classes) throws Exception {
        return new LiveCode.FirstLoader(new URL[]{classes.toUri().toURL()}, LiveCodeTest.class.getClassLoader());
    }

    private static String shown(AbanicoWindow w) throws Exception {
        return fx(() -> ((Label) w.cards().get(0).stage().lookup(".label")).getText());
    }

    @Test
    public void aReloadShowsTheNewClasses_onTheSamePage() throws Exception {
        Path classes = tmp.getRoot().toPath().resolve("m/build/classes/java/main");
        Path sources = tmp.newFolder("src").toPath();
        compile(classes, sources, "one");
        ClassLoader first = loader(classes);
        AbanicoWindow w = fx(() -> {
            Thread.currentThread().setContextClassLoader(first);
            AbanicoWindow window = Abanico.create().title("Test").stateKey(KEY).console(false).window();
            stage.setScene(new Scene(window, 900, 600));
            stage.show();
            window.open("Live");
            return window;
        });
        assertEquals("one", shown(w));

        compile(classes, sources, "two");
        ClassLoader second = loader(classes);
        fx(() -> w.reload(second));
        assertEquals("two", shown(w));
        assertEquals("Live", w.current());
        assertTrue(fx(() -> w.sidebar().tree().getSelectionModel().getSelectedItem() != null));
        fx(() -> Thread.currentThread().setContextClassLoader(LiveCodeTest.class.getClassLoader()));
    }

    @Test
    public void aChangeInTheFoldersHandsOnANewLoader_onceItSettles() throws Exception {
        Path classes = tmp.newFolder("build", "classes", "java", "main").toPath();
        CountDownLatch reloaded = new CountDownLatch(1);
        ClassLoader[] got = new ClassLoader[1];
        LiveCode code = new LiveCode(Collections.singletonList(classes), getClass().getClassLoader(), loader -> {
            got[0] = loader;
            reloaded.countDown();
        });
        code.start();
        Files.write(classes.resolve("A.class"), new byte[]{1});
        assertTrue("reloaded", reloaded.await(5, TimeUnit.SECONDS));
        assertTrue(got[0] instanceof LiveCode.FirstLoader);
    }

    @Test
    public void theRootsAreTheBuildsFolders_butAbanicosOwn() throws Exception {
        Path module = tmp.getRoot().toPath().resolve("lib");
        Path classes = Files.createDirectories(module.resolve("build/classes/java/main"));
        Path resources = Files.createDirectories(module.resolve("build/resources/main"));
        String jar = module.resolve("build/libs/lib.jar").toString();
        String published = tmp.getRoot().toPath().resolve("repository/x/x-1.0.jar").toString();
        String abanico = Catalog.class.getProtectionDomain().getCodeSource().getLocation().getPath();
        List<Path> roots = LiveCode.roots(jar + File.pathSeparator + published + File.pathSeparator + abanico, Catalog.class);
        assertEquals(2, roots.size());
        assertTrue(roots.contains(classes.toAbsolutePath().normalize()));
        assertTrue(roots.contains(resources.toAbsolutePath().normalize()));
        assertFalse(LiveCode.roots(abanico, Catalog.class).iterator().hasNext());
    }
}
