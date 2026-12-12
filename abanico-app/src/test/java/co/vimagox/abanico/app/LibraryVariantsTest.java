package co.vimagox.abanico.app;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.VariantSet;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TreeItem;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class LibraryVariantsTest extends FxTest {
    static final String KEY = "abanico-library-variants-test";

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    /** Another library's variants, as its variants jar would publish them. */
    public static final class KitVariants implements VariantSet {
        @Override
        public void describe(Catalog catalog) {
            catalog.component("Fields", "KitField").description("Another library's field.").variant("Plain", () -> new Label("kit"));
        }

        @Override
        public String library() {
            return "Kit";
        }
    }

    @Before
    public void fresh() {
        new State(KEY).clear();
    }

    @After
    public void forget() throws Exception {
        fx(() -> stage.hide());
        new State(KEY).clear();
    }

    private AbanicoWindow show(Abanico a) throws Exception {
        return fx(() -> {
            // as from a dependency's jar
            AbanicoWindow w = a.stateKey(KEY).console(false).catalog(() -> new Catalog().addLibrary(new KitVariants()))
                    .add(new AbanicoWindowTest.Set()).window();
            stage.setScene(new Scene(w, 1100, 700));
            stage.show();
            w.applyCss();
            w.layout();
            return w;
        });
    }

    @Test
    public void anotherLibrarysVariants_showInAGroupOfTheirOwn_afterTheWorkbenchs() throws Exception {
        AbanicoWindow w = show(Abanico.create());
        List<TreeItem<Object>> top = fx(() -> w.sidebar().tree().getRoot().getChildren());
        assertEquals(3, top.size());
        assertEquals("Charts", top.get(0).getValue());
        assertEquals("Controls", top.get(1).getValue());
        assertTrue(top.get(2).getValue() instanceof Sidebar.Library);
        assertEquals("Kit", top.get(2).getValue().toString());
        Node card = fx(() -> w.lookup(".abanico-section-library"));
        assertNotNull("a card of its own on the home page", card);
        fx(() -> w.open("Kit/Fields/KitField"));
        assertEquals(1, fx(() -> w.cards().size()).intValue());
        assertNotNull(fx(() -> w.cards().get(0).component()));
    }

    @Test
    public void showLibrariesFalse_hidesThem() throws Exception {
        AbanicoWindow w = show(Abanico.create().showLibraries(false));
        List<TreeItem<Object>> top = fx(() -> w.sidebar().tree().getRoot().getChildren());
        assertEquals(2, top.size());
        assertNull(fx(() -> w.lookup(".abanico-section-library")));
    }

    /** A jar named [name] holding SourceFixture's class (or, for a sources jar, its source), in [folder]. */
    private static Path jar(Path folder, String name, boolean sources) throws Exception {
        Files.createDirectories(folder);
        Path jar = folder.resolve(name);
        String entry = "co/vimagox/abanico/app/SourceFixture" + (sources ? ".java" : ".class");
        try (OutputStream file = Files.newOutputStream(jar); ZipOutputStream zip = new ZipOutputStream(file)) {
            zip.putNextEntry(new ZipEntry(entry));
            if (sources) {
                zip.write("// the fixture's source, from its sources jar\n".getBytes(StandardCharsets.UTF_8));
            } else {
                try (InputStream in = SourceFixture.class.getResourceAsStream("SourceFixture.class")) {
                    byte[] buf = new byte[8192];
                    for (int n; (n = in.read(buf)) > 0; ) zip.write(buf, 0, n);
                }
            }
            zip.closeEntry();
        }
        return jar;
    }

    /** SourceFixture, loaded from [jar] alone. */
    private static Class<?> loadedFrom(Path jar) throws Exception {
        URLClassLoader loader = new URLClassLoader(new URL[] {jar.toUri().toURL()}, null);
        return Class.forName(SourceFixture.class.getName(), false, loader);
    }

    @Test
    public void theSourceTab_readsASourcesJarBesideTheJar_orInGradlesCache_andSaysSoWhenThereIsNone() throws Exception {
        Sources sources = new Sources(Collections.<Path>emptyList());
        Path root = tmp.getRoot().toPath();

        // beside it, as in a Maven repository or a build's build/libs
        Path maven = root.resolve("maven");
        Class<?> beside = loadedFrom(jar(maven, "kit-1.0.jar", false));
        jar(maven, "kit-1.0-sources.jar", true);
        assertEquals("// the fixture's source, from its sources jar\n", sources.of(beside));

        // in a folder next to its folder, as in Gradle's cache
        Path gradle = root.resolve("gradle/co.acme/kit/2.0");
        Class<?> cached = loadedFrom(jar(gradle.resolve("a1b2"), "kit-2.0.jar", false));
        jar(gradle.resolve("c3d4"), "kit-2.0-sources.jar", true);
        assertTrue(sources.of(cached).contains("from its sources jar"));

        // none: said plainly
        Class<?> alone = loadedFrom(jar(root.resolve("alone"), "kit-3.0.jar", false));
        assertNull(sources.of(alone));
        String said = sources.missing(alone);
        assertTrue(said, said.contains("It comes from kit-3.0.jar, and its sources jar, kit-3.0-sources.jar,"));
        assertTrue(said, said.contains("runtimeOnly(\"group:name:version:sources\")"));
        assertFalse(said, said.contains("sourceRoot"));
    }
}
