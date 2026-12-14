package co.vimagox.abanico.cli;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import co.vimagox.abanico.check.Acceptances;
import co.vimagox.abanico.check.FxStarter;
import co.vimagox.abanico.check.LookPrint;

import java.io.PrintStream;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * {@code abanico accepted}: which of the workbench's own components a person accepted, which changed since (their look is not the one
 * accepted, {@link LookPrint}) and which are not yet; for every list to accept too. With {@code --require}, it fails unless every component
 * of the lists named (or {@code all} the workbench's own) is accepted and unchanged: a gate before a release. It only reads: nothing here
 * accepts a component.
 */
final class Accepted {
    private final Args args;
    private final Main main;
    private final PrintStream out;

    Accepted(Args args, Main main) {
        this.args = args;
        this.main = main;
        this.out = main.out;
    }

    int run() throws Exception {
        Acceptances store = new Acceptances(Paths.get(args.get("accepted", "abanico/accepted.txt")));
        Map<String, List<String>> lists = new LinkedHashMap<>();
        for (String l : args.all("list")) {
            int eq = l.indexOf('=');
            if (eq <= 0) throw new Args.UsageException("--list takes name=file, not " + l);
            lists.put(l.substring(0, eq), Acceptances.readList(Paths.get(l.substring(eq + 1))));
        }
        List<String> require = new ArrayList<>();
        for (String r : args.all("require")) for (String s : r.split(",")) if (!s.trim().isEmpty()) require.add(s.trim());
        for (String r : require) {
            if (!r.equals("all") && !lists.containsKey(r)) throw new Args.UsageException("--require " + r + ": no --list of that name");
        }

        Catalog catalog = main.catalog(args);
        List<String> sheets = main.options(args).stylesheets();
        ClassLoader loader = main.loader();
        // each own component's place: its look taken only where there is one to compare with
        Map<String, Acceptances.Status> status = new LinkedHashMap<>();
        // for one changed since: what changed, its variants' titles or that its style sheets did
        Map<String, String> what = new LinkedHashMap<>();
        Map<String, List<String>> variants = new LinkedHashMap<>();
        Map<String, Boolean> sheetsChanged = new LinkedHashMap<>();
        for (ComponentSpec c : catalog.ownComponents()) {
            Acceptances.Acceptance a = store.of(c.id());
            String look = a == null || a.look() == null ? null : FxStarter.call(() -> {
                Thread.currentThread().setContextClassLoader(loader);
                return LookPrint.of(c, sheets);
            }, 120);
            Acceptances.Status st = Acceptances.status(a, look);
            status.put(c.id(), st);
            if (st == Acceptances.Status.CHANGED) {
                List<String> titles = LookPrint.changedVariants(c, a.look(), look);
                variants.put(c.id(), titles);
                sheetsChanged.put(c.id(), LookPrint.sheetsChanged(a.look(), look));
                if (!titles.isEmpty()) what.put(c.id(), (titles.size() == 1 ? "the variant " : "the variants ") + String.join(", ", titles));
                else if (LookPrint.sheetsChanged(a.look(), look)) what.put(c.id(), "its style sheets");
            }
        }

        int width = 0;
        for (String id : status.keySet()) width = Math.max(width, id.length());
        for (List<String> l : lists.values()) for (String id : l) width = Math.max(width, id.length());

        Map<String, List<String>> scopes = new LinkedHashMap<>();
        if (lists.isEmpty() || require.contains("all")) scopes.put("all", new ArrayList<>(status.keySet()));
        scopes.putAll(lists);

        List<String> failures = new ArrayList<>();
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("javafx", LookPrint.version());
        List<Object> components = new ArrayList<>();
        for (Map.Entry<String, Acceptances.Status> e : status.entrySet()) {
            Map<String, Object> m = entry(e.getKey(), e.getValue(), store.of(e.getKey()));
            if (variants.containsKey(e.getKey())) {
                m.put("changedVariants", variants.get(e.getKey()));
                m.put("sheetsChanged", sheetsChanged.get(e.getKey()));
            }
            components.add(m);
        }
        json.put("components", components);
        Map<String, Object> listsJson = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> scope : scopes.entrySet()) {
            String name = scope.getKey();
            int done = 0, changed = 0;
            List<String> unknown = new ArrayList<>();
            List<String> lines = new ArrayList<>();
            for (String id : scope.getValue()) {
                Acceptances.Status s = status.get(id);
                if (s == null) {
                    unknown.add(id);
                    lines.add("  ? " + pad(id, width) + "  not in the catalog (or another library's)");
                    continue;
                }
                if (s == Acceptances.Status.CHANGED) changed++;
                else if (s != Acceptances.Status.NOT_YET) done++;
                lines.add("  " + mark(s) + " " + pad(id, width) + "  " + say(s, store.of(id), what.get(id)));
            }
            int left = scope.getValue().size() - done;
            String head = (name.equals("all") ? "The workbench's own" : name) + ": " + done + " of " + scope.getValue().size() + " accepted"
                    + (changed == 0 ? "" : ", " + changed + " changed since") + (unknown.isEmpty() ? "" : ", " + unknown.size() + " unknown");
            if (!args.flag("json")) {
                out.println(head);
                for (String l : lines) out.println(l);
            }
            if (require.contains(name) && left > 0) failures.add(name + ": " + left + " not accepted, changed since or unknown");
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("ids", scope.getValue());
            m.put("accepted", done);
            m.put("changed", changed);
            m.put("unknown", unknown);
            listsJson.put(name, m);
        }
        json.put("lists", listsJson);
        if (args.flag("json")) {
            out.print(JsonOut.write(json));
        } else {
            out.println("Looks compared on " + LookPrint.version().replace("fx", "JavaFX ") + ". Only a person accepts, in the workbench.");
            for (String f : failures) out.println("✕ " + f);
        }
        return failures.isEmpty() ? 0 : 1;
    }

    private static Map<String, Object> entry(String id, Acceptances.Status s, Acceptances.Acceptance a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("status", s.name().toLowerCase(Locale.ROOT).replace('_', '-'));
        if (a != null) {
            m.put("by", a.by());
            m.put("at", a.at());
            if (a.look() != null) m.put("look", a.look());
        }
        return m;
    }

    private static String mark(Acceptances.Status s) {
        switch (s) {
            case ACCEPTED:
            case ACCEPTED_ELSEWHERE:
                return "✓";
            case CHANGED:
                return "~";
            default:
                return "·";
        }
    }

    private static String say(Acceptances.Status s, Acceptances.Acceptance a, String what) {
        switch (s) {
            case ACCEPTED:
                return "accepted by " + a.by() + on(a);
            case ACCEPTED_ELSEWHERE:
                return "accepted by " + a.by() + on(a) + " (its look taken on " + LookPrint.versionOf(a.look()).replace("fx", "JavaFX ")
                        + ": not compared here)";
            case CHANGED:
                return "changed since " + a.by() + " accepted it" + on(a) + (what == null ? "" : " (" + what + ")") + ": to look at again";
            default:
                return "not accepted yet";
        }
    }

    private static String pad(String id, int width) {
        StringBuilder b = new StringBuilder(id);
        while (b.length() < width) b.append(' ');
        return b.toString();
    }

    private static String on(Acceptances.Acceptance a) {
        return a.day().isEmpty() ? "" : " on " + a.day();
    }
}
