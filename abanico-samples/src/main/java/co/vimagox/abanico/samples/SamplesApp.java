package co.vimagox.abanico.samples;

import co.vimagox.abanico.app.Abanico;

/** The samples in an Abanico window: {@code ./gradlew :abanico-samples:run}. */
public final class SamplesApp {
    private SamplesApp() {}

    public static void main(String[] args) {
        Abanico.create()
                .title("Abanico samples")
                .stylesheet("/co/vimagox/abanico/samples/samples.css")
                .sourceRoot("src/main/java")
                .launch(args);
    }
}
