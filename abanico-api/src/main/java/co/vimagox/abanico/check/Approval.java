package co.vimagox.abanico.check;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A person's approval of a variant's picture: who, when, which picture (its pixels' SHA-256), on which platform, and with which input values.
 * Kept as JSON next to the picture.
 */
public final class Approval {
    private final String variant;
    private final String by;
    private final String at;
    private final String sha256;
    private final String platform;
    private final Map<String, String> inputs;

    public Approval(String variant, String by, String at, String sha256, String platform, Map<String, String> inputs) {
        this.variant = variant;
        this.by = by;
        this.at = at;
        this.sha256 = sha256;
        this.platform = platform;
        this.inputs = Collections.unmodifiableMap(new LinkedHashMap<>(inputs));
    }

    /** The variant's id. */
    public String variant() {
        return variant;
    }

    /** Who approved it, as they gave their name. */
    public String by() {
        return by;
    }

    /** When, as an ISO-8601 instant. */
    public String at() {
        return at;
    }

    /** The approved picture's {@link Picture#sha256()}. */
    public String sha256() {
        return sha256;
    }

    /** Where the picture was made: {@link Approvals#platform()}. */
    public String platform() {
        return platform;
    }

    /** The variant's input values, as text, when its picture was made. */
    public Map<String, String> inputs() {
        return inputs;
    }

    String toJson() {
        StringBuilder b = new StringBuilder("{\n");
        field(b, "variant", variant).append(",\n");
        field(b, "approvedBy", by).append(",\n");
        field(b, "approvedAt", at).append(",\n");
        field(b, "sha256", sha256).append(",\n");
        field(b, "platform", platform).append(",\n");
        b.append("  \"inputs\": {");
        boolean first = true;
        for (Map.Entry<String, String> e : inputs.entrySet()) {
            b.append(first ? "\n" : ",\n").append("    ").append(Json.quote(e.getKey())).append(": ").append(Json.quote(e.getValue()));
            first = false;
        }
        b.append(first ? "}\n" : "\n  }\n").append("}\n");
        return b.toString();
    }

    private static StringBuilder field(StringBuilder b, String name, String value) {
        return b.append("  ").append(Json.quote(name)).append(": ").append(Json.quote(value));
    }

    @SuppressWarnings("unchecked")
    static Approval fromJson(String json) {
        Map<String, Object> m = Json.parseObject(json);
        Map<String, String> inputs = new LinkedHashMap<>();
        Object in = m.get("inputs");
        if (in instanceof Map) for (Map.Entry<String, Object> e : ((Map<String, Object>) in).entrySet()) inputs.put(e.getKey(), String.valueOf(e.getValue()));
        return new Approval(str(m, "variant"), str(m, "approvedBy"), str(m, "approvedAt"), str(m, "sha256"), str(m, "platform"), inputs);
    }

    private static String str(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v == null ? null : String.valueOf(v);
    }

    @Override
    public String toString() {
        return variant + " approved by " + by + " at " + at;
    }
}
