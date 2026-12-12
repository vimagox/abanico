package co.vimagox.abanico.cli;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import co.vimagox.abanico.VariantSpec;
import co.vimagox.abanico.check.VariantCheck;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * {@code promote --package com.acme.badge --to ../acme-library}: moves a component that is done from the workbench to its library: the
 * package's sources (but its variants, which stay to show it), resources and tests, to the same places in the library module.
 *
 * <p>A component is done when every variant of it passes the checks and its picture is approved on this platform (a variant that moves has
 * none). Until then promote says why it will not, and moves nothing; {@code --force} moves it anyway. {@code --dry-run} says what would move.
 */
final class Promote {
    /** A class that declares variants: it stays in the workbench. */
    static final Pattern VARIANTS = Pattern.compile("implements\\s+[^{]*\\b(VariantSet|Variant)\\b");

    private final Args args;
    private final PrintStream out;
    private final Main main;

    Promote(Args args, PrintStream out, Main main) {
        this.args = args;
        this.out = out;
        this.main = main;
    }

    int run() throws Exception {
        String pkg = args.required("package");
        Path from = Paths.get(args.get("from", ".")).toAbsolutePath().normalize();
        Path to = Paths.get(args.required("to")).toAbsolutePath().normalize();
        String dirs = pkg.replace('.', '/');
        boolean dry = args.flag("dry-run"), force = args.flag("force");

        List<Path[]> moves = new ArrayList<>();
        List<Path> staying = new ArrayList<>();
        for (String root : new String[] {"src/main/java", "src/main/resources", "src/test/java", "src/test/resources"}) {
            Path dir = from.resolve(root).resolve(dirs);
            if (!Files.isDirectory(dir)) continue;
            try (Stream<Path> files = Files.walk(dir)) {
                for (Path f : files.filter(Files::isRegularFile).collect(Collectors.toList())) {
                    if (root.equals("src/main/java") && f.toString().endsWith(".java")
                            && VARIANTS.matcher(new String(Files.readAllBytes(f), StandardCharsets.UTF_8)).find()) {
                        staying.add(f);
                        continue;
                    }
                    moves.add(new Path[] {f, to.resolve(from.relativize(f))});
                }
            }
        }
        if (moves.isEmpty()) {
            out.println("Nothing of " + pkg + " to move in " + from);
            return 1;
        }

        List<String> why = done(pkg);
        if (!why.isEmpty()) {
            out.println((!force ? "Not done, so not moved: " : dry ? "Not done (with --force it would move): " : "Not done, moved anyway (--force): ")
                    + pkg);
            for (String w : why) out.println("  " + w);
            if (!force) {
                out.println("Fix them, have a person approve the pictures in Abanico's Checks tab, and promote again (or --force).");
                return 1;
            }
        }
        for (Path[] m : moves) {
            if (Files.exists(m[1])) {
                out.println(m[1] + " is there already: nothing moved");
                return 1;
            }
        }
        out.println((dry ? "Would move" : "Moving") + " " + moves.size() + " files of " + pkg + " to " + to + ":");
        for (Path[] m : moves) {
            out.println("  " + from.relativize(m[0]));
            if (dry) continue;
            Files.createDirectories(m[1].getParent());
            Files.move(m[0], m[1]);
        }
        if (!dry) for (Path[] m : moves) removeEmpty(m[0].getParent(), from);
        if (!staying.isEmpty()) {
            out.println("The variants stay in the workbench, to show it" + (dry ? "" : ", and now need the library: add it to the workbench's dependencies") + ":");
            for (Path s : staying) out.println("  " + from.relativize(s));
        }
        return 0;
    }

    /** Why the package's component is not done yet: none when every variant passes and is approved. */
    private List<String> done(String pkg) throws Exception {
        List<String> why = new ArrayList<>();
        Catalog catalog = main.catalog(args);
        List<String> ids = new ArrayList<>();
        // the workbench's own: another library's components are never moved from here
        for (ComponentSpec c : catalog.ownComponents()) {
            for (VariantSpec v : c.variants()) {
                Class<?> source = v.source();
                // described in the package, or one under it
                if (source != null && source.getName().startsWith(pkg + ".")) {
                    ids.add(v.id());
                }
            }
        }
        if (ids.isEmpty()) {
            why.add("no variants on the classpath are described in " + pkg + ": a component is promoted once it has been shown and checked");
            return why;
        }
        for (VariantCheck.Result r : main.checks(args, ids)) {
            if (!r.passed()) why.add(r.report().replace("\n", "\n    "));
            else if (r.spec().picture() && r.status() != VariantCheck.Status.APPROVED) {
                why.add(r.spec().id() + ": its picture is " + (r.status() == VariantCheck.Status.NEW ? "not approved yet" : "not taken"));
            }
        }
        return why;
    }

    private static void removeEmpty(Path dir, Path stop) throws IOException {
        for (Path d = dir; d != null && d.startsWith(stop) && !d.equals(stop); d = d.getParent()) {
            if (!Files.isDirectory(d)) continue;
            try (Stream<Path> in = Files.list(d)) {
                if (in.findAny().isPresent()) return;
            }
            Files.delete(d);
        }
    }
}
