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

    /**
     * The name of the library whose components these are, so that other workbenches can show its published variants (from a
     * {@code <name>-variants} jar, say); {@code null}, the default, says nothing. A set that names its library is another library's when
     * its class comes from a jar (a dependency): its components then show in a group of that name, after the workbench's own, to look at
     * and try, and the checks, export and promote leave them alone, as they are that library's to check. From a folder of classes (the
     * project being built: its tests, its run, abanicoCheck), the set is the workbench's own, as in the library's own workbench.
     * {@link Catalog#addLibrary} makes a set another library's wherever its class comes from.
     */
    default String library() {
        return null;
    }
}
