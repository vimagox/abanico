package co.vimagox.abanico.samples.badge;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.control.Label;

/** A small label for a status: a word in a pill, coloured by its {@link Tone}. Styled by {@code .badge} in samples.css. */
public final class Badge extends Label {

    /** What the badge says about the thing it labels. */
    public enum Tone { NEUTRAL, GOOD, WARNING, BAD }

    private final ObjectProperty<Tone> tone = new SimpleObjectProperty<>(this, "tone", Tone.NEUTRAL);

    public Badge(String text) {
        this(text, Tone.NEUTRAL);
    }

    public Badge(String text, Tone tone) {
        super(text);
        getStyleClass().add("badge");
        this.tone.addListener((o, was, now) -> style());
        this.tone.set(tone);
        style();
    }

    public ObjectProperty<Tone> toneProperty() {
        return tone;
    }

    public Tone getTone() {
        return tone.get();
    }

    public void setTone(Tone tone) {
        this.tone.set(tone);
    }

    private void style() {
        for (Tone t : Tone.values()) getStyleClass().remove(t.name().toLowerCase(java.util.Locale.ROOT));
        getStyleClass().add(getTone().name().toLowerCase(java.util.Locale.ROOT));
    }
}
