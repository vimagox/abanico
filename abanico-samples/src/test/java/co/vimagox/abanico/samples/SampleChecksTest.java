package co.vimagox.abanico.samples;

import co.vimagox.abanico.test.AbanicoChecks;
import co.vimagox.abanico.test.AbanicoRunner;
import org.junit.runner.RunWith;

/**
 * Every sample variant, checked: it builds, keeps the accessibility rules and is its approved picture. A picture not approved yet is skipped:
 * approve it in the samples app's Checks tab ({@code ./gradlew :abanico-samples:run}).
 */
@RunWith(AbanicoRunner.class)
@AbanicoChecks(stylesheets = "/co/vimagox/abanico/samples/samples.css", except = "Samples/Status/ProgressBar/Broken",
        themes = "Dark=/co/vimagox/abanico/samples/samples-dark.css", textScales = 2)
public class SampleChecksTest {
}
