package de.florianzeidler.workaholic.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;

class FileNamesTest {

    @Test
    void umlautsAndSpecialCharacters() {
        assertThat(FileNames.baseName("Grüße aus Köln!")).isEqualTo("gruesse-aus-koeln");
        assertThat(FileNames.baseName("Ärger: ß/ü")).isEqualTo("aerger-ss-ue");
        assertThat(FileNames.baseName("a\\b/c:d*e?f\"g<h>i|j")).isEqualTo("a-b-c-d-e-f-g-h-i-j");
        assertThat(FileNames.baseName("café")).isEqualTo("cafe");
    }

    @Test
    void emptyDotsAndReservedNames() {
        assertThat(FileNames.baseName("")).isEqualTo("unbenannt");
        assertThat(FileNames.baseName("...")).isEqualTo("unbenannt");
        assertThat(FileNames.baseName("CON")).isEqualTo("con-1");
        assertThat(FileNames.baseName("  Hallo   Welt  ")).isEqualTo("hallo-welt");
    }

    @Test
    void longTitlesAreShortened() {
        assertThat(FileNames.baseName("a".repeat(300))).hasSize(80);
    }

    @Test
    void collisionsGetCounter() {
        Set<String> taken = Set.of("notiz.md", "notiz-2.md");
        assertThat(FileNames.unique("Notiz", taken::contains)).isEqualTo("notiz-3.md");
        assertThat(FileNames.unique("Andere", taken::contains)).isEqualTo("andere.md");
    }
}
