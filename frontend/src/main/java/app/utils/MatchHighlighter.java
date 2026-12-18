package app.utils;

import app.services.dto.PatternMatch;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Découpe un mot de passe en segments à surligner selon les motifs trouvés par l'API. */
public final class MatchHighlighter {

    /** Morceau du mot de passe ; {@code pattern} vaut null pour le texte sans motif. */
    public record Segment(String text, String pattern) {
    }

    private MatchHighlighter() {
    }

    /**
     * Les indices de l'API comptent des points de code (comme Python), pas des unités UTF-16 :
     * un emoji compte pour un caractère.
     */
    public static List<Segment> segments(String password, List<PatternMatch> matches) {
        int length = password.codePointCount(0, password.length());
        List<PatternMatch> sorted = new ArrayList<>(matches);
        sorted.sort(Comparator.comparingInt(PatternMatch::i));

        List<Segment> segments = new ArrayList<>();
        int position = 0; // en points de code
        for (PatternMatch m : sorted) {
            boolean valid = m.i() >= position && m.i() <= m.j() && m.j() < length;
            if (!valid || "bruteforce".equals(m.pattern())) {
                continue;
            }
            addPlain(segments, slice(password, position, m.i()));
            segments.add(new Segment(slice(password, m.i(), m.j() + 1), m.pattern()));
            position = m.j() + 1;
        }
        addPlain(segments, slice(password, position, length));
        return segments;
    }

    private static String slice(String text, int fromCodePoint, int toCodePoint) {
        int from = text.offsetByCodePoints(0, fromCodePoint);
        int to = text.offsetByCodePoints(0, toCodePoint);
        return text.substring(from, to);
    }

    private static void addPlain(List<Segment> segments, String text) {
        if (text.isEmpty()) {
            return;
        }
        int last = segments.size() - 1;
        if (last >= 0 && segments.get(last).pattern() == null) {
            segments.set(last, new Segment(segments.get(last).text() + text, null));
        } else {
            segments.add(new Segment(text, null));
        }
    }
}
