package co.vimagox.abanico.app.plugins;

import co.vimagox.abanico.app.Plugin;
import co.vimagox.abanico.app.PluginHost;
import co.vimagox.abanico.app.Tool;
import co.vimagox.abanico.app.VariantStage;
import javafx.scene.Node;
import javafx.scene.layout.Region;

import java.util.Arrays;
import java.util.List;

/** The width of every variant's stage: as the card gives it (Auto), or a phone's, a small window's, a tablet's, a laptop's. */
public final class Width implements Plugin {
    static final List<String> WIDTHS = Arrays.asList("Auto", "320", "480", "768", "1024");
    private PluginHost host;
    private String width = "Auto";

    @Override
    public String name() {
        return "Width";
    }

    @Override
    public void init(PluginHost host) {
        this.host = host;
        width = WIDTHS.contains(host.get("width", "Auto")) ? host.get("width", "Auto") : "Auto";
    }

    @Override
    public Node toolbar(PluginHost host) {
        return Tool.choice("Width", WIDTHS, width, picked -> {
            width(picked);
            host.refresh();
        });
    }

    /** The width chosen: {@code Auto}, or pixels. */
    public String width() {
        return width;
    }

    /** Chooses the width: {@code Auto} or one of {@code 320, 480, 768, 1024}. Kept between runs. */
    public void width(String width) {
        this.width = WIDTHS.contains(width) ? width : "Auto";
        if (host != null) host.put("width", this.width);
    }

    @Override
    public void apply(VariantStage stage) {
        if ("Auto".equals(width)) {
            stage.stage().setMinWidth(Region.USE_COMPUTED_SIZE);
            stage.stage().setPrefWidth(Region.USE_COMPUTED_SIZE);
            stage.stage().setMaxWidth(Double.MAX_VALUE);
        } else {
            double w = Double.parseDouble(width);
            stage.stage().setMinWidth(w);
            stage.stage().setPrefWidth(w);
            stage.stage().setMaxWidth(w);
        }
    }
}
