package co.vimagox.abanico.app;

import javafx.beans.property.ReadOnlyBooleanProperty;

import java.util.List;

/** What a {@link Plugin} can reach in the window it is part of. Each plugin has a host of its own. */
public interface PluginHost {

    /** Applies every plugin again to every variant of the page open: after a tool changes. */
    void refresh();

    /** Makes every variant of the page open again (their inputs keep their values). */
    void rebuild();

    /** The stages of the variants of the page open, in order; none on the home page. */
    List<VariantStage> stages();

    /** What the plugin keeps under [key] between runs, or [fallback]. */
    String get(String key, String fallback);

    /** Keeps [value] under [key] between runs; {@code null} forgets it. */
    void put(String key, String value);

    /** Whether the app is dark (the variants keep their own look). */
    ReadOnlyBooleanProperty darkProperty();

    /** The window. */
    AbanicoWindow window();
}
