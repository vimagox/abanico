package co.vimagox.abanico;

import javafx.beans.property.Property;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * One input of a variant: a named value the variant reads (usually binds to), which Abanico shows as a control that changes it. A text, a
 * boolean, a whole or a decimal number (in a range or not), one of a few choices, or a colour. Made by a {@link VariantContext}.
 *
 * <p>The value lives in {@link #property()}: the variant's own node property, when the input was made from one
 * ({@link VariantContext#input(String, Property)}), or a property the context made.
 *
 * @param <T> the type of the property's value ({@code Number} for whole and decimal numbers, as JavaFX has them)
 */
public final class Input<T> {

    /** What sort of value an input holds, which decides its control. */
    public enum Kind {
        TEXT, BOOLEAN, INTEGER, NUMBER, CHOICE, COLOR,
        /** A value Abanico has no control for: shown, not changed. */
        OTHER
    }

    private final String name;
    private final Kind kind;
    private final Property<T> property;
    private final T initial;
    private final List<T> options;
    private final double min;
    private final double max;
    private String description;

    Input(String name, Kind kind, Property<T> property, List<? extends T> options, double min, double max) {
        this.name = Objects.requireNonNull(name, "name");
        this.kind = Objects.requireNonNull(kind, "kind");
        this.property = Objects.requireNonNull(property, "property");
        this.initial = property.getValue();
        this.options = options == null ? Collections.<T>emptyList() : Collections.unmodifiableList(new ArrayList<T>(options));
        this.min = min;
        this.max = max;
    }

    public String name() {
        return name;
    }

    public Kind kind() {
        return kind;
    }

    /** The value's property: bind to it, or listen to it. */
    public Property<T> property() {
        return property;
    }

    public T get() {
        return property.getValue();
    }

    /** Sets the value. Throws when a bound property cannot be set. */
    public void set(T value) {
        property.setValue(value);
    }

    /**
     * Sets the value from [value] of any usual type: a number for a number, the name of a choice (or the text it shows), a colour's web name
     * ({@code #FF8A3D}, {@code orange}), {@code "true"}. For a value that comes as text or JSON (a command line, a test, an agent).
     */
    @SuppressWarnings("unchecked")
    public void setValue(Object value) {
        property.setValue((T) convert(value));
    }

    /** Puts the value back to what it was when the input was made. */
    public void reset() {
        if (!property.isBound()) property.setValue(initial);
    }

    /** The value it was made with. */
    public T initial() {
        return initial;
    }

    /** What it can be, for a choice; empty for any other kind. */
    public List<T> options() {
        return options;
    }

    /** The least value of a number, or {@code -Infinity} when it has none. */
    public double min() {
        return min;
    }

    /** The greatest value of a number, or {@code Infinity} when it has none. */
    public double max() {
        return max;
    }

    /** Whether a number has a least and a greatest value (a slider can change it). */
    public boolean bounded() {
        return !Double.isInfinite(min) && !Double.isInfinite(max);
    }

    /** What the input changes, in a few words; {@code null} for none. Shown as the control's tooltip. */
    public String description() {
        return description;
    }

    public Input<T> description(String description) {
        this.description = description;
        return this;
    }

    /** The value as text: a choice's name, a colour's {@code #RRGGBB}, a number as it is. */
    public String text() {
        return text(get());
    }

    static String text(Object value) {
        if (value == null) return "";
        if (value instanceof Color) {
            Color c = (Color) value;
            String hex = String.format("#%02X%02X%02X", Math.round(c.getRed() * 255), Math.round(c.getGreen() * 255), Math.round(c.getBlue() * 255));
            return c.getOpacity() < 1 ? hex + String.format("%02X", Math.round(c.getOpacity() * 255)) : hex;
        }
        if (value instanceof Double || value instanceof Float) {
            double d = ((Number) value).doubleValue();
            if (d == Math.rint(d) && !Double.isInfinite(d)) return String.valueOf((long) d);
        }
        return String.valueOf(value);
    }

    private Object convert(Object value) {
        switch (kind) {
            case TEXT:
                return value == null ? null : String.valueOf(value);
            case BOOLEAN:
                if (value instanceof Boolean) return value;
                if (value != null && ("true".equalsIgnoreCase(value.toString()) || "false".equalsIgnoreCase(value.toString()))) {
                    return Boolean.valueOf(value.toString());
                }
                throw new IllegalArgumentException(name + " is true or false, not " + value);
            case INTEGER:
                return clamp(number(value).intValue());
            case NUMBER:
                return clamp(number(value).doubleValue());
            case CHOICE:
                for (T option : options) {
                    if (Objects.equals(option, value)) return option;
                }
                for (T option : options) {
                    String s = String.valueOf(value);
                    if (String.valueOf(option).equalsIgnoreCase(s) || (option instanceof Enum && ((Enum<?>) option).name().equalsIgnoreCase(s))) {
                        return option;
                    }
                }
                throw new IllegalArgumentException(name + " is one of " + options + ", not " + value);
            case COLOR:
                if (value instanceof Color) return value;
                if (value == null) return null;
                return Color.web(value.toString());
            default:
                return value;
        }
    }

    private Number number(Object value) {
        if (value instanceof Number) return (Number) value;
        try {
            return Double.valueOf(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(name + " is a number, not " + value);
        }
    }

    private Number clamp(int v) {
        return (int) Math.max(Math.max(min, Integer.MIN_VALUE), Math.min(Math.min(max, Integer.MAX_VALUE), v));
    }

    private Number clamp(double v) {
        return Math.max(min, Math.min(max, v));
    }

    @Override
    public String toString() {
        return name + " = " + text();
    }
}
