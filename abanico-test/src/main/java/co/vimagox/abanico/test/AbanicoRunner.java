package co.vimagox.abanico.test;

import co.vimagox.abanico.Catalog;
import co.vimagox.abanico.ComponentSpec;
import co.vimagox.abanico.VariantSpec;
import co.vimagox.abanico.check.Accessibility;
import co.vimagox.abanico.check.Approvals;
import co.vimagox.abanico.check.FxStarter;
import co.vimagox.abanico.check.VariantCheck;
import org.junit.AssumptionViolatedException;
import org.junit.runner.Description;
import org.junit.runner.notification.Failure;
import org.junit.runner.notification.RunNotifier;
import org.junit.runners.ParentRunner;
import org.junit.runners.model.InitializationError;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Checks every variant of a catalog as a test of its own, named by the variant's id: it builds and lays out, it keeps the accessibility rules
 * (errors fail it, warnings are printed), and its picture is the approved one. A variant with no approved picture on this platform yet is
 * skipped (an assumption), its picture left for a person to approve in Abanico.
 *
 * <pre>
 * &#64;RunWith(AbanicoRunner.class)
 * &#64;AbanicoChecks(stylesheets = "/acme/acme.css")
 * public class AcmeVariantsTest {
 *     // optional: the catalog to check (by default, Catalog.discover())
 *     public static Catalog catalog() { return new Catalog().add(new AcmeVariants()); }
 * }
 * </pre>
 *
 * {@code -Dabanico.approve=new} approves every picture that has no approval yet (to start with a library that has many variants), as
 * {@code -Dabanico.approver}. A changed picture is never approved this way: a person looks at it first.
 */
public final class AbanicoRunner extends ParentRunner<VariantSpec> {
    private final AbanicoChecks settings;
    private final List<VariantSpec> variants;
    private final VariantCheck.Options options;

    public AbanicoRunner(Class<?> test) throws InitializationError {
        super(test);
        AbanicoChecks given = test.getAnnotation(AbanicoChecks.class);
        settings = given != null ? given : Defaults.class.getAnnotation(AbanicoChecks.class);
        Catalog catalog;
        try {
            catalog = catalog(test);
        } catch (Exception e) {
            throw new InitializationError(e);
        }
        variants = new ArrayList<>();
        // the workbench's own: another library's variants are that library's to check
        for (ComponentSpec c : catalog.ownComponents()) {
            for (VariantSpec v : c.variants()) if (wanted(v.id())) variants.add(v);
        }
        List<String> sheets = new ArrayList<>();
        for (String s : settings.stylesheets()) sheets.add(resolve(s));
        options = new VariantCheck.Options().stylesheets(sheets).width(settings.width()).pictures(settings.pictures())
                .accessibility(settings.accessibility()).tolerance(settings.tolerance(), settings.maxRatio())
                .approvals(new Approvals(Paths.get(settings.approved()), Paths.get(settings.received())));
        java.util.Map<String, List<String>> themes = new java.util.LinkedHashMap<>();
        for (String t : settings.themes()) {
            int eq = t.indexOf('=');
            if (eq <= 0) throw new IllegalArgumentException("A theme is Name=/sheet.css[,/more.css], not " + t);
            List<String> urls = new ArrayList<>();
            for (String s : t.substring(eq + 1).split(",")) if (!s.trim().isEmpty()) urls.add(resolve(s.trim()));
            themes.put(t.substring(0, eq).trim(), urls);
        }
        List<Double> scales = new ArrayList<>();
        for (double s : settings.textScales()) scales.add(s);
        options.themes(themes).textScales(scales);
    }

    private static Catalog catalog(Class<?> test) throws Exception {
        try {
            Method m = test.getMethod("catalog");
            if (Modifier.isStatic(m.getModifiers()) && Catalog.class.isAssignableFrom(m.getReturnType())) {
                return FxStarter.call(() -> (Catalog) m.invoke(null), 60);
            }
        } catch (NoSuchMethodException e) {
            // the catalog found
        }
        return FxStarter.call(Catalog::discover, 60);
    }

    private boolean wanted(String id) {
        for (String prefix : settings.except()) if (id.startsWith(prefix)) return false;
        if (settings.only().length == 0) return true;
        for (String prefix : settings.only()) if (id.startsWith(prefix)) return true;
        return false;
    }

    private static String resolve(String sheet) {
        if (sheet.contains(":")) return sheet;
        String name = sheet.startsWith("/") ? sheet.substring(1) : sheet;
        URL url = Thread.currentThread().getContextClassLoader().getResource(name);
        if (url == null) throw new IllegalArgumentException("No style sheet " + sheet + " on the classpath");
        return url.toExternalForm();
    }

    @Override
    protected List<VariantSpec> getChildren() {
        return variants;
    }

    @Override
    protected Description describeChild(VariantSpec child) {
        return Description.createTestDescription(getTestClass().getJavaClass(), child.id());
    }

    @Override
    protected void runChild(VariantSpec child, RunNotifier notifier) {
        Description d = describeChild(child);
        notifier.fireTestStarted(d);
        try {
            VariantCheck.Result r = FxStarter.call(() -> VariantCheck.run(child, options), 60);
            for (Accessibility.Finding f : r.findings()) {
                if (f.level() == Accessibility.Finding.Level.WARNING) System.out.println(child.id() + ": " + f);
            }
            if (r.status() == VariantCheck.Status.NEW && approveNew()) {
                options.approvals().approve(child, Approvals.approver());
                System.out.println(child.id() + ": picture approved (new) as " + Approvals.approver());
            } else if (!r.passed()) {
                AssertionError e = new AssertionError(r.report());
                if (r.failure() != null) e.initCause(r.failure());
                notifier.fireTestFailure(new Failure(d, e));
            } else if (r.status() == VariantCheck.Status.NEW) {
                notifier.fireTestAssumptionFailed(new Failure(d, new AssumptionViolatedException(
                        "No approved picture on " + Approvals.platform() + " yet: look at it in Abanico's Checks tab and approve it ("
                                + r.receivedPicture() + ")")));
            }
        } catch (Throwable t) {
            notifier.fireTestFailure(new Failure(d, t));
        } finally {
            notifier.fireTestFinished(d);
        }
    }

    private static boolean approveNew() {
        return Arrays.asList("new", "true").contains(System.getProperty("abanico.approve", ""));
    }

    @AbanicoChecks
    private static final class Defaults {
    }
}
