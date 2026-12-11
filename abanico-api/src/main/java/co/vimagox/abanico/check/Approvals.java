package co.vimagox.abanico.check;

import co.vimagox.abanico.VariantSpec;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Where the variants' pictures are kept: the <b>approved</b> ones (in the sources, under version control) and the ones the checks last made,
 * <b>received</b> (in the build). Text is drawn a little differently on each system and JavaFX version, so each has a folder of its own
 * ({@link #platform()}): {@code <approved>/mac-fx21/samples/status/badge/tones.png}, and its approval next to it as {@code tones.json}.
 *
 * <p>A picture is approved by copying the received one to the approved folder with a record of who, when, and which pixels: in Abanico's
 * Checks tab, or with {@link #approve}.
 */
public final class Approvals {
    private final Path approved;
    private final Path received;
    private final String platform;

    /** [approved]: the folder of approved pictures (say {@code src/test/abanico}); [received]: where the checks put theirs. */
    public Approvals(Path approved, Path received) {
        this(approved, received, platform());
    }

    public Approvals(Path approved, Path received, String platform) {
        this.approved = approved.toAbsolutePath().normalize();
        this.received = received.toAbsolutePath().normalize();
        this.platform = platform;
    }

    /** This system and JavaFX: {@code mac-fx21}, {@code linux-fx8}, {@code windows-fx17}. */
    public static String platform() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String name = os.contains("mac") ? "mac" : os.contains("win") ? "windows" : os.contains("linux") ? "linux" : os.replaceAll("[^a-z0-9]+", "");
        String fx = System.getProperty("javafx.runtime.version", System.getProperty("javafx.version", "0"));
        int dot = fx.indexOf('.');
        String major = (dot > 0 ? fx.substring(0, dot) : fx).replaceAll("[^0-9]", "");
        return name + "-fx" + (major.isEmpty() ? "0" : major);
    }

    public String platformName() {
        return platform;
    }

    public Path approvedRoot() {
        return approved;
    }

    public Path receivedRoot() {
        return received;
    }

    /** A variant's path in these folders: each part of its id in lower case, a dash for anything else. */
    public static String file(VariantSpec spec) {
        List<String> parts = new ArrayList<>(spec.component().path());
        parts.add(spec.title());
        StringBuilder b = new StringBuilder();
        for (String p : parts) {
            String s = p.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
            if (b.length() > 0) b.append('/');
            b.append(s.isEmpty() ? "_" : s);
        }
        return b.toString();
    }

    public Path approvedPicture(VariantSpec spec) {
        return approved.resolve(platform).resolve(file(spec) + ".png");
    }

    public Path approvalFile(VariantSpec spec) {
        return approved.resolve(platform).resolve(file(spec) + ".json");
    }

    public Path receivedPicture(VariantSpec spec) {
        return received.resolve(platform).resolve(file(spec) + ".png");
    }

    /** What the checks knew of the received picture: its pixels' hash and the input values it was made with. */
    public Path receivedFile(VariantSpec spec) {
        return received.resolve(platform).resolve(file(spec) + ".json");
    }

    public Path diffPicture(VariantSpec spec) {
        return received.resolve(platform).resolve(file(spec) + ".diff.png");
    }

    /** The variant's approval on this platform, or {@code null}. */
    public Approval approval(VariantSpec spec) throws IOException {
        Path f = approvalFile(spec);
        if (!Files.exists(f) || !Files.exists(approvedPicture(spec))) return null;
        return Approval.fromJson(new String(Files.readAllBytes(f), StandardCharsets.UTF_8));
    }

    /** Keeps [picture] as the variant's received one, with the input values it was made with. Returns its file. */
    public Path receive(VariantSpec spec, Picture picture, Map<String, String> inputs) throws IOException {
        Path png = receivedPicture(spec);
        picture.write(png);
        Approval about = new Approval(spec.id(), null, Instant.now().truncatedTo(ChronoUnit.SECONDS).toString(), picture.sha256(), platform, inputs);
        Files.write(receivedFile(spec), about.toJson().getBytes(StandardCharsets.UTF_8));
        Files.deleteIfExists(diffPicture(spec));
        return png;
    }

    /** What the checks knew of the received picture, or {@code null} when there is none. */
    public Approval received(VariantSpec spec) throws IOException {
        Path f = receivedFile(spec);
        if (!Files.exists(f) || !Files.exists(receivedPicture(spec))) return null;
        return Approval.fromJson(new String(Files.readAllBytes(f), StandardCharsets.UTF_8));
    }

    /** Approves the received picture of the variant, as [by]: copies it to the approved folder with a record. */
    public Approval approve(VariantSpec spec, String by) throws IOException {
        Approval got = received(spec);
        if (got == null) throw new IOException("No picture of " + spec.id() + " received on " + platform + ": run the checks first");
        Picture picture = Picture.read(receivedPicture(spec));
        Path png = approvedPicture(spec);
        Files.createDirectories(png.getParent());
        Files.copy(receivedPicture(spec), png, StandardCopyOption.REPLACE_EXISTING);
        Approval approval = new Approval(spec.id(), by == null || by.trim().isEmpty() ? "someone" : by.trim(),
                Instant.now().truncatedTo(ChronoUnit.SECONDS).toString(), picture.sha256(), platform, got.inputs());
        Files.write(approvalFile(spec), approval.toJson().getBytes(StandardCharsets.UTF_8));
        Files.deleteIfExists(diffPicture(spec));
        return approval;
    }

    /**
     * Where the received picture stands against the approved one, from the files alone (as the checks left them): {@code NOT_TAKEN} when
     * there is no received picture.
     */
    public VariantCheck.Status status(VariantSpec spec, int tolerance, double maxRatio) throws IOException {
        Approval got = received(spec);
        if (got == null) return VariantCheck.Status.NOT_TAKEN;
        Approval approval = approval(spec);
        if (approval == null) return VariantCheck.Status.NEW;
        // against the approved picture itself, not its record: a picture replaced by hand is what is compared
        Picture approvedPicture = Picture.read(approvedPicture(spec));
        if (got.sha256() != null && got.sha256().equals(approvedPicture.sha256())) return VariantCheck.Status.APPROVED;
        return Picture.read(receivedPicture(spec)).compare(approvedPicture, tolerance, maxRatio).same()
                ? VariantCheck.Status.APPROVED : VariantCheck.Status.CHANGED;
    }

    /** Takes back the variant's approval on this platform. */
    public void forget(VariantSpec spec) throws IOException {
        Files.deleteIfExists(approvedPicture(spec));
        Files.deleteIfExists(approvalFile(spec));
    }

    /** Who approves, unless told: {@code -Dabanico.approver}, else the system's user name. */
    public static String approver() {
        String by = System.getProperty("abanico.approver");
        return by != null && !by.trim().isEmpty() ? by.trim() : System.getProperty("user.name", "someone");
    }
}
