package app.utils;

import static org.assertj.core.api.Assertions.assertThat;

import app.services.dto.PatternMatch;
import app.utils.MatchHighlighter.Segment;
import java.util.List;
import org.junit.jupiter.api.Test;

class MatchHighlighterTest {

    private static PatternMatch match(String pattern, int i, int j) {
        return new PatternMatch(pattern, i, j, "", "", 0);
    }

    @Test
    void splitsPasswordAroundMatches() {
        assertThat(MatchHighlighter.segments("motdepasse", List.of(match("dictionary", 0, 2))))
                .containsExactly(new Segment("mot", "dictionary"), new Segment("depasse", null));
    }

    @Test
    void bruteforceIsPlain() {
        assertThat(MatchHighlighter.segments("ab", List.of(match("bruteforce", 0, 1))))
                .containsExactly(new Segment("ab", null));
    }

    @Test
    void segmentsUseCodePointIndices() {
        assertThat(MatchHighlighter.segments("😀abc", List.of(match("dictionary", 1, 3))))
                .containsExactly(new Segment("😀", null), new Segment("abc", "dictionary"));
    }

    @Test
    void outOfRangeMatchIsIgnored() {
        assertThat(MatchHighlighter.segments("abc", List.of(match("dictionary", 2, 9))))
                .containsExactly(new Segment("abc", null));
    }

    @Test
    void overlappingMatchIsIgnored() {
        assertThat(MatchHighlighter.segments("abcdef",
                List.of(match("dictionary", 0, 3), match("year", 2, 5))))
                .containsExactly(new Segment("abcd", "dictionary"), new Segment("ef", null));
    }
}
