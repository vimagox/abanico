package co.vimagox.abanico;

/**
 * Describes components and their variants to a {@link Catalog}. A library registers its sets with the {@link java.util.ServiceLoader}: a file
 * {@code META-INF/services/co.vimagox.abanico.VariantSet} that names each class (which needs a public no-argument constructor), or, on the
 * module path, {@code provides co.vimagox.abanico.VariantSet with ...}. {@link Catalog#discover()} finds them all.
 *
 * <pre>{@code
 * public final class ButtonVariants implements VariantSet {
 *     public void describe(Catalog catalog) {
 *         ComponentSpec button = catalog.component("Controls", "Buttons", "FxButton")
 *             .description("A button that says what it does.");
 *         button.variant("Default", () -> new FxButton("Save"));
 *         button.variant("Disabled", () -> { FxButton b = new FxButton("Save"); b.setDisable(true); return b; })
 *               .description("Shown while the action cannot run.");
 *     }
 * }
 * }</pre>
 */
public interface VariantSet {

    /** Adds this set's components and variants to [catalog]. Called once, on the JavaFX thread, before anything is shown. */
    void describe(Catalog catalog);
}
