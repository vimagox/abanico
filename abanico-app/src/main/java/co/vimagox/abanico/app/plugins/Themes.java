package co.vimagox.abanico.app.plugins;

import co.vimagox.abanico.app.Plugin;
import co.vimagox.abanico.app.PluginHost;
import co.vimagox.abanico.app.Tool;
import co.vimagox.abanico.app.VariantStage;
import javafx.scene.Node;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The components' themes: style sheets added after their own on every stage ({@code Abanico.create().theme("Dark", "/acme/dark.css")}).
 * "Default" is their own sheets alone. With no theme given, it has no tool.
 */
public final class Themes implements Plugin {
    public static final String DEFAULT = "Default";
    private final Map<String, List<String>> themes;
    private PluginHost host;
    private String theme = DEFAULT;

    /** [themes]: each theme's name and its style sheets' URLs, in order. */
    public Themes(Map<String, List<String>> themes) {
        this.themes = Collections.unmodifiableMap(new LinkedHashMap<>(themes));
    }

    @Override
    public String name() {
        return "Theme";
    }

    @Override
    public void init(PluginHost host) {
        this.host = host;
        String kept = host.get("theme", DEFAULT);
        theme = themes.containsKey(kept) ? kept : DEFAULT;
    }

    @Override
    public Node toolbar(PluginHost host) {
        if (themes.isEmpty()) return null;
        List<String> names = new ArrayList<>();
        names.add(DEFAULT);
        names.addAll(themes.keySet());
        return Tool.choice("Theme", names, theme, picked -> {
            theme(picked);
            host.refresh();
        });
    }

    public String theme() {
        return theme;
    }

    /** Chooses the theme by name ({@code Default}: none). Kept between runs. */
    public void theme(String theme) {
        this.theme = themes.containsKey(theme) ? theme : DEFAULT;
        if (host != null) host.put("theme", this.theme);
    }

    @Override
    public void apply(VariantStage stage) {
        List<String> sheets = new ArrayList<>(stage.stylesheets());
        if (themes.containsKey(theme)) sheets.addAll(themes.get(theme));
        if (!stage.stage().getStylesheets().equals(sheets)) stage.stage().getStylesheets().setAll(sheets);
    }
}
