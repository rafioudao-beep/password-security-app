package app.utils;

import java.time.Duration;
import java.util.Objects;

/**
 * Copie un secret dans le presse-papier et ne l'efface que s'il y est encore :
 * ce que l'utilisateur a copié entre-temps n'est jamais touché.
 */
public final class SecureClipboard {

    public static final Duration CLEAR_AFTER = Duration.ofSeconds(30);

    private static SecureClipboard shared;

    private final ClipboardAccess access;
    private String owned;

    public SecureClipboard(ClipboardAccess access) {
        this.access = Objects.requireNonNull(access);
    }

    /** Instance unique liée au presse-papier du système (thread JavaFX). */
    public static synchronized SecureClipboard shared() {
        if (shared == null) {
            shared = new SecureClipboard(ClipboardAccess.system());
        }
        return shared;
    }

    public void copy(String value) {
        access.write(value);
        owned = value;
    }

    /**
     * Efface le presse-papier s'il contient toujours la dernière valeur copiée.
     * Oublie cette valeur dans tous les cas.
     *
     * @return true si le presse-papier a été effacé
     */
    public boolean clearIfUnchanged() {
        boolean cleared = owned != null && owned.equals(access.read());
        if (cleared) {
            access.clear();
        }
        owned = null;
        return cleared;
    }
}
