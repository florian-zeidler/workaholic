package de.florianzeidler.workaholic.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;

class DateinamenTest {

    @Test
    void umlauteUndSonderzeichen() {
        assertThat(Dateinamen.basisname("Grüße aus Köln!")).isEqualTo("gruesse-aus-koeln");
        assertThat(Dateinamen.basisname("Ärger: ß/ü")).isEqualTo("aerger-ss-ue");
        assertThat(Dateinamen.basisname("a\\b/c:d*e?f\"g<h>i|j")).isEqualTo("a-b-c-d-e-f-g-h-i-j");
        assertThat(Dateinamen.basisname("café")).isEqualTo("cafe");
    }

    @Test
    void leerePunkteUndReservierteNamen() {
        assertThat(Dateinamen.basisname("")).isEqualTo("unbenannt");
        assertThat(Dateinamen.basisname("...")).isEqualTo("unbenannt");
        assertThat(Dateinamen.basisname("CON")).isEqualTo("con-1");
        assertThat(Dateinamen.basisname("  Hallo   Welt  ")).isEqualTo("hallo-welt");
    }

    @Test
    void langeTitelWerdenGekuerzt() {
        assertThat(Dateinamen.basisname("a".repeat(300))).hasSize(80);
    }

    @Test
    void kollisionenBekommenZaehler() {
        Set<String> belegt = Set.of("notiz.md", "notiz-2.md");
        assertThat(Dateinamen.eindeutig("Notiz", belegt::contains)).isEqualTo("notiz-3.md");
        assertThat(Dateinamen.eindeutig("Andere", belegt::contains)).isEqualTo("andere.md");
    }
}
