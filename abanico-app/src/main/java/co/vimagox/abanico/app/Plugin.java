package co.vimagox.abanico.app;

import javafx.scene.Node;

/**
 * Adds to Abanico: a tool in a component page's toolbar, a change to every variant's stage, a panel under every variant. Abanico's own
 * width, text size, direction, backdrop, outlines, themes and inspector are plugins too ({@code co.vimagox.abanico.app.plugins}).
 *
 * <p>Give one to {@link Abanico#plugin}, or list it in {@code META-INF/services/co.vimagox.abanico.app.Plugin} to be found. Every method is
 * called on the JavaFX thread; what one throws is printed and the others go on.
 *
 * <pre>{@code
 * public final class Zoom implements Plugin {
 *     private PluginHost host;
 *     private String zoom;
 *
 *     public String name() { return "Zoom"; }
 *
 *     public void init(PluginHost host) {
 *         this.host = host;
 *         zoom = host.get("zoom", "100%");
 *     }
 *
 *     public Node toolbar(PluginHost host) {
 *         return Tool.choice("Zoom", Arrays.asList("100%", "200%"), zoom, picked -> {
 *             zoom = picked;
 *             host.put("zoom", picked);
 *             host.refresh();
 *         });
 *     }
 *
 *     public void apply(VariantStage stage) {
 *         double scale = zoom.equals("200%") ? 2 : 1;
 *         if (stage.node() != null) { stage.node().setScaleX(scale); stage.node().setScaleY(scale); }
 *     }
 * }
 * }</pre>
 */
public interface Plugin {

    /** The plugin's name: the title of its panel, and where it keeps what it remembers. */
    String name();

    /** Called once, as the window is made, before anything else: read what was chosen last time from [host], and keep [host]. */
    default void init(PluginHost host) {
    }

    /**
     * A tool for the component page's toolbar (see {@link Tool}), or {@code null} for none. Made for each page, and again on
     * {@link AbanicoWindow#refreshPlugins()}: it shows what is chosen now.
     */
    default Node toolbar(PluginHost host) {
        return null;
    }

    /**
     * Changes a variant's stage. Called when a variant is shown or made again, and for every variant on the page on
     * {@link PluginHost#refresh()}, so it sets what it changes (also back to how it was), and adds nothing twice.
     */
    default void apply(VariantStage stage) {
    }

    /** A panel under the variant, as a tab named {@link #name()}; {@code null} for none. Made once for each variant shown. */
    default Node panel(VariantStage stage) {
        return null;
    }
}
