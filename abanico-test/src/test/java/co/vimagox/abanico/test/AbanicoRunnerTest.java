package co.vimagox.abanico.test;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.JUnitCore;
import org.junit.runner.Result;
import org.junit.runner.notification.Failure;
import org.junit.runner.notification.RunListener;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class AbanicoRunnerTest {
    private static final Path ROOT = Paths.get("build/runner-test");

    @Before
    @After
    public void clean() throws Exception {
        System.clearProperty("abanico.approve");
        System.clearProperty("abanico.approver");
        RunnerFixture.text = "Hello";
        if (Files.exists(ROOT)) {
            try (Stream<Path> files = Files.walk(ROOT)) {
                files.sorted(Comparator.reverseOrder()).map(Path::toFile).forEach(File::delete);
            }
        }
    }

    /** Runs the fixture; returns its result and the names of the assumptions that failed (the skipped). */
    private static Result run(List<String> skipped) {
        JUnitCore core = new JUnitCore();
        core.addListener(new RunListener() {
            @Override
            public void testAssumptionFailure(Failure failure) {
                skipped.add(failure.getDescription().getMethodName());
            }
        });
        return core.run(RunnerFixture.class);
    }

    private static List<String> failed(Result r) {
        List<String> names = new ArrayList<>();
        for (Failure f : r.getFailures()) names.add(f.getDescription().getMethodName());
        return names;
    }

    @Test
    public void eachVariantIsATest_aNewPictureWaits_andARuleOrAThrowFails() {
        List<String> skipped = new ArrayList<>();
        Result r = run(skipped);
        assertEquals(3, r.getRunCount());
        assertEquals(2, r.getFailureCount());
        assertTrue(failed(r).toString(), failed(r).contains("Fixture/Label/Broken"));
        assertTrue(failed(r).toString(), failed(r).contains("Fixture/Button/Icon only"));
        assertTrue(r.getFailures().get(0).getMessage() + r.getFailures().get(1).getMessage(),
                (r.getFailures().get(0).getMessage() + r.getFailures().get(1).getMessage()).contains("name: Button"));
        assertEquals(1, skipped.size());
        assertEquals("Fixture/Label/Plain", skipped.get(0));
    }

    @Test
    public void approvedPicturesPass_andAChangedOneFails() {
        System.setProperty("abanico.approve", "new");
        System.setProperty("abanico.approver", "Runner test");
        run(new ArrayList<>());
        assertTrue(Files.exists(ROOT.resolve("approved").resolve(co.vimagox.abanico.check.Approvals.platform()).resolve("fixture/label/plain.json")));
        System.clearProperty("abanico.approve");

        List<String> skipped = new ArrayList<>();
        Result again = run(skipped);
        assertEquals(2, again.getFailureCount());
        assertEquals(0, skipped.size());

        RunnerFixture.text = "Hello, world";
        Result changed = run(new ArrayList<>());
        assertTrue(failed(changed).toString(), failed(changed).contains("Fixture/Label/Plain"));
        String message = changed.getFailures().stream().filter(f -> f.getDescription().getMethodName().equals("Fixture/Label/Plain"))
                .findFirst().get().getMessage();
        assertTrue(message, message.contains("not the approved one"));
    }
}
