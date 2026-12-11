package co.vimagox.abanico.cli;

import java.util.Collection;
import java.util.Map;

/** Writes maps, lists, strings, numbers, booleans and nulls as JSON, indented. */
final class JsonOut {
    private JsonOut() {}

    static String write(Object value) {
        StringBuilder b = new StringBuilder();
        write(b, value, "");
        return b.append('\n').toString();
    }

    /** On one line, with no spaces: a message of a protocol. */
    static String compact(Object value) {
        StringBuilder b = new StringBuilder();
        write(b, value, null);
        return b.toString();
    }

    private static void write(StringBuilder b, Object v, String indent) {
        boolean pretty = indent != null;
        String nl = pretty ? "\n" : "", in = pretty ? indent + "  " : null, pad = pretty ? indent + "  " : "", end = pretty ? indent : "";
        if (v == null) {
            b.append("null");
        } else if (v instanceof Map) {
            Map<?, ?> m = (Map<?, ?>) v;
            if (m.isEmpty()) {
                b.append("{}");
                return;
            }
            b.append('{').append(nl);
            int i = 0;
            for (Map.Entry<?, ?> e : m.entrySet()) {
                b.append(pad).append(quote(String.valueOf(e.getKey()))).append(pretty ? ": " : ":");
                write(b, e.getValue(), in);
                b.append(++i < m.size() ? "," : "").append(nl);
            }
            b.append(end).append('}');
        } else if (v instanceof Collection) {
            Collection<?> c = (Collection<?>) v;
            if (c.isEmpty()) {
                b.append("[]");
                return;
            }
            b.append('[').append(nl);
            int i = 0;
            for (Object o : c) {
                b.append(pad);
                write(b, o, in);
                b.append(++i < c.size() ? "," : "").append(nl);
            }
            b.append(end).append(']');
        } else if (v instanceof Number) {
            double d = ((Number) v).doubleValue();
            if (Double.isInfinite(d) || Double.isNaN(d)) b.append("null");
            else if (d == Math.rint(d) && Math.abs(d) < 1e15) b.append((long) d);
            else b.append(v);
        } else if (v instanceof Boolean) {
            b.append(v);
        } else {
            b.append(quote(String.valueOf(v)));
        }
    }

    static String quote(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c)); else b.append(c);
            }
        }
        return b.append('"').toString();
    }
}
