package app.utils;

import java.util.Locale;

/** Mise en forme de l'entropie pour l'affichage. */
public final class EntropyFormat {

    private EntropyFormat() {
    }

    public static String format(double bits) {
        return String.format(Locale.FRANCE, "Entropie : %.1f bits", bits);
    }
}
