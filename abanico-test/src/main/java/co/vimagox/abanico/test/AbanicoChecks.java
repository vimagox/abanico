package co.vimagox.abanico.test;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * How {@link AbanicoRunner} checks the variants. Every value has a default, so the annotation itself can be left out.
 *
 * <pre>
 * &#64;RunWith(AbanicoRunner.class)
 * &#64;AbanicoChecks(stylesheets = "/acme/acme.css")
 * public class AcmeVariantsTest {}
 * </pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface AbanicoChecks {

    /** The components' style sheets, as classpath resources or URLs, as Abanico shows the variants with. */
    String[] stylesheets() default {};

    /** The width each variant is laid out at and pictured at. */
    double width() default 640;

    /** The folder of approved pictures, from the working folder (the module's, under Gradle). */
    String approved() default "src/test/abanico";

    /** The folder the checks put their pictures in. */
    String received() default "build/abanico";

    /** Whether pictures are taken and compared. */
    boolean pictures() default true;

    /** Whether the accessibility rules are checked. */
    boolean accessibility() default true;

    /** How far a colour channel may be off, 0 to 255. */
    int tolerance() default 8;

    /** The share of pixels that may differ. */
    double maxRatio() default 0.0005;

    /** Only the variants whose id starts with one of these; all when empty. */
    String[] only() default {};

    /** Not the variants whose id starts with one of these: one that fails on purpose, to show how a failure looks. */
    String[] except() default {};
}
