package co.vimagox.abanico.app;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * What an Abanico window remembers between runs, in the user's {@link Preferences}: the component last open, the recent ones, the window's
 * place and size, and the toggles. One node per app ({@code co/vimagox/abanico/<key>}), so two apps never share it.
 */
final class State {
    static final int RECENTS = 8;

    private final Preferences prefs;

    State(String key) {
        this.prefs = Preferences.userRoot().node("co/vimagox/abanico/" + sanitize(key));
    }

    static String sanitize(String key) {
        String s = key == null ? "" : key.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9._-]+", "-");
        s = s.replaceAll("^-+|-+$", "");
        return s.isEmpty() ? "default" : s;
    }

    String get(String key, String fallback) {
        return prefs.get(key, fallback);
    }

    void put(String key, String value) {
        if (value == null) prefs.remove(key); else prefs.put(key, value);
    }

    boolean getBoolean(String key, boolean fallback) {
        return prefs.getBoolean(key, fallback);
    }

    void putBoolean(String key, boolean value) {
        prefs.putBoolean(key, value);
    }

    double getDouble(String key, double fallback) {
        return prefs.getDouble(key, fallback);
    }

    void putDouble(String key, double value) {
        prefs.putDouble(key, value);
    }

    /** The components opened last, newest first. */
    List<String> recents() {
        String s = prefs.get("recents", "");
        List<String> out = new ArrayList<>();
        for (String id : Arrays.asList(s.split("\n"))) if (!id.trim().isEmpty()) out.add(id);
        return out;
    }

    /** Puts [id] first in the recents, at most {@link #RECENTS} kept. */
    void opened(String id) {
        List<String> list = recents();
        list.remove(id);
        list.add(0, id);
        while (list.size() > RECENTS) list.remove(list.size() - 1);
        prefs.put("recents", String.join("\n", list));
    }

    void flush() {
        try {
            prefs.flush();
        } catch (BackingStoreException e) {
            // nothing to do: the state is a convenience
        }
    }

    /** Forgets everything (for tests). */
    void clear() {
        try {
            prefs.clear();
        } catch (BackingStoreException e) {
            // nothing to do
        }
    }
}
