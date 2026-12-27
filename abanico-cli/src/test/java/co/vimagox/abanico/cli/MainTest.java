package co.vimagox.abanico.cli;

import co.vimagox.abanico.check.Approvals;
import co.vimagox.abanico.check.Picture;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MainTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private String out;
    private String err;

    private int run(String... argv) {
        ByteArrayOutputStream o = new ByteArrayOutputStream(), e = new ByteArrayOutputStream();
        int code = new Main(new PrintStream(o, true), new PrintStream(e, true)).run(argv);
        out = new String(o.toByteArray(), StandardCharsets.UTF_8);
        err = new String(e.toByteArray(), StandardCharsets.UTF_8);
        return code;
    }

    private String[] folders(String... more) throws Exception {
        String[] base = {"--variants", FixtureVariants.class.getName(), "--approved", tmp.getRoot() + "/approved", "--received",
                tmp.getRoot() + "/received"};
        String[] all = new String[base.length + more.length];
        System.arraycopy(more, 0, all, 0, more.length);
        System.arraycopy(base, 0, all, more.length, base.length);
        return all;
    }

    @Test
    public void helpAndMistakes() {
        assertEquals(0, run("help"));
        assertTrue(out.contains("abanico <command>"));
        assertEquals(2, run("dance"));
        assertTrue(err.contains("No command dance"));
        assertEquals(2, run("render"));
    }

    @Test
    public void listsTheCatalog() throws Exception {
        assertEquals(0, run(folders("list", "--only", "Fixture")));
        assertTrue(out, out.contains("  Fixture/Field/Live"));
        assertEquals(0, run(folders("list", "--json")));
        assertTrue(out, out.contains("\"id\": \"Fixture/Field\""));
    }

    @Test
    public void theManifestHasInputsAndOutputs() throws Exception {
        Path file = tmp.getRoot().toPath().resolve("m/manifest.json");
        assertEquals(0, run(folders("manifest", "--out", file.toString())));
        String json = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        assertTrue(json, json.contains("\"name\": \"Tone\""));
        assertTrue(json, json.contains("\"kind\": \"choice\""));
        assertTrue(json, json.contains("\"CALM\""));
        assertTrue(json, json.contains("\"min\": 40"));
        assertTrue(json, json.contains("\"outputs\": [\n            \"action\"\n          ]"));
        assertTrue(json, json.contains("\"failure\": \"java.lang.IllegalStateException: on purpose\""));
        assertTrue(json, json.contains("\"source\": \"" + FixtureVariants.class.getName() + "\""));
    }

    @Test
    public void rendersAVariantWithValuesOfItsOwn() throws Exception {
        Path png = tmp.getRoot().toPath().resolve("r.png");
        assertEquals(0, run(folders("render", "Fixture/Field/Live", "--out", png.toString(), "--width", "300", "--set", "Text=Bye", "--set",
                "Tone=LOUD")));
        assertEquals(300, Picture.read(png).width());
        assertEquals(2, run(folders("render", "Fixture/Field/Live", "--out", png.toString(), "--set", "Colour=red")));
        assertTrue(err, err.contains("has no input Colour"));
    }

    @Test
    public void checksFail_onAVariantThatThrows_andApprovalMakesAPicturePass() throws Exception {
        assertEquals(1, run(folders("check")));
        assertTrue(out, out.contains("Fixture/Broken/Throws"));
        assertTrue(out, out.contains("1 failed"));
        assertEquals(0, run(folders("check", "--except", "Fixture/Broken")));
        assertEquals(0, run(folders("check", "--only", "Fixture/Field")));
        assertTrue(out, out.contains("1 pictures waiting for approval"));
        assertEquals(0, run(folders("approve", "Fixture/Field/Live", "--by", "Ada")));
        assertEquals(0, run(folders("check", "--only", "Fixture/Field", "--json")));
        assertTrue(out, out.contains("\"status\": \"approved\""));
        assertTrue(out, out.contains("\"approvedBy\": \"Ada\""));
    }

    /**
     * A class loader that finds KitVariants in a jar of its own, registered there as a VariantSet, as a dependency's variants jar would
     * have it (the test's own copy hidden, so the jar's is the one loaded).
     */
    private ClassLoader kitJar() throws Exception {
        Path jar = tmp.getRoot().toPath().resolve("kit-variants-1.0.jar");
        String cls = KitVariants.class.getName().replace('.', '/') + ".class";
        try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(Files.newOutputStream(jar));
             java.io.InputStream in = KitVariants.class.getClassLoader().getResourceAsStream(cls)) {
            zip.putNextEntry(new java.util.zip.ZipEntry(cls));
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) zip.write(buf, 0, n);
            zip.putNextEntry(new java.util.zip.ZipEntry("META-INF/services/co.vimagox.abanico.VariantSet"));
            zip.write((KitVariants.class.getName() + "\n").getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        ClassLoader hiding = new ClassLoader(MainTest.class.getClassLoader()) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (name.equals(KitVariants.class.getName())) throw new ClassNotFoundException(name);
                return super.loadClass(name, resolve);
            }
        };
        return new java.net.URLClassLoader(new java.net.URL[] {jar.toUri().toURL()}, hiding);
    }

    private int runWith(ClassLoader loader, String... argv) {
        ByteArrayOutputStream o = new ByteArrayOutputStream(), e = new ByteArrayOutputStream();
        int code = new Main(new PrintStream(o, true), new PrintStream(e, true), loader).run(argv);
        out = new String(o.toByteArray(), StandardCharsets.UTF_8);
        err = new String(e.toByteArray(), StandardCharsets.UTF_8);
        return code;
    }

    @Test
    public void anotherLibrarysVariants_fromAJar_areListed_butNotChecked() throws Exception {
        ClassLoader kit = kitJar();
        assertEquals(0, runWith(kit, folders("list")));
        assertTrue(out, out.contains("Kit/Fields/KitField   (from the library Kit: shown, not checked here)"));
        assertEquals(0, runWith(kit, folders("list", "--json")));
        assertTrue(out, out.contains("\"library\": \"Kit\""));
        // its variant that throws does not fail the workbench's checks
        assertEquals(0, runWith(kit, folders("check", "--except", "Fixture/Broken")));
        assertTrue(out, out.contains("1 variants checked"));
        assertFalse(out, out.contains("Kit/"));
        assertEquals(0, runWith(kit, folders("render", "Kit/Fields/KitField/Plain", "--out", tmp.getRoot() + "/kit.png")));
    }

    @Test
    public void aSetThatNamesItsLibrary_fromTheProjectsOwnClasses_isChecked() throws Exception {
        // as in the library's own workbench: its variant that throws fails its checks
        assertEquals(1, run(folders("check", "--except", "Fixture/Broken", "--variants", KitVariants.class.getName())));
        assertTrue(out, out.contains("Fields/KitBroken/Throws"));
        assertFalse(out, out.contains("Kit/Fields"));
    }

    @Test
    public void checksWithPicturesOff_takeNoPicture_andSaySo() throws Exception {
        assertEquals(0, run(folders("check", "--only", "Fixture/Field", "--pictures", "false")));
        assertTrue(out, out.contains("pictures: off"));
        assertFalse(out, out.contains("waiting for approval"));
        assertFalse("no received picture", Files.exists(tmp.getRoot().toPath().resolve("received")));
        // a variant that throws still fails
        assertEquals(1, run(folders("check", "--pictures", "off")));
        assertTrue(out, out.contains("1 failed"));
        assertEquals(0, run(folders("check", "--only", "Fixture/Field", "--pictures", "false", "--json")));
        assertTrue(out, out.contains("\"status\": \"not_taken\""));
        assertEquals(2, run(folders("check", "--pictures", "maybe")));
        assertTrue(err, err.contains("--pictures takes true or false"));
    }

    @Test
    public void newWritesAComponentsFiles_once() throws Exception {
        Path root = tmp.getRoot().toPath();
        String[] cmd = {"new", "Status/Date picker", "--package", "com.acme.date", "--src", root + "/src/main/java", "--resources",
                root + "/src/main/resources", "--test", root + "/src/test/java"};
        assertEquals(0, run(cmd));
        assertTrue(Files.exists(root.resolve("src/main/java/com/acme/date/DatePicker.java")));
        String variants = new String(Files.readAllBytes(root.resolve("src/main/java/com/acme/date/DatePickerVariants.java")), StandardCharsets.UTF_8);
        assertTrue(variants, variants.contains("catalog.component(\"Status\", \"Date picker\")"));
        assertTrue(Files.exists(root.resolve("src/test/java/com/acme/date/DatePickerTest.java")));
        assertEquals("com.acme.date.DatePickerVariants\n",
                new String(Files.readAllBytes(root.resolve("src/main/resources/META-INF/services/co.vimagox.abanico.VariantSet")), StandardCharsets.UTF_8));
        // what it writes compiles, the test too
        javax.tools.JavaCompiler javac = javax.tools.ToolProvider.getSystemJavaCompiler();
        Path classes = Files.createDirectories(root.resolve("classes"));
        ByteArrayOutputStream errors = new ByteArrayOutputStream();
        int compiled = javac.run(null, null, errors, "-d", classes.toString(), "-cp", System.getProperty("java.class.path"),
                root.resolve("src/main/java/com/acme/date/DatePicker.java").toString(),
                root.resolve("src/main/java/com/acme/date/DatePickerVariants.java").toString(),
                root.resolve("src/test/java/com/acme/date/DatePickerTest.java").toString());
        assertEquals(new String(errors.toByteArray(), StandardCharsets.UTF_8), 0, compiled);

        assertEquals(1, run(cmd));
        assertTrue(err, err.contains("is there already"));
        assertEquals(2, run("new", "Status/X", "--package", "Com.Acme"));
        assertEquals("DatePicker", Scaffold.className("date-picker"));
    }

    @Test
    public void newInALibrary_writesTheComponentThere_andItsVariantsHere() throws Exception {
        Path root = tmp.getRoot().toPath(), library = root.resolve("library"), work = root.resolve("workbench");
        Path services = work.resolve("src/main/resources/META-INF/services/co.vimagox.abanico.VariantSet");
        String[] cmd = {"new", "Input/Switch", "--package", "com.acme.toggle", "--library", library.toString(), "--src", work + "/src/main/java",
                "--resources", work + "/src/main/resources", "--test", work + "/src/test/java"};
        assertEquals("the module must be there", 1, run(cmd));
        assertTrue(err, err.contains("No library module at"));
        assertFalse(Files.exists(work));

        Files.createDirectories(library);
        // a set that names the library: the new one names it too
        Files.createDirectories(services.getParent());
        Files.write(services, "com.acme.tag.TagVariants".getBytes(StandardCharsets.UTF_8));
        Path tag = Files.createDirectories(work.resolve("src/main/java/com/acme/tag"));
        Files.write(tag.resolve("TagVariants.java"), "@Override\n    public String library() {\n        return \"Acme \\\"UI\\\"\";\n    }\n".getBytes(StandardCharsets.UTF_8));
        assertEquals(err, 0, run(cmd));

        Path component = library.resolve("src/main/java/com/acme/toggle/Switch.java");
        Path sheet = library.resolve("src/main/resources/com/acme/toggle/switch.css");
        Path variants = work.resolve("src/main/java/com/acme/toggle/SwitchVariants.java");
        assertTrue(read(component), read(component).contains("getResource(\"switch.css\")"));
        assertTrue(read(sheet), read(sheet).contains(".switch:disabled {"));
        assertTrue(read(variants), read(variants).contains("return \"Acme \\\"UI\\\"\";"));
        assertTrue(Files.exists(library.resolve("src/test/java/com/acme/toggle/SwitchTest.java")));
        assertTrue(Files.exists(work.resolve("src/test/java/com/acme/toggle/SwitchLookTest.java")));
        assertFalse("the component is in the library alone", Files.exists(work.resolve("src/main/java/com/acme/toggle/Switch.java")));
        assertEquals("com.acme.tag.TagVariants\ncom.acme.toggle.SwitchVariants\n", read(services));

        // the library's part compiles without the workbench's, and then the variants with it
        Path classes = Files.createDirectories(root.resolve("classes"));
        ByteArrayOutputStream errors = new ByteArrayOutputStream();
        int compiled = javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, errors, "-d", classes.toString(), "-cp",
                System.getProperty("java.class.path"), component.toString(), variants.toString());
        assertEquals(new String(errors.toByteArray(), StandardCharsets.UTF_8), 0, compiled);

        assertEquals(1, run(cmd));
        assertTrue(err, err.contains("is there already"));
        assertEquals("not listed twice", "com.acme.tag.TagVariants\ncom.acme.toggle.SwitchVariants\n", read(services));
    }

    private static String read(Path file) throws Exception {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    @Test
    public void promoteMovesADoneComponent_butNotOneThatIsNot() throws Exception {
        Path work = tmp.newFolder("workbench").toPath(), lib = tmp.newFolder("library").toPath();
        Path pkg = work.resolve("src/main/java/co/vimagox/abanico/cli/promo");
        Files.createDirectories(pkg);
        Files.write(pkg.resolve("Box.java"), "class Box {}".getBytes(StandardCharsets.UTF_8));
        Files.write(pkg.resolve("PromoVariants.java"), "class PromoVariants implements VariantSet {}".getBytes(StandardCharsets.UTF_8));
        Path tests = work.resolve("src/test/java/co/vimagox/abanico/cli/promo");
        Files.createDirectories(tests);
        Files.write(tests.resolve("BoxTest.java"), "class BoxTest {}".getBytes(StandardCharsets.UTF_8));
        String[] promote = {"promote", "--package", "co.vimagox.abanico.cli.promo", "--from", work.toString(), "--to", lib.toString(),
                "--variants", "co.vimagox.abanico.cli.promo.PromoVariants", "--approved", tmp.getRoot() + "/approved", "--received",
                tmp.getRoot() + "/received"};

        assertEquals(1, run(promote));
        assertTrue(out, out.contains("not approved yet"));
        assertTrue(Files.exists(pkg.resolve("Box.java")));

        assertEquals(0, run("approve", "Promo/Box/Plum", "--variants", "co.vimagox.abanico.cli.promo.PromoVariants", "--approved",
                tmp.getRoot() + "/approved", "--received", tmp.getRoot() + "/received"));
        String[] dry = java.util.Arrays.copyOf(promote, promote.length + 1);
        dry[promote.length] = "--dry-run";
        assertEquals(0, run(dry));
        assertTrue(out, out.contains("Would move 2 files"));
        assertTrue(Files.exists(pkg.resolve("Box.java")));

        assertEquals(0, run(promote));
        assertTrue(Files.exists(lib.resolve("src/main/java/co/vimagox/abanico/cli/promo/Box.java")));
        assertTrue(Files.exists(lib.resolve("src/test/java/co/vimagox/abanico/cli/promo/BoxTest.java")));
        assertFalse(Files.exists(pkg.resolve("Box.java")));
        assertTrue(Files.exists(pkg.resolve("PromoVariants.java")));
        assertFalse(Files.exists(tests));
        assertTrue(out, out.contains("stay in the workbench"));
        assertTrue(Files.exists(new Approvals(tmp.getRoot().toPath().resolve("approved"), tmp.getRoot().toPath().resolve("received"))
                .approvedPicture(new co.vimagox.abanico.Catalog().add(new co.vimagox.abanico.cli.promo.PromoVariants()).findVariant("Promo/Box/Plum"))));
    }

    @Test
    public void accepted_saysWhereEachComponentStands_andRequireIsTheGate() throws Exception {
        // JavaFX started, so the version a look is taken on is known
        assertEquals(0, run(folders("list")));
        String fx = co.vimagox.abanico.check.LookPrint.version();
        java.nio.file.Path accepted = tmp.getRoot().toPath().resolve("accepted.txt");
        java.nio.file.Path list = tmp.getRoot().toPath().resolve("1.0.txt");
        java.nio.file.Files.write(accepted, java.util.Arrays.asList("Fixture/Field = Ada, 2026-12-13T10:00:00Z"), StandardCharsets.UTF_8);
        java.nio.file.Files.write(list, java.util.Arrays.asList("Fixture/Field", "# only the field"), StandardCharsets.UTF_8);
        String[] files = {"--accepted", accepted.toString(), "--list", "1.0=" + list};

        assertEquals(0, run(folders(concat(new String[] {"accepted"}, files))));
        assertTrue(out, out.contains("1.0: 1 of 1 accepted"));
        assertTrue(out, out.matches("(?s).*\u2713 Fixture/Field +accepted by Ada on 2026-12-13.*"));
        // all: the broken one is not accepted
        assertEquals(1, run(folders(concat(new String[] {"accepted", "--require", "all"}, files))));
        assertTrue(out, out.matches("(?s).*\u00b7 Fixture/Broken +not accepted yet.*"));
        assertEquals(0, run(folders(concat(new String[] {"accepted", "--require", "1.0"}, files))));
        assertEquals(2, run(folders(concat(new String[] {"accepted", "--require", "2.0"}, files))));

        // a look kept that is not the one now: changed since, and the gate fails
        java.nio.file.Files.write(accepted, java.util.Arrays.asList("Fixture/Field = Ada, 2026-12-13T10:00:00Z, " + fx + ":0000000000000000"),
                StandardCharsets.UTF_8);
        assertEquals(1, run(folders(concat(new String[] {"accepted", "--require", "1.0"}, files))));
        assertTrue(out, out.matches("(?s).*~ Fixture/Field +changed since Ada accepted it on 2026-12-13.*"));
        // a look kept with a part per variant: it says which variant changed
        String live = sha256("Live").substring(0, 6);
        java.nio.file.Files.write(accepted, java.util.Arrays.asList("Fixture/Field = Ada, 2026-12-13T10:00:00Z, " + fx
                + ":0000000000000000/sheets=00000000/" + live + "=00000000"), StandardCharsets.UTF_8);
        assertEquals(1, run(folders(concat(new String[] {"accepted", "--require", "1.0"}, files))));
        assertTrue(out, out.matches("(?s).*~ Fixture/Field +changed since Ada accepted it on 2026-12-13 \\(the variant Live\\): to look at again.*"));
        assertEquals(1, run(folders(concat(new String[] {"accepted", "--require", "1.0", "--json"}, files))));
        assertTrue(out, out.matches("(?s).*\"changedVariants\": \\[\\s*\"Live\"\\s*\\],\\s*\"sheetsChanged\": true.*"));
        // taken on another JavaFX: not compared, not a failure
        java.nio.file.Files.write(accepted, java.util.Arrays.asList("Fixture/Field = Ada, 2026-12-13T10:00:00Z, fx99:0000000000000000"),
                StandardCharsets.UTF_8);
        assertEquals(0, run(folders(concat(new String[] {"accepted", "--require", "1.0", "--json"}, files))));
        assertTrue(out, out.contains("\"status\": \"accepted-elsewhere\""));
    }

    private static String sha256(String text) throws Exception {
        StringBuilder b = new StringBuilder();
        for (byte x : java.security.MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))) b.append(String.format("%02x", x));
        return b.toString();
    }

    private static String[] concat(String[] a, String[] b) {
        String[] all = java.util.Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, all, a.length, b.length);
        return all;
    }
}
