package de.florianzeidler.workaholic.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.florianzeidler.workaholic.domain.Notiz;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NotizSerializerTest {

    private static Notiz notiz(String titel, String inhalt) {
        return new Notiz(UUID.randomUUID(), titel, Instant.parse("2026-01-02T03:04:05Z"),
                Instant.parse("2026-02-03T04:05:06Z"), inhalt);
    }

    @Test
    void roundTrip() {
        Notiz n = notiz("Grüße: \"Welt\" # 1", "# Überschrift\n\nText mit ---\n---\nund Umlauten äöüß\n");
        assertThat(NotizSerializer.lesen(NotizSerializer.schreiben(n))).isEqualTo(n);
    }

    @Test
    void roundTripLeer() {
        Notiz n = notiz("", "");
        assertThat(NotizSerializer.lesen(NotizSerializer.schreiben(n))).isEqualTo(n);
    }

    @Test
    void roundTripTitelDerWieYamlAussieht() {
        for (String t : new String[] {"true", "123", "null", "- a", "a: b", "'x'", " eingerückt "}) {
            Notiz n = notiz(t, "x");
            assertThat(NotizSerializer.lesen(NotizSerializer.schreiben(n)).titel()).isEqualTo(t);
        }
    }

    @Test
    void schreibtLesbaresFormatMitLf() {
        String s = NotizSerializer.schreiben(notiz("Titel", "Inhalt"));
        assertThat(s).startsWith("---\nid: ").contains("\ntyp: notiz\n").contains("\ntitel: Titel\n")
                .contains("\nerstellt: '2026-01-02T03:04:05Z'\n").endsWith("\n---\nInhalt")
                .doesNotContain("\r");
    }

    @Test
    void liestUnquotierteZeitstempel() {
        String s = "---\nid: 56cd8fa9-bfb3-465d-825a-35dd467aff81\ntyp: notiz\ntitel: T\n"
                + "erstellt: 2026-01-02T03:04:05Z\ngeaendert: 2026-02-03T04:05:06Z\n---\nx";
        Notiz n = NotizSerializer.lesen(s);
        assertThat(n.erstellt()).isEqualTo(Instant.parse("2026-01-02T03:04:05Z"));
        assertThat(n.geaendert()).isEqualTo(Instant.parse("2026-02-03T04:05:06Z"));
    }

    @Test
    void liestCrLf() {
        String s = NotizSerializer.schreiben(notiz("T", "a\nb")).replace("\n", "\r\n");
        assertThat(NotizSerializer.lesen(s).inhalt()).isEqualTo("a\nb");
    }

    @Test
    void fehlerhafteDateienWerfen() {
        assertThatThrownBy(() -> NotizSerializer.lesen("kein front matter"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> NotizSerializer.lesen("---\nid: x\n"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> NotizSerializer.lesen("---\ntyp: notiz\n---\n"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> NotizSerializer.lesen("---\n: [\n---\n"))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void dateiMitDeutschenSchluesselnWirdByteGleichZurueckgeschrieben() {
        String datei = "---\nid: 56cd8fa9-bfb3-465d-825a-35dd467aff81\ntyp: notiz\ntitel: Grüße\n"
                + "erstellt: '2026-01-02T03:04:05Z'\ngeaendert: '2026-02-03T04:05:06Z'\n---\nInhalt\näöü";
        assertThat(NotizSerializer.schreiben(NotizSerializer.lesen(datei))).isEqualTo(datei);
    }
}
