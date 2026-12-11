package co.vimagox.abanico.app.plugins;

import co.vimagox.abanico.app.Plugin;
import co.vimagox.abanico.app.PluginHost;
import co.vimagox.abanico.app.Tool;
import co.vimagox.abanico.app.VariantStage;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;

/** Right to left: every variant as it shows in Arabic or Hebrew. */
public final class Direction implements Plugin {
    private PluginHost host;
    private boolean rightToLeft;

    @Override
    public String name() {
        return "Direction";
    }

    @Override
    public void init(PluginHost host) {
        this.host = host;
        rightToLeft = Boolean.parseBoolean(host.get("rtl", "false"));
    }

    @Override
    public Node toolbar(PluginHost host) {
        return Tool.toggle("RTL", rightToLeft, on -> {
            rightToLeft(on);
            host.refresh();
        });
    }

    public boolean rightToLeft() {
        return rightToLeft;
    }

    /** Right to left, or as the app is. Kept between runs. */
    public void rightToLeft(boolean on) {
        rightToLeft = on;
        if (host != null) host.put("rtl", String.valueOf(on));
    }

    @Override
    public void apply(VariantStage stage) {
        stage.stage().setNodeOrientation(rightToLeft ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.INHERIT);
    }
}
