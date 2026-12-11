package co.vimagox.abanico.cli;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A command line: the command, its words, and its options ({@code --name value}, {@code --name=value}, {@code --flag}); some repeat. */
final class Args {
    /** Options that take no value. */
    private static final List<String> FLAGS = java.util.Arrays.asList("json", "dry-run", "force", "help", "headless");

    final String command;
    final List<String> words = new ArrayList<>();
    private final Map<String, List<String>> options = new LinkedHashMap<>();

    Args(String... argv) {
        String cmd = null;
        for (int i = 0; i < argv.length; i++) {
            String a = argv[i];
            if (a.startsWith("--")) {
                String name = a.substring(2), value;
                int eq = name.indexOf('=');
                if (eq >= 0) {
                    value = name.substring(eq + 1);
                    name = name.substring(0, eq);
                } else if (FLAGS.contains(name)) {
                    value = "true";
                } else {
                    if (i + 1 >= argv.length) throw new UsageException("--" + name + " needs a value");
                    value = argv[++i];
                }
                options.computeIfAbsent(name, k -> new ArrayList<>()).add(value);
            } else if (cmd == null) {
                cmd = a;
            } else {
                words.add(a);
            }
        }
        command = cmd == null ? "help" : cmd;
    }

    String get(String name, String fallback) {
        List<String> v = options.get(name);
        return v == null || v.isEmpty() ? fallback : v.get(v.size() - 1);
    }

    String required(String name) {
        String v = get(name, null);
        if (v == null || v.trim().isEmpty()) throw new UsageException(command + " needs --" + name);
        return v;
    }

    List<String> all(String name) {
        List<String> v = options.get(name);
        return v == null ? Collections.<String>emptyList() : v;
    }

    boolean flag(String name) {
        return "true".equalsIgnoreCase(get(name, "false"));
    }

    String word(int i, String what) {
        if (words.size() <= i) throw new UsageException(command + " needs " + what);
        return words.get(i);
    }

    /** {@code --set Name=value}, in order. */
    Map<String, String> sets() {
        Map<String, String> m = new LinkedHashMap<>();
        for (String s : all("set")) {
            int eq = s.indexOf('=');
            if (eq <= 0) throw new UsageException("--set takes Name=value, not " + s);
            m.put(s.substring(0, eq), s.substring(eq + 1));
        }
        return m;
    }

    /** A mistake in the command line: told to the person with the usage, exit code 2. */
    static final class UsageException extends RuntimeException {
        UsageException(String message) {
            super(message);
        }
    }
}
