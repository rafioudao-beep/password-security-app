package app.utils;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class EntropyFormatTest {

    @Test
    void formatsWithFrenchDecimal() {
        assertThat(EntropyFormat.format(104.87)).isEqualTo("Entropie : 104,9 bits");
        assertThat(EntropyFormat.format(64.0)).isEqualTo("Entropie : 64,0 bits");
    }
}
