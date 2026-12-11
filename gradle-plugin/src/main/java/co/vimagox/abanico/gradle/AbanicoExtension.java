package co.vimagox.abanico.gradle;

import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;

/**
 * {@code abanico { ... }}: what the tasks check and render with.
 *
 * <pre>
 * abanico {
 *     stylesheets.add("/acme/acme.css")
 *     approved.set("src/test/abanico")
 *     pictures.set(false)   // a library that checks its looks otherwise: abanicoCheck checks builds and accessibility only
 * }
 * </pre>
 */
public abstract class AbanicoExtension {

    /** The components' style sheets, as classpath resources ({@code /acme/acme.css}) or files. */
    public abstract ListProperty<String> getStylesheets();

    /** VariantSets to add besides those listed in {@code META-INF/services} (class names). */
    public abstract ListProperty<String> getVariantSets();

    /** Variants abanicoCheck leaves out, by the start of their ids: one that fails on purpose, to show how a failure looks. */
    public abstract ListProperty<String> getExcept();

    /** The catalog's title, in abanicoExport's site: the project's name by default. */
    public abstract Property<String> getTitle();

    /** The approved pictures' folder, from the project's. {@code src/test/abanico} by default. */
    public abstract Property<String> getApproved();

    /**
     * Whether abanicoCheck takes each variant's picture and compares it with the approved one. On by default. Off, it checks only that each
     * variant builds and keeps the accessibility rules, as {@code @AbanicoChecks(pictures = false)} does, and says "pictures: off".
     */
    public abstract Property<Boolean> getPictures();

    /** The received pictures' folder. {@code build/abanico} by default. */
    public abstract Property<String> getReceived();

    /** The width variants are laid out and pictured at. 640 by default. */
    public abstract Property<Double> getWidth();

    /** Whether the tasks run JavaFX headless (Monocle). On by default. */
    public abstract Property<Boolean> getHeadless();

    /** The Java the tasks run on: the project's toolchain by default, else the one running Gradle. Picks the JavaFX and Monocle. */
    public abstract Property<Integer> getJavaVersion();
}
