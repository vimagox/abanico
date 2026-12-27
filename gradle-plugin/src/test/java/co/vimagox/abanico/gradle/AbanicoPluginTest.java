package co.vimagox.abanico.gradle;

import org.gradle.api.Project;
import org.gradle.api.tasks.JavaExec;
import org.gradle.process.CommandLineArgumentProvider;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AbanicoPluginTest {

    private static Project project() {
        Project p = ProjectBuilder.builder().build();
        p.getPluginManager().apply("co.vimagox.abanico");
        return p;
    }

    private static List<String> args(Project p, String task) {
        List<String> a = new ArrayList<>();
        for (CommandLineArgumentProvider c : ((JavaExec) p.getTasks().getByName(task)).getArgumentProviders()) {
            for (String s : c.asArguments()) a.add(s);
        }
        return a;
    }

    @Test
    public void picturesAreOnByDefault() {
        Project p = project();
        assertTrue(p.getExtensions().getByType(AbanicoExtension.class).getPictures().get());
        List<String> check = args(p, "abanicoCheck");
        assertEquals("check", check.get(0));
        assertFalse(check.toString(), check.contains("--pictures"));
    }

    @Test
    public void theLibrarysModule_reachesNew_andTheMcpServer_onlyWhenSet() {
        Project p = project();
        p.getExtensions().getExtraProperties().set("component", "Status/Pill");
        p.getExtensions().getExtraProperties().set("package", "com.acme.pill");
        assertFalse(args(p, "abanicoNew").contains("--library"));
        p.getExtensions().getByType(AbanicoExtension.class).getLibrary().set("../library");
        List<String> made = args(p, "abanicoNew");
        assertEquals(made.toString(), "../library", made.get(made.indexOf("--library") + 1));
        assertTrue(((McpScript) p.getTasks().getByName("abanicoMcp")).getArgs().get().contains("--library"));
    }

    @Test
    public void picturesOff_reachCheck_andTheMcpServer() {
        Project p = project();
        AbanicoExtension ext = p.getExtensions().getByType(AbanicoExtension.class);
        ext.getPictures().set(false);
        ext.getExcept().add("Demo/Broken");
        List<String> check = args(p, "abanicoCheck");
        int at = check.indexOf("--pictures");
        assertTrue(check.toString(), at > 0);
        assertEquals("false", check.get(at + 1));
        assertTrue(check.toString(), check.contains("Demo/Broken"));
        McpScript mcp = (McpScript) p.getTasks().getByName("abanicoMcp");
        assertTrue(mcp.getArgs().get().toString(), mcp.getArgs().get().contains("--pictures"));
    }
}
