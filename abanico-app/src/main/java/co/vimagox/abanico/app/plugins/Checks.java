package co.vimagox.abanico.app.plugins;

import co.vimagox.abanico.VariantSpec;
import co.vimagox.abanico.app.Plugin;
import co.vimagox.abanico.app.VariantStage;
import co.vimagox.abanico.check.Accessibility;
import co.vimagox.abanico.check.Approval;
import co.vimagox.abanico.check.Approvals;
import co.vimagox.abanico.check.Picture;
import co.vimagox.abanico.check.VariantCheck;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * The Checks tab: where a variant stands against its approved picture (the checks make the pictures; see {@code abanico-test}), the
 * approved, received and diff pictures side by side, the accessibility rules it breaks as it is shown now, and Approve, which keeps the
 * received picture as the approved one with who approved it and when. Given folders by {@code Abanico.create().checks(...)}.
 */
public final class Checks implements Plugin {
    private final Approvals approvals;
    private final int tolerance;
    private final double maxRatio;

    /** [approvals]: where the pictures are; {@code null} for accessibility only. */
    public Checks(Approvals approvals) {
        this(approvals, 8, 0.0005);
    }

    public Checks(Approvals approvals, int tolerance, double maxRatio) {
        this.approvals = approvals;
        this.tolerance = tolerance;
        this.maxRatio = maxRatio;
    }

    @Override
    public String name() {
        return "Checks";
    }

    /** Where the pictures are kept, or {@code null}. */
    public Approvals approvals() {
        return approvals;
    }

    @Override
    public Node panel(VariantStage stage) {
        Panel panel = new Panel(stage);
        panel.refresh();
        return panel;
    }

    /** One variant's checks. */
    final class Panel extends VBox {
        private final VariantStage stage;
        private final Label status = new Label();
        private final Button approve = new Button();
        private final VBox findings = new VBox(4);
        private final VBox pictures = new VBox(8);

        Panel(VariantStage stage) {
            super(10);
            this.stage = stage;
            getStyleClass().add("abanico-checks");
            status.getStyleClass().add("abanico-check-status");
            status.setWrapText(true);
            status.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(status, Priority.ALWAYS);
            approve.getStyleClass().add("abanico-toggle");
            approve.setText("Approve as " + Approvals.approver());
            approve.setOnAction(e -> approve());
            Button again = new Button("Refresh");
            again.getStyleClass().add("abanico-link");
            again.setOnAction(e -> refresh());
            HBox head = new HBox(10, status, approve, again);
            head.setAlignment(Pos.CENTER_LEFT);
            getChildren().addAll(head, findings, pictures);
            // read again each time the tab is opened: the inputs, or the checks, may have changed meanwhile
            sceneProperty().addListener((o, was, now) -> {
                if (now != null && was == null) refresh();
            });
        }

        VariantSpec spec() {
            return stage.variant();
        }

        void refresh() {
            showFindings();
            showPictures();
        }

        private void showFindings() {
            findings.getChildren().clear();
            if (stage.node() == null) return;
            List<Accessibility.Finding> found = Accessibility.check(stage.node(), spec().allowed());
            if (found.isEmpty()) {
                findings.getChildren().add(line("No accessibility rule broken" + (spec().allowed().isEmpty() ? ""
                        : " (allowed to break: " + String.join(", ", spec().allowed()) + ")"), "abanico-check-ok"));
                return;
            }
            for (Accessibility.Finding f : found) {
                findings.getChildren().add(line((f.level() == Accessibility.Finding.Level.ERROR ? "✕ " : "! ") + f.rule() + ": " + f.where() + " "
                        + f.message(), f.level() == Accessibility.Finding.Level.ERROR ? "abanico-check-error" : "abanico-check-warning"));
            }
        }

        private void showPictures() {
            pictures.getChildren().clear();
            approve.setVisible(false);
            approve.setManaged(false);
            setStatus("", null);
            String library = spec().component().library();
            if (library != null) {
                // shown here to look at and try: its pictures and their approval are its own library's
                setStatus("A variant of the library " + library + ", shown to look at and try: its pictures are checked and approved in "
                        + "that library, not here. The rules it breaks as shown now are below.", null);
                return;
            }
            if (approvals == null) {
                setStatus("Pictures are not kept: give Abanico.create().checks(\"src/test/abanico\", \"build/abanico\") the folders of the checks.",
                        null);
                return;
            }
            if (!spec().picture()) {
                setStatus("This variant's picture is not compared (it moves).", null);
                return;
            }
            try {
                VariantCheck.Status s = approvals.status(spec(), tolerance, maxRatio);
                Approval approval = approvals.approval(spec());
                String platform = approvals.platformName();
                switch (s) {
                    case NOT_TAKEN:
                        setStatus("No picture on " + platform + " yet: run the checks (./gradlew test), then Refresh.", "abanico-check-new");
                        break;
                    case NEW:
                        setStatus("Not approved on " + platform + ". Look at the received picture: if it is right, approve it.", "abanico-check-new");
                        offerApproval();
                        break;
                    case APPROVED:
                        setStatus("Approved by " + approval.by() + ", " + day(approval.at()) + " (" + platform + ").", "abanico-check-ok");
                        break;
                    default:
                        setStatus("Changed since " + approval.by() + " approved it, " + day(approval.at()) + ". If the new picture is right, approve it.",
                                "abanico-check-error");
                        offerApproval();
                }
                picture("Approved", approvals.approvedPicture(spec()));
                picture("Received", approvals.receivedPicture(spec()));
                if (s == VariantCheck.Status.CHANGED) {
                    Path diff = approvals.diffPicture(spec());
                    if (!Files.exists(diff)) {
                        Picture.read(approvals.receivedPicture(spec())).diff(Picture.read(approvals.approvedPicture(spec())), tolerance).write(diff);
                    }
                    picture("What differs", diff);
                }
            } catch (Exception e) {
                setStatus("Could not read the pictures: " + e, "abanico-check-error");
            }
        }

        private void offerApproval() {
            approve.setVisible(true);
            approve.setManaged(true);
        }

        private void approve() {
            try {
                approvals.approve(spec(), Approvals.approver());
            } catch (Exception e) {
                setStatus("Could not approve: " + e.getMessage(), "abanico-check-error");
                return;
            }
            refresh();
        }

        private void setStatus(String text, String kind) {
            status.setText(text);
            status.getStyleClass().removeAll("abanico-check-ok", "abanico-check-new", "abanico-check-error");
            if (kind != null) status.getStyleClass().add(kind);
        }

        private void picture(String title, Path file) {
            if (!Files.exists(file)) return;
            Label name = new Label(title);
            name.getStyleClass().add("abanico-muted");
            Image image = new Image(file.toUri().toString());
            ImageView view = new ImageView(image);
            view.setPreserveRatio(true);
            // as it is, pixel for pixel, unless the panel is narrower
            VBox box = new VBox(4, name, view);
            box.widthProperty().addListener((o, was, now) -> {
                double room = now.doubleValue() - box.getPadding().getLeft() - box.getPadding().getRight();
                view.setFitWidth(image.getWidth() > room && room > 0 ? room : 0);
            });
            box.getStyleClass().add("abanico-check-picture");
            box.setUserData(title);
            pictures.getChildren().add(box);
        }

        /** The titles of the pictures shown. */
        List<String> pictureTitles() {
            List<String> t = new java.util.ArrayList<>();
            for (Node n : pictures.getChildren()) t.add((String) n.getUserData());
            return t;
        }

        String statusText() {
            return status.getText();
        }

        Button approveButton() {
            return approve;
        }
    }

    private static Label line(String text, String kind) {
        Label l = new Label(text);
        l.setWrapText(true);
        l.setMaxWidth(Double.MAX_VALUE);
        l.setMinHeight(Region.USE_PREF_SIZE);
        l.getStyleClass().add(kind);
        return l;
    }

    private static String day(String instant) {
        return instant == null ? "?" : instant.length() >= 10 ? instant.substring(0, 10) : instant;
    }
}
