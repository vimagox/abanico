package co.vimagox.abanico.gradle;

import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Property;

/**
 * {@code abanico { ... }}: what the tasks check and render with.
 *
 * <pre>
 * abanico {
 *     stylesheets.add("/acme/acme.css")
 *     approved.set("src/test/abanico")
 *     pictures.set(false)   // a library that checks its looks otherwise: abanicoCheck checks builds and accessibility only
 *     themes.put("Dark", "/acme/dark.css")   // the accessibility rules in this theme too
 *     textScales.add(2.0)                    // and at twice the text size, where a text cut short warns
 *     toAccept.put("1.0", "abanico/1.0.txt")  // a list to accept; abanicoRequireAccepted fails until it is accepted
 *     requireAccepted.add("1.0")
 *     library.set("../library")              // a library's repository: abanicoNew writes components there, variants here
 * }
 * </pre>
 */
public abstract class AbanicoExtension {

    /**
     * The components' style sheets, as classpath resources ({@code /acme/acme.css}) or files.
     *
     * @return the property
     */
    public abstract ListProperty<String> getStylesheets();

    /**
     * VariantSets to add besides those listed in {@code META-INF/services} (class names).
     *
     * @return the property
     */
    public abstract ListProperty<String> getVariantSets();

    /**
     * Variants abanicoCheck leaves out, by the start of their ids: one that fails on purpose, to show how a failure looks.
     *
     * @return the property
     */
    public abstract ListProperty<String> getExcept();

    /**
     * The catalog's title, in abanicoExport's site: the project's name by default.
     *
     * @return the property
     */
    public abstract Property<String> getTitle();

    /**
     * The approved pictures' folder, from the project's. {@code src/test/abanico} by default.
     *
     * @return the property
     */
    public abstract Property<String> getApproved();

    /**
     * Whether abanicoCheck takes each variant's picture and compares it with the approved one. On by default. Off, it checks only that each
     * variant builds and keeps the accessibility rules, as {@code @AbanicoChecks(pictures = false)} does, and says "pictures: off".
     *
     * @return the property
     */
    public abstract Property<Boolean> getPictures();

    /**
     * Themes the accessibility rules are checked in too, by name: each its style sheets (classpath resources or files, comma between them),
     * added after the components' own. Contrast fails most in a dark theme.
     *
     * @return the property
     */
    public abstract MapProperty<String, String> getThemes();

    /**
     * Text sizes the accessibility rules are checked at too, as scales of the system's (1.5, 2.0); there, a text cut short is a warning.
     *
     * @return the property
     */
    public abstract ListProperty<Double> getTextScales();

    /**
     * Where a person's acceptances of components are kept (the workbench's {@code accepted(file)}), from the project's folder.
     * {@code abanico/accepted.txt} by default.
     *
     * @return the property
     */
    public abstract Property<String> getAccepted();

    /**
     * Lists of components to accept, by name: each a file of component ids, one a line (the workbench's {@code toAccept(name, file)}).
     *
     * @return the property
     */
    public abstract MapProperty<String, String> getToAccept();

    /**
     * What abanicoRequireAccepted requires accepted and unchanged: lists of {@link #getToAccept()} by name, or {@code all} for every one of
     * the workbench's own components. All, by default.
     *
     * @return the property
     */
    public abstract ListProperty<String> getRequireAccepted();

    /**
     * The library's module, from the project's folder, in a repository that is the library itself ({@code ../library}): abanicoNew, and the
     * MCP server's new_component, write a component, its style sheet and its test there, and its variants and look test in this project. Not
     * set by default: a component starts in this project, and abanicoPromote moves it to its library.
     *
     * @return the property
     */
    public abstract Property<String> getLibrary();

    /**
     * The received pictures' folder. {@code build/abanico} by default.
     *
     * @return the property
     */
    public abstract Property<String> getReceived();

    /**
     * The width variants are laid out and pictured at. 640 by default.
     *
     * @return the property
     */
    public abstract Property<Double> getWidth();

    /**
     * Whether the tasks run JavaFX headless (Monocle). On by default.
     *
     * @return the property
     */
    public abstract Property<Boolean> getHeadless();

    /**
     * The Java the tasks run on: the project's toolchain by default, else the one running Gradle. Picks the JavaFX and Monocle.
     *
     * @return the property
     */
    public abstract Property<Integer> getJavaVersion();
}
