package co.vimagox.abanico.check;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Which components a person has tried in the workbench and accepted as they are: a text file in the repository, one line a component,
 * {@code Controls/Buttons/FxButton = who, when}. The workbench's Accept and Withdraw write it; reviewed like any other change.
 *
 * <p>A whole component is accepted, not a variant. Accepting is a person's: no command, tool or test accepts for someone (except in a
 * temporary folder).
 */
public final class Acceptances {
    private static final String HEADER = "# The components a person tried in the workbench and accepted (Accept and Withdraw write this file).\n"
            + "# One line a component: its id = who, when. Never added by an agent or a test.\n";

    private final Path file;
    private final Map<String, Acceptance> accepted = new TreeMap<>();

    /** The acceptances kept in [file], read now; a missing file is none yet. */
    public Acceptances(Path file) throws IOException {
        this.file = file;
        read();
    }

    public Path file() {
        return file;
    }

    /** Reads the file again: it may have changed meanwhile (a pull, an edit). */
    public synchronized void read() throws IOException {
        accepted.clear();
        if (!Files.isRegularFile(file)) return;
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            Acceptance a = parse(line);
            if (a != null) accepted.put(a.component(), a);
        }
    }

    /** The acceptance of the component [id], or {@code null} when it is not accepted. */
    public synchronized Acceptance of(String id) {
        return accepted.get(id);
    }

    public synchronized boolean isAccepted(String id) {
        return accepted.containsKey(id);
    }

    /** Every acceptance, by component id. */
    public synchronized List<Acceptance> all() {
        return Collections.unmodifiableList(new ArrayList<>(accepted.values()));
    }

    /** Keeps that [by] accepted the component [id] now, and writes the file. */
    public synchronized Acceptance accept(String id, String by) throws IOException {
        read();
        String who = by == null || by.trim().isEmpty() ? "someone" : by.trim().replace(',', ' ').replace('\n', ' ');
        Acceptance a = new Acceptance(id, who, Instant.now().truncatedTo(ChronoUnit.SECONDS).toString());
        accepted.put(id, a);
        write();
        return a;
    }

    /** Takes back the acceptance of the component [id], and writes the file. */
    public synchronized void withdraw(String id) throws IOException {
        read();
        if (accepted.remove(id) != null) write();
    }

    private void write() throws IOException {
        StringBuilder b = new StringBuilder(HEADER);
        for (Acceptance a : accepted.values()) b.append(a.component()).append(" = ").append(a.by()).append(", ").append(a.at()).append('\n');
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        // written whole, then moved into place: a reader never sees half a file
        Path temp = Files.createTempFile(parent, ".accepted", ".tmp");
        try {
            Files.write(temp, b.toString().getBytes(StandardCharsets.UTF_8));
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /** [line] as an acceptance, or {@code null} for a comment, a blank line or one it cannot read. */
    static Acceptance parse(String line) {
        String t = line.trim();
        if (t.isEmpty() || t.startsWith("#")) return null;
        // the id is everything before the last " = ", so an id may hold one; the time is after the last ", "
        int eq = t.lastIndexOf(" = ");
        if (eq <= 0) return null;
        String id = t.substring(0, eq).trim();
        String rest = t.substring(eq + 3).trim();
        int comma = rest.lastIndexOf(", ");
        if (comma < 0) return new Acceptance(id, rest, "");
        return new Acceptance(id, rest.substring(0, comma).trim(), rest.substring(comma + 2).trim());
    }

    /**
     * The component ids in a list file: one a line, in order, without blank lines, {@code #} comments or repeats. A list names the
     * components to accept together (a release, a milestone); a missing file is an empty list.
     */
    public static List<String> readList(Path file) throws IOException {
        List<String> ids = new ArrayList<>();
        if (!Files.isRegularFile(file)) return ids;
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            int hash = line.indexOf('#');
            String id = (hash >= 0 ? line.substring(0, hash) : line).trim();
            if (!id.isEmpty() && !ids.contains(id)) ids.add(id);
        }
        return ids;
    }

    /** A person's acceptance of a component: who and when. */
    public static final class Acceptance {
        private final String component;
        private final String by;
        private final String at;

        public Acceptance(String component, String by, String at) {
            this.component = component;
            this.by = by;
            this.at = at;
        }

        /** The component's id. */
        public String component() {
            return component;
        }

        /** Who accepted it, as they gave their name. */
        public String by() {
            return by;
        }

        /** When, as an ISO-8601 instant (empty when the line has none). */
        public String at() {
            return at;
        }

        /** The day of {@link #at()}, {@code 2026-12-13}, or empty. */
        public String day() {
            return at.length() >= 10 ? at.substring(0, 10) : at;
        }
    }
}
