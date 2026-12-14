package co.vimagox.abanico.app;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import co.vimagox.abanico.check.Acceptances;
import co.vimagox.abanico.check.Approvals;
import co.vimagox.abanico.check.LookPrint;
import javafx.application.Platform;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * Which components a person has accepted, which changed since (their look's {@link LookPrint} is not the one kept), and which the sidebar
 * shows: all, those not yet accepted (or changed since), a list's, or a list's not yet accepted. Off when the app was given no file
 * ({@link Abanico#accepted}). Only the workbench's own components are accepted.
 */
final class Accepting {
    static final String ALL = "All components";
    static final String NOT_YET = "Not yet accepted";
    private static final String NOT_YET_OF = ", not yet accepted";

    private final Acceptances store;
    private final Map<String, Path> listFiles;
    private final Map<String, List<String>> lists = new LinkedHashMap<>();
    private final Supplier<Catalog> catalog;
    private final State state;
    private final List<String> stylesheets;
    private final UnaryOperator<String> readFrom;
    /** Each component's look now, by id: taken a few at a time after the window opens, and again after a reload. */
    private final Map<String, String> looks = new java.util.HashMap<>();
    private int warming;
    private Runnable changed = () -> {};

    /**
     * [store]: {@code null} when acceptance is off. [stylesheets]: the components' sheets, as the variants are shown with; [readFrom]: where
     * a sheet's content is read from (its source file, when it is edited live).
     */
    Accepting(Acceptances store, Map<String, Path> listFiles, Supplier<Catalog> catalog, State state, List<String> stylesheets,
              UnaryOperator<String> readFrom) {
        this.store = store;
        this.listFiles = new LinkedHashMap<>(listFiles);
        this.catalog = catalog;
        this.state = state;
        this.stylesheets = new ArrayList<>(stylesheets);
        this.readFrom = readFrom;
        readLists();
    }

    /** [c]'s look now, taken at once. */
    String lookNow(ComponentSpec c) {
        String look = LookPrint.of(c, stylesheets, readFrom);
        looks.put(c.id(), look);
        return look;
    }

    /** Forgets the looks taken (the code or a sheet changed), and takes them again, a component a pulse, then says so. */
    void relook() {
        looks.clear();
        if (store == null) return;
        int run = ++warming;
        List<ComponentSpec> todo = new ArrayList<>();
        for (ComponentSpec c : catalog.get().components()) if (acceptable(c) && store.of(c.id()) != null) todo.add(c);
        step(todo, 0, run);
    }

    private void step(List<ComponentSpec> todo, int i, int run) {
        if (run != warming) return;
        if (i >= todo.size()) {
            if (!todo.isEmpty()) changed.run();
            return;
        }
        Platform.runLater(() -> {
            if (run != warming) return;
            try {
                if (!looks.containsKey(todo.get(i).id())) lookNow(todo.get(i));
            } catch (RuntimeException e) {
                System.err.println("Abanico: could not take the look of " + todo.get(i).id() + ": " + e);
            }
            step(todo, i + 1, run);
        });
    }

    /** Where [c] stands, with its look as last taken (none yet: as accepted); {@code null} when it cannot be accepted here. */
    Acceptances.Status status(ComponentSpec c) {
        if (!acceptable(c)) return null;
        return Acceptances.status(store.of(c.id()), looks.get(c.id()));
    }

    /** Where [c] stands, its look taken now if it was not yet. */
    Acceptances.Status statusNow(ComponentSpec c) {
        if (!acceptable(c)) return null;
        Acceptances.Acceptance a = store.of(c.id());
        if (a != null && a.look() != null && !looks.containsKey(c.id())) lookNow(c);
        return status(c);
    }

    /** The titles of [c]'s variants whose look changed since it was accepted, in order; empty when none, or when that is not known. */
    List<String> changedVariants(ComponentSpec c) {
        Acceptances.Acceptance a = of(c);
        String now = looks.get(c.id());
        return a == null || now == null ? Collections.<String>emptyList() : LookPrint.changedVariants(c, a.look(), now);
    }

    /** Whether [c]'s style sheets changed since it was accepted. */
    boolean sheetsChanged(ComponentSpec c) {
        Acceptances.Acceptance a = of(c);
        String now = looks.get(c.id());
        return a != null && now != null && LookPrint.sheetsChanged(a.look(), now);
    }

    /** Whether [c] is still to be looked at: not accepted, or changed since. */
    private boolean toLookAt(ComponentSpec c) {
        Acceptances.Status s = status(c);
        return s == Acceptances.Status.NOT_YET || s == Acceptances.Status.CHANGED;
    }

    /** Told after each change: an acceptance, a withdrawal, another view. */
    void onChange(Runnable changed) {
        this.changed = changed;
    }

    boolean on() {
        return store != null;
    }

    /** Reads the file and the lists again: they may have changed on disk. */
    void reread() {
        if (store == null) return;
        try {
            store.read();
        } catch (IOException e) {
            System.err.println("Abanico: could not read " + store.file() + ": " + e.getMessage());
        }
        readLists();
    }

    private void readLists() {
        lists.clear();
        for (Map.Entry<String, Path> e : listFiles.entrySet()) {
            try {
                lists.put(e.getKey(), Acceptances.readList(e.getValue()));
            } catch (IOException x) {
                System.err.println("Abanico: could not read the list " + e.getKey() + " (" + e.getValue() + "): " + x.getMessage());
                lists.put(e.getKey(), Collections.<String>emptyList());
            }
        }
    }

    /** What the sidebar can show, in order. */
    List<String> views() {
        List<String> views = new ArrayList<>();
        views.add(ALL);
        views.add(NOT_YET);
        for (String name : lists.keySet()) {
            views.add(name);
            views.add(name + NOT_YET_OF);
        }
        return views;
    }

    /** What the sidebar shows now. */
    String view() {
        String v = state.get("acceptView", ALL);
        return v != null && views().contains(v) ? v : ALL;
    }

    void view(String view) {
        state.put("acceptView", ALL.equals(view) ? null : view);
        changed.run();
    }

    /** Whether [c] can be accepted here: acceptance is on, and it is the workbench's own. */
    boolean acceptable(ComponentSpec c) {
        return store != null && c.library() == null;
    }

    /** [c]'s acceptance, or {@code null}. */
    Acceptances.Acceptance of(ComponentSpec c) {
        return acceptable(c) ? store.of(c.id()) : null;
    }

    boolean accepted(ComponentSpec c) {
        return of(c) != null;
    }

    /** Keeps that the person at the screen accepts [c], as it looks now. */
    void accept(ComponentSpec c) {
        if (!acceptable(c)) return;
        try {
            store.accept(c.id(), Approvals.approver(), lookNow(c));
        } catch (IOException e) {
            System.err.println("Abanico: could not write " + store.file() + ": " + e.getMessage());
        }
        changed.run();
    }

    void withdraw(ComponentSpec c) {
        if (!acceptable(c)) return;
        try {
            store.withdraw(c.id());
        } catch (IOException e) {
            System.err.println("Abanico: could not write " + store.file() + ": " + e.getMessage());
        }
        changed.run();
    }

    /** Whether the sidebar shows [c] in the view chosen. */
    boolean shown(ComponentSpec c) {
        if (store == null) return true;
        String v = view();
        if (ALL.equals(v)) return true;
        if (!inScope(c, v)) return false;
        return !v.equals(NOT_YET) && !v.endsWith(NOT_YET_OF) || toLookAt(c);
    }

    /** Whether [c] is among the components the view [v] is about: the workbench's own, or a list's. */
    private boolean inScope(ComponentSpec c, String v) {
        if (!acceptable(c)) return false;
        String list = list(v);
        return list == null || lists.get(list).contains(c.id());
    }

    /** The list the view [v] is about, or {@code null} for all the workbench's own. */
    private String list(String v) {
        String name = v.endsWith(NOT_YET_OF) ? v.substring(0, v.length() - NOT_YET_OF.length()) : v;
        return lists.containsKey(name) ? name : null;
    }

    /** How far the view's components are accepted: "3 of 27 accepted", a list's "0.1: 3 of 20 accepted", and how many changed since. */
    String progress() {
        int in = 0, done = 0, changedSince = 0;
        String v = view();
        for (ComponentSpec c : catalog.get().components()) {
            if (!inScope(c, v)) continue;
            in++;
            Acceptances.Status s = status(c);
            if (s == Acceptances.Status.CHANGED) changedSince++;
            else if (s != Acceptances.Status.NOT_YET) done++;
        }
        String list = list(v);
        return (list == null ? "" : list + ": ") + done + " of " + in + " accepted" + (changedSince == 0 ? "" : ", " + changedSince + " changed");
    }

    /** The ids a list names that the catalog does not have: a typo, or a component gone. */
    List<String> unknown(String list) {
        List<String> missing = new ArrayList<>();
        Catalog c = catalog.get();
        for (String id : lists.getOrDefault(list, Collections.<String>emptyList())) if (c.find(id) == null) missing.add(id);
        return missing;
    }

    List<String> listNames() {
        return new ArrayList<>(lists.keySet());
    }

    /**
     * The next component to look at after [current], in the view's scope: one changed since it was accepted first, then one not accepted
     * yet, each in the tree's order from [current] on and wrapping; {@code null} when none is left.
     */
    ComponentSpec next(ComponentSpec current) {
        if (store == null) return null;
        String v = view();
        List<ComponentSpec> order = inTreeOrder(catalog.get().components(), 0);
        int at = current == null ? -1 : indexOf(order, current.id());
        for (Acceptances.Status wanted : new Acceptances.Status[] {Acceptances.Status.CHANGED, Acceptances.Status.NOT_YET}) {
            for (int i = 1; i <= order.size(); i++) {
                ComponentSpec c = order.get(Math.floorMod(at + i, order.size()));
                if (c.id().equals(current == null ? null : current.id())) continue;
                if (inScope(c, v) && status(c) == wanted && !c.variants().isEmpty()) return c;
            }
        }
        return null;
    }

    /** The components left by Next to accept, the last on top: Previous goes back to them. */
    private final java.util.Deque<String> came = new java.util.ArrayDeque<>();

    /** Keeps that the person goes on from [from] to the next one, so Previous can bring them back. */
    void leaving(ComponentSpec from) {
        if (from != null) came.push(from.id());
    }

    /** The component Next to accept was last pressed on, and forgets it; {@code null} when none. */
    String back() {
        return came.isEmpty() ? null : came.pop();
    }

    /** The component of id [id] in the catalog, or {@code null}. */
    ComponentSpec find(String id) {
        return catalog.get().find(id);
    }

    /** The component Previous goes back to, without going; {@code null} when none. */
    String previous() {
        return came.peek();
    }

    private static int indexOf(List<ComponentSpec> order, String id) {
        for (int i = 0; i < order.size(); i++) if (order.get(i).id().equals(id)) return i;
        return -1;
    }

    /** [cs] as the sidebar's tree shows them: each group where its first component is, its components together. */
    static List<ComponentSpec> inTreeOrder(List<ComponentSpec> cs, int depth) {
        Map<Object, List<ComponentSpec>> children = new LinkedHashMap<>();
        for (ComponentSpec c : cs) {
            if (c.path().size() == depth + 1) children.put(c, Collections.singletonList(c));
            else children.computeIfAbsent("/" + c.path().get(depth), k -> new ArrayList<>()).add(c);
        }
        List<ComponentSpec> order = new ArrayList<>();
        for (Map.Entry<Object, List<ComponentSpec>> e : children.entrySet()) {
            if (e.getKey() instanceof ComponentSpec) order.add((ComponentSpec) e.getKey());
            else order.addAll(inTreeOrder(e.getValue(), depth + 1));
        }
        return order;
    }
}
