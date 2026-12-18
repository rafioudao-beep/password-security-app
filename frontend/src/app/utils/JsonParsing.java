package app.utils;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Minimal JSON helpers for the flat responses returned by the Flask API.
 * Strings are escaped and unescaped according to the JSON spec, so passwords
 * containing quotes, backslashes or braces survive the round trip.
 */
public final class JsonParsing {

    private JsonParsing() {
    }

    /** Returns {@code value} as a quoted JSON string literal. */
    public static String quote(String value) {
        StringBuilder sb = new StringBuilder(value.length() + 2);
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"':  sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.append('"').toString();
    }

    /** Returns the string value of {@code key}, or {@code null} if it is missing. */
    public static String extractString(String json, String key) {
        if (json == null) {
            return null;
        }
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"").matcher(json);
        if (!m.find()) {
            return null;
        }
        return readString(json, m.end() - 1, null);
    }

    /** Returns the integer value of "score", or -1 if it is missing. */
    public static int extractScore(String json) {
        if (json == null) {
            return -1;
        }
        Matcher m = Pattern.compile("\"score\"\\s*:\\s*(-?\\d+)").matcher(json);
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }

    /** Returns the value of "level", or "Inconnu" if it is missing. */
    public static String extractLevel(String json) {
        String level = extractString(json, "level");
        return level != null ? level : "Inconnu";
    }

    /** Returns the strings of the "feedback" array (empty if missing). */
    public static String[] extractTips(String json) {
        List<String> tips = new ArrayList<>();
        if (json == null) {
            return new String[0];
        }
        Matcher m = Pattern.compile("\"feedback\"\\s*:\\s*\\[").matcher(json);
        if (!m.find()) {
            return new String[0];
        }
        int i = m.end();
        int[] end = new int[1];
        while (i < json.length()) {
            char c = json.charAt(i);
            if (c == ']') {
                break;
            }
            if (c == '"') {
                String tip = readString(json, i, end);
                if (tip == null) {
                    break;
                }
                tips.add(tip);
                i = end[0];
            } else {
                i++; // whitespace or comma
            }
        }
        return tips.toArray(new String[0]);
    }

    /**
     * Reads the JSON string literal whose opening quote is at {@code start}.
     * If {@code endOut} is given, stores the index just after the closing quote.
     * Returns {@code null} if the literal is malformed.
     */
    private static String readString(String json, int start, int[] endOut) {
        StringBuilder sb = new StringBuilder();
        int i = start + 1;
        while (i < json.length()) {
            char c = json.charAt(i);
            if (c == '"') {
                if (endOut != null) {
                    endOut[0] = i + 1;
                }
                return sb.toString();
            }
            if (c != '\\') {
                sb.append(c);
                i++;
                continue;
            }
            if (i + 1 >= json.length()) {
                return null;
            }
            char e = json.charAt(i + 1);
            switch (e) {
                case '"':  sb.append('"'); break;
                case '\\': sb.append('\\'); break;
                case '/':  sb.append('/'); break;
                case 'b':  sb.append('\b'); break;
                case 'f':  sb.append('\f'); break;
                case 'n':  sb.append('\n'); break;
                case 'r':  sb.append('\r'); break;
                case 't':  sb.append('\t'); break;
                case 'u':
                    if (i + 6 > json.length()) {
                        return null;
                    }
                    try {
                        sb.append((char) Integer.parseInt(json.substring(i + 2, i + 6), 16));
                    } catch (NumberFormatException ex) {
                        return null;
                    }
                    i += 4;
                    break;
                default:
                    return null;
            }
            i += 2;
        }
        return null;
    }
}
