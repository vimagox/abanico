package co.vimagox.abanico.app;

import co.vimagox.abanico.ComponentSpec;
import co.vimagox.abanico.Variant;
import co.vimagox.abanico.VariantSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The code that makes one variant's node, cut out of the file it is in: the body of the lambda given to {@code variant("Title", ...)} or
 * {@code variantWith("Title", ...)}, or of the {@code getComponent} of a variant that is a class. It reads the text, not the language, so
 * where it cannot tell which code is the variant's (a title that is not a literal, two that fit) it finds none, never another's.
 */
final class VariantCode {
    /** The code, without the indentation it has in the file. */
    final String text;
    /** Where it starts in the file's text. */
    final int start;

    private static final Pattern CALL = Pattern.compile("\\.\\s*variant(?:With)?\\s*\\(\\s*\"");
    private static final Pattern COMPONENT = Pattern.compile("\\bcomponent\\s*\\(");
    private static final Pattern LAMBDA = Pattern.compile("\\s*(?:\\w+|\\([^()]*\\))\\s*->\\s*");
    private static final Pattern GET_COMPONENT = Pattern.compile("\\bgetComponent\\s*\\([^()]*\\)[^;{}()]*\\{");
    private static final Pattern RECEIVER = Pattern.compile("(\\w+)\\s*$");

    private VariantCode(String text, int start) {
        this.text = text;
        this.start = start;
    }

    /** The code of [variant] in [file], the text of its source's file, or {@code null} when it cannot tell. */
    static VariantCode of(VariantSpec variant, String file) {
        Class<?> source = variant.source();
        if (source == null || file == null) return null;
        String code = blanked(file);
        return Variant.class.isAssignableFrom(source) ? ofClass(source, file, code) : ofCall(variant, file, code);
    }

    private static VariantCode ofClass(Class<?> cls, String file, String code) {
        if (cls.getSimpleName().isEmpty()) return null;
        Matcher named = Pattern.compile("\\b(?:class|enum|record)\\s+" + Pattern.quote(cls.getSimpleName()) + "\\b[^{]*\\{").matcher(code);
        if (!named.find()) return null;
        int end = closing(code, named.end() - 1);
        if (end < 0) return null;
        Matcher method = GET_COMPONENT.matcher(code).region(named.end(), end);
        if (!method.find()) return null;
        int open = method.end() - 1;
        if (method.find()) return null;
        return block(file, code, open);
    }

    private static VariantCode ofCall(VariantSpec variant, String file, String code) {
        List<Integer> sure = new ArrayList<>(), possible = new ArrayList<>();
        Matcher call = CALL.matcher(code);
        while (call.find()) {
            int quote = call.end() - 1;
            int after = code.indexOf('"', quote + 1) + 1;
            if (after == 0 || !variant.title().equals(unescaped(file.substring(quote + 1, after - 1)))) continue;
            while (after < code.length() && Character.isWhitespace(code.charAt(after))) after++;
            if (after >= code.length() || code.charAt(after) != ',') continue;
            List<String> path = pathBefore(call.start(), file, code);
            if (path == null) possible.add(after + 1);
            else if (path.equals(pathInItsSet(variant.component()))) sure.add(after + 1);
        }
        List<Integer> found = sure.isEmpty() ? possible : sure;
        return found.size() == 1 ? factory(file, code, found.get(0)) : null;
    }

    /** The path as its set gives it: without the library's name a library's components are put under. */
    private static List<String> pathInItsSet(ComponentSpec c) {
        return c.library() == null ? c.path() : c.path().subList(1, c.path().size());
    }

    /** The component's path the call at [dot] is made on, or {@code null} when it is not written there in literals. */
    private static List<String> pathBefore(int dot, String file, String code) {
        String before = code.substring(0, dot);
        int component = -1;
        Matcher receiver = RECEIVER.matcher(before);
        if (receiver.find()) {
            Matcher assigned = Pattern.compile("\\b" + receiver.group(1) + "\\s*=[^;=]*?\\bcomponent\\s*\\(").matcher(before);
            while (assigned.find()) component = assigned.end() - 1;
        } else {
            int statement = Math.max(before.lastIndexOf(';'), Math.max(before.lastIndexOf('{'), before.lastIndexOf('}'))) + 1;
            Matcher chained = COMPONENT.matcher(before).region(statement, dot);
            while (chained.find()) component = chained.end() - 1;
        }
        int end = component < 0 ? -1 : closing(code, component);
        if (end < 0) return null;
        List<String> path = new ArrayList<>();
        int from = component + 1;
        while (true) {
            int comma = code.indexOf(',', from);
            int to = comma < 0 || comma > end ? end : comma;
            String part = file.substring(from, to).trim();
            String blank = code.substring(from, to).trim();
            if (!blank.matches("\" *\"")) return null;
            path.add(unescaped(part.substring(1, part.length() - 1)).trim());
            if (to == end) return path;
            from = to + 1;
        }
    }

    /** The code of the factory, the argument that starts at [from]: a lambda's body, or the argument itself. */
    private static VariantCode factory(String file, String code, int from) {
        int end = from;
        for (int depth = 0; end < code.length(); end++) {
            char c = code.charAt(end);
            if (c == '(' || c == '[' || c == '{') depth++;
            else if ((c == ')' || c == ']' || c == '}') && depth-- == 0) break;
        }
        if (end == code.length()) return null;
        Matcher lambda = LAMBDA.matcher(code).region(from, end);
        int start = lambda.lookingAt() ? lambda.end() : from;
        if (code.charAt(start) == '{') return block(file, code, start);
        return cut(file, start, end);
    }

    /** What is between the brace at [open] and the one that closes it. */
    private static VariantCode block(String file, String code, int open) {
        int end = closing(code, open);
        return end < 0 ? null : cut(file, open + 1, end);
    }

    /** [file] from [start] to [end], without the blank around it, each line moved left by the indentation of the first one's line. */
    private static VariantCode cut(String file, int start, int end) {
        while (start < end && Character.isWhitespace(file.charAt(start))) start++;
        while (end > start && Character.isWhitespace(file.charAt(end - 1))) end--;
        if (start == end) return null;
        int line = file.lastIndexOf('\n', start) + 1;
        int indent = 0;
        while (file.charAt(line + indent) == ' ' || file.charAt(line + indent) == '\t') indent++;
        String[] lines = file.substring(start, end).split("\r?\n", -1);
        StringBuilder b = new StringBuilder(lines[0]);
        for (int i = 1; i < lines.length; i++) {
            int blank = 0;
            while (blank < indent && blank < lines[i].length() && Character.isWhitespace(lines[i].charAt(blank))) blank++;
            b.append('\n').append(lines[i].substring(blank));
        }
        return new VariantCode(b.toString(), start);
    }

    /** Where the bracket at [open] is closed, or -1. */
    private static int closing(String code, int open) {
        int depth = 0;
        for (int i = open; i < code.length(); i++) {
            char c = code.charAt(i);
            if (c == '(' || c == '[' || c == '{') depth++;
            else if ((c == ')' || c == ']' || c == '}') && --depth == 0) return i;
        }
        return -1;
    }

    /** [file] with its comments, and what is inside its quotes, as spaces: the same length, so a place in one is the same in the other. */
    private static String blanked(String file) {
        char[] out = file.toCharArray();
        int i = 0, n = out.length;
        while (i < n) {
            int end;
            int keep = 0;
            if (file.startsWith("//", i)) {
                end = file.indexOf('\n', i);
                if (end < 0) end = n;
            } else if (file.startsWith("/*", i)) {
                end = file.indexOf("*/", i + 2);
                end = end < 0 ? n : end + 2;
            } else if (file.startsWith("\"\"\"", i)) {
                end = i + 3;
                while (end < n && !file.startsWith("\"\"\"", end)) end += out[end] == '\\' ? 2 : 1;
                end = Math.min(n, end + 3);
                keep = 1;
            } else if (out[i] == '"' || out[i] == '\'') {
                char quote = out[i];
                end = i + 1;
                while (end < n && file.charAt(end) != quote && file.charAt(end) != '\n') end += file.charAt(end) == '\\' ? 2 : 1;
                end = Math.min(n, end + 1);
                keep = 1;
            } else {
                i++;
                continue;
            }
            for (int k = i + keep; k < end - keep; k++) if (out[k] != '\n') out[k] = ' ';
            i = end;
        }
        return new String(out);
    }

    private static String unescaped(String literal) {
        return literal.replaceAll("\\\\([\"'\\\\])", "$1");
    }
}
