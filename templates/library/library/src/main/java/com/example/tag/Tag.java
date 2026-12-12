package com.example.tag;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.css.PseudoClass;
import javafx.scene.control.Label;

/**
 * A short word about the state of something, in a coloured box: "Draft", "New", "Late", "Failed". The tone says how much it
 * matters; the word says what it is, so a tone is never the only way to tell.
 *
 * <p>Inputs: the text, {@link #toneProperty()}. Styled by {@code .tag}, with a pseudo-class per tone ({@code :info},
 * {@code :warning}, {@code :error}; none when neutral).
 *
 * <p>An example, to replace with your own components: it is here so the build, the checks and the look tests are green from the
 * first commit.
 */
public final class Tag extends Label {

    /** How much a tag matters. */
    public enum Tone { NEUTRAL, INFO, WARNING, ERROR }

    private static final PseudoClass INFO = PseudoClass.getPseudoClass("info");
    private static final PseudoClass WARNING = PseudoClass.getPseudoClass("warning");
    private static final PseudoClass ERROR = PseudoClass.getPseudoClass("error");

    private final ObjectProperty<Tone> tone = new SimpleObjectProperty<>(this, "tone", Tone.NEUTRAL);

    public Tag() {
        this("");
    }

    public Tag(String text) {
        this(text, Tone.NEUTRAL);
    }

    public Tag(String text, Tone tone) {
        super(text);
        getStyleClass().add("tag");
        getStylesheets().add(Tag.class.getResource("tag.css").toExternalForm());
        this.tone.addListener((o, was, now) -> showTone(now));
        setTone(tone);
        showTone(getTone());
    }

    private void showTone(Tone t) {
        pseudoClassStateChanged(INFO, t == Tone.INFO);
        pseudoClassStateChanged(WARNING, t == Tone.WARNING);
        pseudoClassStateChanged(ERROR, t == Tone.ERROR);
    }

    /** How much it matters; null is neutral. */
    public final ObjectProperty<Tone> toneProperty() {
        return tone;
    }

    public final Tone getTone() {
        return tone.get() == null ? Tone.NEUTRAL : tone.get();
    }

    public final void setTone(Tone value) {
        tone.set(value);
    }
}
