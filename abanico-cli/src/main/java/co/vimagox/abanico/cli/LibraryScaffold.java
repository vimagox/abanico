package co.vimagox.abanico.cli;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What {@code new --library} writes: a component with a style sheet of its own and a test on JavaFX alone (JUnit and TestFX), for the library
 * module; its variants and a look test, for the workbench. Two states, so the look test has something to tell apart.
 */
final class LibraryScaffold {
    private static final Pattern LIBRARY = Pattern.compile("String\\s+library\\s*\\(\\s*\\)\\s*\\{\\s*return\\s+(\"(?:[^\"\\\\]|\\\\.)*\")\\s*;");

    private LibraryScaffold() {}

    /**
     * The library's name as a Java literal, as the first of the sets [listed] that gives one says it in its source under [src]: a new set is
     * the same library's. {@code null} when none does.
     */
    static String named(Path src, List<String> listed) throws IOException {
        for (String set : listed) {
            Path file = src.resolve(set.trim().replace('.', '/') + ".java");
            if (set.trim().isEmpty() || !Files.isRegularFile(file)) continue;
            Matcher m = LIBRARY.matcher(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
            if (m.find()) return m.group(1);
        }
        return null;
    }

    static String component(String pkg, String name) {
        String css = Scaffold.css(name);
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
                + " * <p>Inputs: {@link #textProperty()}. Outputs: none yet. Styled by {@code ." + css + "}, in {@code " + css + ".css}.\n"
                + " */\n"
                + "public final class " + name + " extends StackPane {\n"
                + "    private final StringProperty text = new SimpleStringProperty(this, \"text\", \"\");\n"
                + "\n"
                + "    public " + name + "() {\n"
                + "        this(\"\");\n"
                + "    }\n"
                + "\n"
                + "    public " + name + "(String text) {\n"
                + "        getStyleClass().add(\"" + css + "\");\n"
                + "        getStylesheets().add(" + name + ".class.getResource(\"" + css + ".css\").toExternalForm());\n"
                + "        Label label = new Label();\n"
                + "        label.textProperty().bind(this.text);\n"
                + "        getChildren().add(label);\n"
                + "        setText(text);\n"
                + "    }\n"
                + "\n"
                + "    /** What it says. */\n"
                + "    public final StringProperty textProperty() {\n"
                + "        return text;\n"
                + "    }\n"
                + "\n"
                + "    public final String getText() {\n"
                + "        return text.get();\n"
                + "    }\n"
                + "\n"
                + "    public final void setText(String value) {\n"
                + "        text.set(value);\n"
                + "    }\n"
                + "}\n";
    }

    static String css(String name) {
        String css = Scaffold.css(name);
        return "/* TODO: what a " + name + " looks like. Every rule is under ." + css + ", so none reaches anything else. */\n"
                + "." + css + " {\n"
                + "    -fx-background-color: #ECEFF1;\n"
                + "    -fx-background-radius: 4;\n"
                + "    -fx-padding: 4 8 4 8;\n"
                + "}\n"
                + "." + css + " > .label {\n"
                + "    -fx-text-fill: #263238;\n"
                + "}\n"
                + "." + css + ":disabled {\n"
                + "    -fx-background-color: #F5F5F5;\n"
                + "}\n";
    }

    static String test(String pkg, String name) {
        return "package " + pkg + ";\n"
                + "\n"
                + "import javafx.scene.control.Label;\n"
                + "import org.junit.BeforeClass;\n"
                + "import org.junit.Test;\n"
                + "import org.testfx.api.FxToolkit;\n"
                + "import org.testfx.util.WaitForAsyncUtils;\n"
                + "\n"
                + "import java.util.concurrent.TimeUnit;\n"
                + "\n"
                + "import static org.junit.Assert.assertEquals;\n"
                + "\n"
                + "/** What a " + name + " does, with JavaFX alone: its look is checked in the workbench (" + name + "LookTest). */\n"
                + "public class " + name + "Test {\n"
                + "\n"
                + "    @BeforeClass\n"
                + "    public static void toolkit() throws Exception {\n"
                + "        FxToolkit.registerPrimaryStage();\n"
                + "    }\n"
                + "\n"
                + "    @Test\n"
                + "    public void showsTheTextItIsGiven() throws Exception {\n"
                + "        String shown = WaitForAsyncUtils.asyncFx(() -> {\n"
                + "            " + name + " node = new " + name + "(\"Hello\");\n"
                + "            node.setText(\"Bye\");\n"
                + "            return ((Label) node.getChildren().get(0)).getText();\n"
                + "        }).get(30, TimeUnit.SECONDS);\n"
                + "        assertEquals(\"Bye\", shown);\n"
                + "    }\n"
                + "}\n";
    }

    /** [library]: the library's name as a Java literal, or {@code null} for a set that names none. */
    static String variants(String pkg, String name, List<String> path, String library) {
        String var = Scaffold.variable(name);
        return "package " + pkg + ";\n"
                + "\n"
                + "import co.vimagox.abanico.Catalog;\n"
                + "import co.vimagox.abanico.ComponentSpec;\n"
                + "import co.vimagox.abanico.VariantSet;\n"
                + "\n"
                + "/** " + name + "'s variants: every state it has, each with its inputs and outputs. Listed in META-INF/services. */\n"
                + "public final class " + name + "Variants implements VariantSet {\n"
                + (library == null ? "" : "\n"
                        + "    /** The library's name: another workbench that has these variants from a jar shows them in a group of that name. */\n"
                        + "    @Override\n"
                        + "    public String library() {\n"
                        + "        return " + library + ";\n"
                        + "    }\n")
                + "\n"
                + "    @Override\n"
                + "    public void describe(Catalog catalog) {\n"
                + "        ComponentSpec " + var + " = catalog.component(" + Scaffold.quoted(path) + ")\n"
                + "                .description(\"TODO: what a " + name + " is for.\");\n"
                + "\n"
                + "        // ctx makes the controls of the Inputs tab: a text field, a check box\n"
                + "        " + var + ".variantWith(\"Any text\", ctx -> {\n"
                + "            " + name + " node = new " + name + "();\n"
                + "            node.textProperty().bind(ctx.text(\"Text\", \"" + name + "\"));\n"
                + "            node.disableProperty().bind(ctx.bool(\"Disabled\", false));\n"
                + "            return node;\n"
                + "        }).description(\"TODO: the state it shows, and why.\");\n"
                + "\n"
                + "        " + var + ".variant(\"Disabled\", () -> {\n"
                + "            " + name + " node = new " + name + "(\"" + name + "\");\n"
                + "            node.setDisable(true);\n"
                + "            return node;\n"
                + "        }).description(\"TODO: when it is disabled.\");\n"
                + "    }\n"
                + "}\n";
    }

    static String lookTest(String pkg, String name) {
        return "package " + pkg + ";\n"
                + "\n"
                + "import co.vimagox.abanico.check.FxStarter;\n"
                + "import co.vimagox.abanico.test.ResolvedLook;\n"
                + "import org.junit.Test;\n"
                + "\n"
                + "import java.util.LinkedHashMap;\n"
                + "import java.util.Map;\n"
                + "\n"
                + "/** How each state of a " + name + " looks, read from the styles JavaFX resolved: the same on every machine. */\n"
                + "public class " + name + "LookTest {\n"
                + "\n"
                + "    private static ResolvedLook look(boolean disabled) throws Exception {\n"
                + "        " + name + " node = FxStarter.call(() -> {\n"
                + "            " + name + " made = new " + name + "(\"Hello\");\n"
                + "            made.setDisable(disabled);\n"
                + "            return made;\n"
                + "        }, 30);\n"
                + "        return ResolvedLook.of(node);\n"
                + "    }\n"
                + "\n"
                + "    @Test\n"
                + "    public void everyStateLooksApart() throws Exception {\n"
                + "        Map<String, ResolvedLook> states = new LinkedHashMap<>();\n"
                + "        states.put(\"ready\", look(false));\n"
                + "        states.put(\"disabled\", look(true));\n"
                + "        ResolvedLook.assertLooksApart(states);       // names the two that look the same\n"
                + "    }\n"
                + "}\n";
    }
}
