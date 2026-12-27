package co.vimagox.abanico.samples.badge;

import co.vimagox.abanico.Variant;
import javafx.scene.Node;
import javafx.scene.layout.VBox;

/** A variant as a class of its own: the Source tab shows its getComponent. */
public class BadgeLong implements Variant {

    @Override
    public String getTitle() {
        return "A long label";
    }

    @Override
    public String getDescription() {
        return "A badge never wraps: in a narrow place it ends with an ellipsis.";
    }

    @Override
    public Node getComponent() {
        Badge wide = new Badge("Waiting for the second reading", Badge.Tone.WARNING);
        Badge narrow = new Badge("Waiting for the second reading", Badge.Tone.WARNING);
        narrow.setMaxWidth(140);
        return new VBox(8, wide, narrow);
    }

    @Override
    public int getMinHeight() {
        return 90;
    }
}
