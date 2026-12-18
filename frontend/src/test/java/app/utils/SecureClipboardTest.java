package app.utils;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SecureClipboardTest {

    /** Presse-papier en mémoire. */
    private static final class FakeClipboard implements ClipboardAccess {
        String content;

        @Override
        public String read() {
            return content;
        }

        @Override
        public void write(String value) {
            content = value;
        }

        @Override
        public void clear() {
            content = null;
        }
    }

    private FakeClipboard system;
    private SecureClipboard clipboard;

    @BeforeEach
    void setUp() {
        system = new FakeClipboard();
        clipboard = new SecureClipboard(system);
    }

    @Test
    void copyWritesValue() {
        clipboard.copy("s3cret");
        assertThat(system.content).isEqualTo("s3cret");
    }

    @Test
    void clearsWhenUnchanged() {
        clipboard.copy("s3cret");
        assertThat(clipboard.clearIfUnchanged()).isTrue();
        assertThat(system.content).isNull();
    }

    @Test
    void doesNotClearWhenClipboardChanged() {
        clipboard.copy("s3cret");
        system.write("adresse copiée par l'utilisateur");

        assertThat(clipboard.clearIfUnchanged()).isFalse();
        assertThat(system.content).isEqualTo("adresse copiée par l'utilisateur");
    }

    @Test
    void clearNowClearsOwnValueOnly() {
        clipboard.copy("s3cret");
        assertThat(clipboard.clearIfUnchanged()).isTrue();

        // L'utilisateur recopie la même chaîne lui-même : elle ne nous appartient plus.
        system.write("s3cret");
        assertThat(clipboard.clearIfUnchanged()).isFalse();
        assertThat(system.content).isEqualTo("s3cret");
    }

    @Test
    void staleCountdownDoesNotClearNewerCopy() {
        long first = clipboard.copy("A");
        long second = clipboard.copy("B");

        // Le compte à rebours de la première copie arrive à zéro : la seconde reste.
        assertThat(clipboard.clearIfCurrent(first)).isFalse();
        assertThat(system.content).isEqualTo("B");

        assertThat(clipboard.clearIfCurrent(second)).isTrue();
        assertThat(system.content).isNull();
    }

    @Test
    void clearAfterIsThirtySeconds() {
        assertThat(SecureClipboard.CLEAR_AFTER).hasSeconds(30);
    }
}
