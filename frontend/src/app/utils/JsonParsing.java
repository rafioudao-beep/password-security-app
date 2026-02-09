package app.utils;

import java.util.ArrayList;
import java.util.List;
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

    // Méthode pour extraire les tips du JSON de réponse de l'API
    public static String[] extractTips(String json) {
        List<String> tips = new ArrayList<>();

        if (json == null || json.isEmpty()) {
            return new String[0];
        }

        try {
            // Cherche "feedback": [ ... ]
            Pattern pattern = Pattern.compile("\"feedback\"\\s*:\\s*\\[(.*?)\\]", Pattern.DOTALL);
            Matcher matcher = pattern.matcher(json);

            // Si trouvé, extraire le contenu entre [ ... ]
            if (matcher.find()) {
                String arrayContent = matcher.group(1); // contenu entre [ ... ]
                
                // Séparer chaque tip (entre guillemets)
                Pattern tipPattern = Pattern.compile("\"([^\"]+)\"");
                Matcher tipMatcher = tipPattern.matcher(arrayContent);

                while (tipMatcher.find()) {
                    tips.add(tipMatcher.group(1));
                }
            }

        } catch (Exception e) {
            // En cas d'erreur, on retourne juste un tableau vide pour éviter de planter
            System.err.println("Erreur lors de l'extraction des feedbacks : " + e.getMessage());
        }

        return  tips.toArray(new String[0]);
    }

}
