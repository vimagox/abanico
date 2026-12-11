package co.vimagox.abanico.app.plugins;

import co.vimagox.abanico.app.Plugin;
import co.vimagox.abanico.app.PluginHost;
import co.vimagox.abanico.app.Tool;
import co.vimagox.abanico.app.VariantStage;
import javafx.scene.Node;

import java.util.Arrays;
import java.util.List;

/** What the variants stand on: the components' own background (their {@code .root}), white, or near black. */
public final class Backdrop implements Plugin {
    static final List<String> BACKDROPS = Arrays.asList("Default", "White", "Dark");
    private PluginHost host;
    private String backdrop = "Default";

    @Override
    public String name() {
        return "Backdrop";
    }

    @Override
    public void init(PluginHost host) {
        this.host = host;
        backdrop = BACKDROPS.contains(host.get("backdrop", "Default")) ? host.get("backdrop", "Default") : "Default";
    }

    @Override
    public Node toolbar(PluginHost host) {
        return Tool.choice("Backdrop", BACKDROPS, backdrop, picked -> {
            backdrop(picked);
            host.refresh();
        });
    }

    public String backdrop() {
        return backdrop;
    }

    /** Chooses the backdrop: {@code Default}, {@code White} or {@code Dark}. Kept between runs. */
    public void backdrop(String backdrop) {
        this.backdrop = BACKDROPS.contains(backdrop) ? backdrop : "Default";
        if (host != null) host.put("backdrop", this.backdrop);
    }

    @Override
    public void apply(VariantStage stage) {
        String css = null;
        if ("White".equals(backdrop)) css = "-fx-background-color: #FFFFFF";
        else if ("Dark".equals(backdrop)) css = "-fx-background-color: #1C1C1E";
        stage.style("backdrop", css);
    }
}
