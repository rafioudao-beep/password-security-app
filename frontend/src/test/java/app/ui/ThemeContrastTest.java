package app.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.Test;

/** Contrastes WCAG AA des deux thèmes, calculés depuis les feuilles de style elles-mêmes. */
class ThemeContrastTest {

    private static final Pattern TOKEN = Pattern.compile("(-psa-[a-z0-9-]+)\\s*:\\s*(#[0-9A-Fa-f]{6})\\s*;");
    private static final double TEXT = 4.5;
    private static final double NON_TEXT = 3.0;

    static String read(String name) throws IOException {
        try (InputStream in = ThemeContrastTest.class.getResourceAsStream("/app/styles/" + name)) {
            assertThat(in).as(name).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    public static Map<String, String> tokens(String file) throws IOException {
        Map<String, String> map = new HashMap<>();
        Matcher m = TOKEN.matcher(read(file));
        while (m.find()) {
            map.put(m.group(1), m.group(2));
        }
        return map;
    }

    static double luminance(String hex) {
        double[] c = new double[3];
        for (int i = 0; i < 3; i++) {
            double v = Integer.parseInt(hex.substring(1 + 2 * i, 3 + 2 * i), 16) / 255.0;
            c[i] = v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
    }

    public static double ratio(String a, String b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    static Stream<Arguments> pairs() {
        Stream.Builder<Arguments> b = Stream.builder();
        for (String theme : new String[] {"theme-dark.css", "theme-light.css"}) {
            String[][] text = {
                {"text", "bg"}, {"text", "surface"}, {"text", "raised"}, {"text", "sidebar"},
                {"muted", "bg"}, {"muted", "surface"}, {"muted", "raised"}, {"muted", "sidebar"},
                {"on-accent", "accent"}, {"accent", "surface"}, {"info", "surface"},
            };
            for (String[] p : text) {
                b.add(Arguments.of(theme, p[0], p[1], TEXT));
            }
            for (int k = 0; k <= 4; k++) {
                b.add(Arguments.of(theme, "on-level", "level-" + k, TEXT));
                b.add(Arguments.of(theme, "level-" + k, "surface", TEXT));
                b.add(Arguments.of(theme, "level-" + k, "raised", NON_TEXT));
            }
            b.add(Arguments.of(theme, "border-strong", "raised", NON_TEXT));
            b.add(Arguments.of(theme, "border-strong", "surface", NON_TEXT));
            b.add(Arguments.of(theme, "border-strong", "bg", NON_TEXT)); // segments vides de la jauge
            b.add(Arguments.of(theme, "accent", "raised", TEXT)); // préfixe de l'empreinte, écran Sécurité
        }
        return b.build();
    }

    @ParameterizedTest(name = "{0}: {1} sur {2} >= {3}")
    @MethodSource("pairs")
    void pairMeetsWcagAa(String theme, String fg, String bg, double minimum) throws IOException {
        Map<String, String> t = tokens(theme);
        String f = t.get("-psa-" + fg);
        String g = t.get("-psa-" + bg);
        assertThat(f).as(fg + " défini dans " + theme).isNotNull();
        assertThat(g).as(bg + " défini dans " + theme).isNotNull();
        assertThat(ratio(f, g)).as(fg + " " + f + " sur " + bg + " " + g).isGreaterThanOrEqualTo(minimum);
    }

    @Test
    void bothThemesDefineTheSameTokens() throws IOException {
        assertThat(tokens("theme-light.css").keySet()).isEqualTo(tokens("theme-dark.css").keySet());
    }

    @Test
    void baseStylesheetHasNoColourLiteral() throws IOException {
        String base = read("base.css").replaceAll("(?s)/\\*.*?\\*/", "");
        assertThat(base).doesNotContainPattern("#[0-9A-Fa-f]{3,8}\\b");
        assertThat(base).doesNotContain("rgb(").doesNotContain("rgba(");
        assertThat(base).doesNotContainPattern("(?i)\\b(white|black)\\b");
    }

    @Test
    void ratioMatchesKnownValues() {
        assertThat(ratio("#000000", "#FFFFFF")).isCloseTo(21.0, org.assertj.core.data.Offset.offset(0.01));
        assertThat(ratio("#777777", "#FFFFFF")).isCloseTo(4.48, org.assertj.core.data.Offset.offset(0.01));
    }
}
