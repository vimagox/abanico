package co.vimagox.abanico.app.plugins;

import co.vimagox.abanico.app.Plugin;
import co.vimagox.abanico.app.PluginHost;
import co.vimagox.abanico.app.Tool;
import co.vimagox.abanico.app.VariantStage;
import javafx.scene.Node;
import javafx.scene.text.Font;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The stage's font size, larger than the system's, as a person who reads with larger text has it: a component that sizes in {@code em} grows
 * with it, and one with sizes in pixels shows where it does not.
 */
public final class TextSize implements Plugin {
    static final List<String> SIZES = Arrays.asList("100%", "125%", "150%", "200%");
    private PluginHost host;
    private String size = "100%";

    @Override
    public String name() {
        return "Text size";
    }

    @Override
    public void init(PluginHost host) {
        this.host = host;
        size = SIZES.contains(host.get("size", "100%")) ? host.get("size", "100%") : "100%";
    }

    @Override
    public Node toolbar(PluginHost host) {
        return Tool.choice("Text", SIZES, size, picked -> {
            size(picked);
            host.refresh();
        });
    }

    /** The text size chosen: {@code 100%}, {@code 125%}, {@code 150%} or {@code 200%}. */
    public String size() {
        return size;
    }

    /** Chooses the text size. Kept between runs. */
    public void size(String size) {
        this.size = SIZES.contains(size) ? size : "100%";
        if (host != null) host.put("size", this.size);
    }

    @Override
    public void apply(VariantStage stage) {
        double scale = Double.parseDouble(size.replace("%", "")) / 100;
        stage.style("font-size", scale == 1 ? null
                : String.format(Locale.ROOT, "-fx-font-size: %.1fpx", Font.getDefault().getSize() * scale));
    }
}
