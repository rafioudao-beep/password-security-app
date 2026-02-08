package app.utils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class JsonParsing {

    // Méthode pour extraire le score du JSON de réponse de l'API
    public static int extractScore(String json) {

        if (json == null || json.isEmpty()) {
            return -1;  // -1 = erreur
        }

        try {
            String pattern = "\"score\"\\s*:\\s*(\\d+)";
            Matcher matcher = Pattern.compile(pattern).matcher(json);

            if (matcher.find()) {
                return Integer.parseInt(matcher.group(1));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        return -1;
    }

    // Méthode pour extraire le niveau du JSON de réponse de l'API
    public static String extractLevel(String json) {
        if (json == null || json.isEmpty()) {
            return "Inconnu";
        }

        try {
            String pattern = "\"level\"\\s*:\\s*\"([^\"]+)\"";
            Matcher matcher = Pattern.compile(pattern).matcher(json);

            if (matcher.find()) {
                return matcher.group(1);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        return "Inconnu";
    }
}
