package app.utils;

import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;

/** Accès minimal au presse-papier, remplaçable dans les tests. */
public interface ClipboardAccess {

    String read();

    void write(String value);

    void clear();

    /** Presse-papier du système (à utiliser sur le thread JavaFX). */
    static ClipboardAccess system() {
        return new ClipboardAccess() {
            @Override
            public String read() {
                return Clipboard.getSystemClipboard().getString();
            }

            @Override
            public void write(String value) {
                ClipboardContent content = new ClipboardContent();
                content.putString(value);
                Clipboard.getSystemClipboard().setContent(content);
            }

            @Override
            public void clear() {
                Clipboard.getSystemClipboard().clear();
            }
        };
    }
}
