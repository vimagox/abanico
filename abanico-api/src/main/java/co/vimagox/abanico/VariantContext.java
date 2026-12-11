package co.vimagox.abanico;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.Property;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.Event;
import javafx.event.EventHandler;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * What a variant is made with: the place where it declares its <b>inputs</b> (the values it reads, which Abanico gives controls) and its
 * <b>outputs</b> (the events it fires and the values it gives, which Abanico logs). A component whose inputs and outputs are all declared is
 * one that can be checked, and moved to a library, on its own.
 *
 * <pre>{@code
 * slider.variantWith("Volume", ctx -> {
 *     Slider s = new Slider(0, 11, 5);
 *     ctx.input("Value", s.valueProperty());            // a property of its own, as an input
 *     s.disableProperty().bind(ctx.bool("Disabled", false));
 *     ctx.watch("value", s.valueProperty());            // every change, as an output
 *     return s;
 * });
 * }</pre>
 *
 * A context is made for each node of a variant. Values given beforehand ({@link #preset}) replace the ones the variant starts with: that is how
 * a rebuilt variant keeps the values it had, and how a test or a command line shows it with others.
 */
public final class VariantContext {
    /** The most outputs kept; the oldest go first. */
    public static final int OUTPUT_LIMIT = 1000;

    private final VariantSpec variant;
    private final Map<String, Object> presets = new LinkedHashMap<>();
    private final ObservableList<Input<?>> inputs = FXCollections.observableArrayList();
    private final ObservableList<Output> outputs = FXCollections.observableArrayList();
    private final List<String> outputNames = new ArrayList<>();
    private final long start = System.currentTimeMillis();
    private int count;

    /** A context of no variant in particular (a test of a component's own). */
    public VariantContext() {
        this(null);
    }

    public VariantContext(VariantSpec variant) {
        this.variant = variant;
    }

    /** The variant being made, or {@code null}. */
    public VariantSpec variant() {
        return variant;
    }

    /** Gives the input called [name] the value [value] when the variant declares it, instead of the one it starts with. */
    public VariantContext preset(String name, Object value) {
        presets.put(name, value);
        return this;
    }

    public VariantContext preset(Map<String, ?> values) {
        presets.putAll(values);
        return this;
    }

    // ----- inputs -----

    /** A text input. */
    public StringProperty text(String name, String initial) {
        return add(name, Input.Kind.TEXT, new SimpleStringProperty(initial), null, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
    }

    /** A true-or-false input. */
    public BooleanProperty bool(String name, boolean initial) {
        return add(name, Input.Kind.BOOLEAN, new SimpleBooleanProperty(initial), null, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
    }

    /** A whole number, from [min] to [max]. */
    public IntegerProperty integer(String name, int initial, int min, int max) {
        return add(name, Input.Kind.INTEGER, new SimpleIntegerProperty(initial), null, min, max);
    }

    /** A whole number, any. */
    public IntegerProperty integer(String name, int initial) {
        return add(name, Input.Kind.INTEGER, new SimpleIntegerProperty(initial), null, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
    }

    /** A decimal number, from [min] to [max]. */
    public DoubleProperty number(String name, double initial, double min, double max) {
        return add(name, Input.Kind.NUMBER, new SimpleDoubleProperty(initial), null, min, max);
    }

    /** A decimal number, any. */
    public DoubleProperty number(String name, double initial) {
        return add(name, Input.Kind.NUMBER, new SimpleDoubleProperty(initial), null, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
    }

    /** One of an enum's constants. */
    public <E extends Enum<E>> ObjectProperty<E> choice(String name, E initial) {
        return add(name, Input.Kind.CHOICE, new SimpleObjectProperty<>(initial), Arrays.asList(initial.getDeclaringClass().getEnumConstants()),
                Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
    }

    /** One of [options]. */
    public <T> ObjectProperty<T> choice(String name, T initial, List<? extends T> options) {
        if (!options.contains(initial)) throw new IllegalArgumentException(name + ": " + initial + " is not one of " + options);
        return add(name, Input.Kind.CHOICE, new SimpleObjectProperty<T>(initial), options, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
    }

    /** A colour. */
    public ObjectProperty<Color> color(String name, Color initial) {
        return add(name, Input.Kind.COLOR, new SimpleObjectProperty<>(initial), null, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
    }

    /**
     * A property the variant already has (its node's {@code textProperty()}, {@code disableProperty()}), as an input. Its kind is its value's:
     * text, true or false, a whole or a decimal number, an enum's constant, a colour; anything else is shown and not changed.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public <T> Input<T> input(String name, Property<T> property) {
        Object value = property.getValue();
        Input.Kind kind;
        List options = null;
        if (property instanceof StringProperty) kind = Input.Kind.TEXT;
        else if (property instanceof BooleanProperty) kind = Input.Kind.BOOLEAN;
        else if (property instanceof IntegerProperty) kind = Input.Kind.INTEGER;
        else if (property instanceof DoubleProperty || value instanceof Double || value instanceof Float) kind = Input.Kind.NUMBER;
        else if (value instanceof Integer || value instanceof Long) kind = Input.Kind.INTEGER;
        else if (value instanceof Enum) {
            kind = Input.Kind.CHOICE;
            options = Arrays.asList(((Enum) value).getDeclaringClass().getEnumConstants());
        } else if (value instanceof Color) kind = Input.Kind.COLOR;
        else kind = Input.Kind.OTHER;
        Input<T> input = new Input<T>(name, kind, property, options, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
        register(input);
        return input;
    }

    /** A number property the variant already has, from [min] to [max] (a slider can change it). */
    public Input<Number> input(String name, Property<Number> property, double min, double max) {
        Input.Kind kind = property instanceof IntegerProperty || property.getValue() instanceof Integer ? Input.Kind.INTEGER : Input.Kind.NUMBER;
        Input<Number> input = new Input<>(name, kind, property, null, min, max);
        register(input);
        return input;
    }

    private <P extends Property<T>, T> P add(String name, Input.Kind kind, P property, List<? extends T> options, double min, double max) {
        register(new Input<T>(name, kind, property, options, min, max));
        return property;
    }

    private void register(Input<?> input) {
        if (input(input.name()) != null) throw new IllegalArgumentException("Two inputs are called \"" + input.name() + "\"");
        if (presets.containsKey(input.name()) && !input.property().isBound()) input.setValue(presets.get(input.name()));
        inputs.add(input);
    }

    /** Its inputs, in the order declared. */
    public ObservableList<Input<?>> inputs() {
        return FXCollections.unmodifiableObservableList(inputs);
    }

    /** The input called [name], or {@code null}. */
    public Input<?> input(String name) {
        for (Input<?> i : inputs) if (i.name().equals(name)) return i;
        return null;
    }

    /** The inputs' values by name, in order: what to {@link #preset} a new context with to make the variant again as it is. */
    public Map<String, Object> values() {
        Map<String, Object> values = new LinkedHashMap<>();
        for (Input<?> i : inputs) values.put(i.name(), i.get());
        return values;
    }

    /** Puts every input back to what the variant started with. */
    public void reset() {
        for (Input<?> i : inputs) i.reset();
    }

    // ----- outputs -----

    /** An output the variant gives values to: {@code onPick(ctx.output("picked"))}. */
    public <T> Consumer<T> output(String name) {
        declare(name);
        return value -> emit(name, value);
    }

    /** An output of events: {@code button.setOnAction(ctx.handler("action"))}. Each event is logged by its type. */
    public <E extends Event> EventHandler<E> handler(String name) {
        declare(name);
        return event -> emit(name, event);
    }

    /** Logs every change of [value] as the output [name]. Returns [value]. */
    public <T, V extends ObservableValue<T>> V watch(String name, V value) {
        declare(name);
        value.addListener((o, was, now) -> emit(name, now));
        return value;
    }

    /** Logs [value] as the output [name]. */
    public void emit(String name, Object value) {
        declare(name);
        String text = value instanceof Event ? ((Event) value).getEventType().getName() : Input.text(value);
        outputs.add(new Output(name, value, text, System.currentTimeMillis() - start, ++count));
        if (outputs.size() > OUTPUT_LIMIT) outputs.remove(0, outputs.size() - OUTPUT_LIMIT);
    }

    private void declare(String name) {
        if (!outputNames.contains(name)) outputNames.add(name);
    }

    /** The outputs the variant declared (and any it emitted), in order. */
    public List<String> outputNames() {
        return Collections.unmodifiableList(outputNames);
    }

    /** What the variant put out, oldest first. */
    public ObservableList<Output> outputs() {
        return outputs;
    }

    /** What the variant put out as [name], oldest first. */
    public List<Output> outputs(String name) {
        List<Output> of = new ArrayList<>();
        for (Output o : outputs) if (o.name().equals(name)) of.add(o);
        return of;
    }
}
