package co.vimagox.abanico;

/** Something a variant put out: an event it fired or a value it gave, with when, counted from the moment its context was made. */
public final class Output {
    private final String name;
    private final Object value;
    private final String text;
    private final long millis;
    private final int number;

    Output(String name, Object value, String text, long millis, int number) {
        this.name = name;
        this.value = value;
        this.text = text;
        this.millis = millis;
        this.number = number;
    }

    /** The output's name, as the variant gave it ({@code "action"}, {@code "value"}). */
    public String name() {
        return name;
    }

    /** What was put out: the event, or the value. */
    public Object value() {
        return value;
    }

    /** The value as the log shows it: an event's type ({@code ACTION}), a value as text. */
    public String text() {
        return text;
    }

    /** Milliseconds from the context being made to this output. */
    public long millis() {
        return millis;
    }

    /** 1 for the first output of a context, 2 for the next, and so on. */
    public int number() {
        return number;
    }

    @Override
    public String toString() {
        return name + ": " + text;
    }
}
