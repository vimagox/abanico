package co.vimagox.abanico.cli;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code new <Section/Name> --package com.acme.name}: the files a new component starts from in the workbench. The component (a node with one
 * input, its text), its variants (one, with that input), their registration, and a test that makes the variant with a value of its own.
 * Nothing that exists is overwritten.
 *
 * <p>With {@code --library <module>}, for a library's repository, where a component is written in place: the component, its style sheet and a
 * test on JavaFX alone go in that module; its variants and a look test in the workbench.
 */
final class Scaffold {
    private Scaffold() {}

    static int run(Args args, PrintStream out) throws IOException {
        List<String> path = new ArrayList<>(Arrays.asList(args.word(0, "the component's place, as Section/Name").split("/")));
        path.removeIf(p -> p.trim().isEmpty());
        if (path.isEmpty()) throw new Args.UsageException("new needs the component's place, as Section/Name");
        String pkg = args.required("package");
        if (!pkg.matches("[a-z_][a-z0-9_]*(\\.[a-z_][a-z0-9_]*)*")) throw new Args.UsageException("Not a package name: " + pkg);
        String name = className(path.get(path.size() - 1));
        Path src = Paths.get(args.get("src", "src/main/java")), resources = Paths.get(args.get("resources", "src/main/resources"));
        Path test = Paths.get(args.get("test", "src/test/java"));
        Path dir = src.resolve(pkg.replace('.', '/')), testDir = test.resolve(pkg.replace('.', '/'));

        Path services = resources.resolve("META-INF/services/co.vimagox.abanico.VariantSet");
        List<String> listed = Files.exists(services) ? Files.readAllLines(services, StandardCharsets.UTF_8) : new ArrayList<String>();
        String library = args.get("library", null);

        Map<Path, String> files = new LinkedHashMap<>();
        if (library == null) {
            files.put(dir.resolve(name + ".java"), component(pkg, name));
            files.put(dir.resolve(name + "Variants.java"), variants(pkg, name, path));
            files.put(testDir.resolve(name + "Test.java"), test(pkg, name, path));
        } else {
            Path module = Paths.get(library), in = Paths.get(pkg.replace('.', '/'));
            if (!Files.isDirectory(module)) throw new IOException("No library module at " + module.toAbsolutePath().normalize());
            files.put(module.resolve("src/main/java").resolve(in).resolve(name + ".java"), LibraryScaffold.component(pkg, name));
            files.put(module.resolve("src/main/resources").resolve(in).resolve(css(name) + ".css"), LibraryScaffold.css(name));
            files.put(module.resolve("src/test/java").resolve(in).resolve(name + "Test.java"), LibraryScaffold.test(pkg, name));
            files.put(dir.resolve(name + "Variants.java"), LibraryScaffold.variants(pkg, name, path, LibraryScaffold.named(src, listed)));
            files.put(testDir.resolve(name + "LookTest.java"), LibraryScaffold.lookTest(pkg, name));
        }
        for (Path f : files.keySet()) {
            if (Files.exists(f)) throw new IOException(f + " is there already: new makes only new files");
        }
        for (Map.Entry<Path, String> e : files.entrySet()) {
            Files.createDirectories(e.getKey().toAbsolutePath().getParent());
            Files.write(e.getKey(), e.getValue().getBytes(StandardCharsets.UTF_8));
            out.println("Wrote " + e.getKey());
        }
        String line = pkg + "." + name + "Variants";
        if (!listed.contains(line)) {
            Files.createDirectories(services.toAbsolutePath().getParent());
            String text = (Files.exists(services) && Files.size(services) > 0 && !new String(Files.readAllBytes(services), StandardCharsets.UTF_8).endsWith("\n")
                    ? "\n" : "") + line + "\n";
            Files.write(services, text.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            out.println("Listed " + line + " in " + services);
        }
        out.println();
        out.println("Next: describe " + name + " and its variants (every state it has, its inputs and outputs), run the checks, and look at it in Abanico.");
        return 0;
    }

    /** {@code "date picker"} or {@code "date-picker"}: {@code DatePicker}. */
    static String className(String part) {
        StringBuilder b = new StringBuilder();
        boolean up = true;
        for (char c : part.toCharArray()) {
            if (Character.isLetterOrDigit(c)) {
                b.append(up ? Character.toUpperCase(c) : c);
                up = false;
            } else {
                up = true;
            }
        }
        if (b.length() == 0 || !Character.isJavaIdentifierStart(b.charAt(0))) b.insert(0, 'C');
        return b.toString();
    }

    /** The style class of the component [name], and its sheet's name: {@code DatePicker}: {@code date-picker}. */
    static String css(String name) {
        return name.replaceAll("([a-z0-9])([A-Z])", "$1-$2").toLowerCase(java.util.Locale.ROOT);
    }

    /** The name of a variable that holds a [name]'s description: {@code datePicker}. */
    static String variable(String name) {
        String v = Character.toLowerCase(name.charAt(0)) + name.substring(1);
        // a Switch cannot be described in a variable named switch, nor a Catalog in the one the set is given
        return javax.lang.model.SourceVersion.isKeyword(v) || v.equals("catalog") ? v + "Spec" : v;
    }

    static String quoted(List<String> path) {
        List<String> q = new ArrayList<>();
        for (String p : path) q.add(JsonOut.quote(p.trim()));
        return String.join(", ", q);
    }

    static String component(String pkg, String name) {
        String css = css(name);
        return "package " + pkg + ";\n"
                + "\n"
                + "import javafx.beans.property.SimpleStringProperty;\n"
                + "import javafx.beans.property.StringProperty;\n"
                + "import javafx.scene.control.Label;\n"
                + "import javafx.scene.layout.StackPane;\n"
                + "\n"
                + "/**\n"
                + " * TODO: what a " + name + " is for, in a sentence or two.\n"
                + " *\n"
                + " * <p>Inputs: {@link #textProperty()}. Outputs: none yet. Styled by {@code ." + css + "}.\n"
                + " */\n"
                + "public final class " + name + " extends StackPane {\n"
                + "    private final StringProperty text = new SimpleStringProperty(this, \"text\", \"\");\n"
                + "    private final Label label = new Label();\n"
                + "\n"
                + "    public " + name + "() {\n"
                + "        getStyleClass().add(\"" + css + "\");\n"
                + "        label.textProperty().bind(text);\n"
                + "        getChildren().add(label);\n"
                + "    }\n"
                + "\n"
                + "    public " + name + "(String text) {\n"
                + "        this();\n"
                + "        setText(text);\n"
                + "    }\n"
                + "\n"
                + "    public StringProperty textProperty() {\n"
                + "        return text;\n"
                + "    }\n"
                + "\n"
                + "    public String getText() {\n"
                + "        return text.get();\n"
                + "    }\n"
                + "\n"
                + "    public void setText(String value) {\n"
                + "        text.set(value);\n"
                + "    }\n"
                + "}\n";
    }

    static String variants(String pkg, String name, List<String> path) {
        String var = variable(name);
        return "package " + pkg + ";\n"
                + "\n"
                + "import co.vimagox.abanico.Catalog;\n"
                + "import co.vimagox.abanico.ComponentSpec;\n"
                + "import co.vimagox.abanico.VariantSet;\n"
                + "\n"
                + "/** " + name + "'s variants: every state it has, each with its inputs and outputs. Listed in META-INF/services. */\n"
                + "public final class " + name + "Variants implements VariantSet {\n"
                + "\n"
                + "    @Override\n"
                + "    public void describe(Catalog catalog) {\n"
                + "        ComponentSpec " + var + " = catalog.component(" + quoted(path) + ")\n"
                + "                .description(\"TODO: what a " + name + " is for.\");\n"
                + "\n"
                + "        " + var + ".variantWith(\"Default\", ctx -> {\n"
                + "            " + name + " node = new " + name + "();\n"
                + "            node.textProperty().bind(ctx.text(\"Text\", \"" + name + "\"));\n"
                + "            return node;\n"
                + "        }).description(\"TODO: the state it shows, and why.\");\n"
                + "    }\n"
                + "}\n";
    }

    static String test(String pkg, String name, List<String> path) {
        List<String> id = new ArrayList<>();
        for (String p : path) id.add(p.trim());
        return "package " + pkg + ";\n"
                + "\n"
                + "import co.vimagox.abanico.Catalog;\n"
                + "import co.vimagox.abanico.VariantContext;\n"
                + "import co.vimagox.abanico.VariantSpec;\n"
                + "import co.vimagox.abanico.check.FxStarter;\n"
                + "import org.junit.Test;\n"
                + "\n"
                + "import static org.junit.Assert.assertEquals;\n"
                + "\n"
                + "public class " + name + "Test {\n"
                + "\n"
                + "    @Test\n"
                + "    public void showsTheTextItIsGiven() throws Exception {\n"
                + "        VariantSpec variant = new Catalog().add(new " + name + "Variants()).findVariant(" + JsonOut.quote(String.join("/", id) + "/Default")
                + ");\n"
                + "        " + name + " node = FxStarter.call(() -> (" + name + ") variant.create(new VariantContext(variant).preset(\"Text\", \"Hello\")), 30);\n"
                + "        assertEquals(\"Hello\", node.getText());\n"
                + "    }\n"
                + "}\n";
    }
}
