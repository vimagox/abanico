package co.vimagox.abanico.app;

import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.scene.Node;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** A window's plugins: each with a host of its own, run so that what one throws is printed and the others go on. */
final class Plugins {
    private final AbanicoWindow window;
    private final List<Plugin> list;
    private final Map<Plugin, PluginHost> hosts = new IdentityHashMap<>();

    Plugins(AbanicoWindow window, List<Plugin> list) {
        this.window = window;
        this.list = Collections.unmodifiableList(new ArrayList<>(list));
        for (Plugin p : list) hosts.put(p, new Host(p));
        for (Plugin p : list) {
            try {
                p.init(hosts.get(p));
            } catch (Throwable t) {
                report(p, "init", t);
            }
        }
    }

    List<Plugin> list() {
        return list;
    }

    PluginHost host(Plugin p) {
        return hosts.get(p);
    }

    /** Each plugin's toolbar tool, in order. */
    List<Node> toolbar() {
        List<Node> tools = new ArrayList<>();
        for (Plugin p : list) {
            try {
                Node tool = p.toolbar(hosts.get(p));
                if (tool != null) tools.add(tool);
            } catch (Throwable t) {
                report(p, "toolbar", t);
            }
        }
        return tools;
    }

    void apply(VariantStage stage) {
        for (Plugin p : list) {
            try {
                p.apply(stage);
            } catch (Throwable t) {
                report(p, "apply", t);
            }
        }
    }

    Node panel(Plugin p, VariantStage stage) {
        try {
            return p.panel(stage);
        } catch (Throwable t) {
            report(p, "panel", t);
            return null;
        }
    }

    void refresh() {
        for (VariantCard card : window.cards()) card.applyPlugins();
    }

    private static void report(Plugin p, String what, Throwable t) {
        System.err.println("Abanico: plugin " + p.name() + " failed in " + what);
        t.printStackTrace();
    }

    private final class Host implements PluginHost {
        private final String prefix;

        Host(Plugin p) {
            this.prefix = "plugin." + p.name() + ".";
        }

        @Override
        public void refresh() {
            Plugins.this.refresh();
        }

        @Override
        public void rebuild() {
            for (VariantCard card : window.cards()) card.rebuild();
        }

        @Override
        public List<VariantStage> stages() {
            List<VariantStage> stages = new ArrayList<>();
            for (VariantCard card : window.cards()) stages.add(card.view());
            return stages;
        }

        @Override
        public String get(String key, String fallback) {
            return window.state().get(prefix + key, fallback);
        }

        @Override
        public void put(String key, String value) {
            window.state().put(prefix + key, value);
        }

        @Override
        public ReadOnlyBooleanProperty darkProperty() {
            return window.darkProperty();
        }

        @Override
        public AbanicoWindow window() {
            return window;
        }
    }
}
