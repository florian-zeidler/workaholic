package de.florianzeidler.workaholic.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UmbenennungTest {

    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant T1 = Instant.parse("2026-02-01T00:00:00Z");

    private static Notiz notiz(String titel, String inhalt, Instant geaendert) {
        return new Notiz(UUID.randomUUID(), titel, T0, geaendert, inhalt);
    }

    @Test
    void aufloesenOhneGrossKleinUndMitRand() {
        Notiz a = notiz("Ziel", "", T0);
        Aufloesung r = Aufloesung.aufloesen(List.of(a), "  ZIEL ");
        assertThat(r.ziel()).isSameAs(a);
        assertThat(r.mehrdeutig()).isFalse();
    }

    @Test
    void fehlendesZiel() {
        assertThat(Aufloesung.aufloesen(List.of(notiz("A", "", T0)), "B").fehlt()).isTrue();
        assertThat(Aufloesung.aufloesen(List.of(notiz("", "", T0)), "").fehlt()).isTrue();
    }

    @Test
    void mehrdeutigNimmtZuletztGeaenderte() {
        Notiz alt = notiz("Ziel", "", T0);
        Notiz neu = notiz("ziel", "", T1);
        Aufloesung r = Aufloesung.aufloesen(List.of(alt, neu), "Ziel");
        assertThat(r.ziel()).isSameAs(neu);
        assertThat(r.mehrdeutig()).isTrue();
        assertThat(r.treffer()).isEqualTo(2);
    }

    @Test
    void titelVergeben() {
        Notiz a = notiz("Ziel", "", T0);
        Notiz b = notiz("Anders", "", T0);
        assertThat(Aufloesung.titelVergeben(List.of(a, b), b, " ziel")).isTrue();
        assertThat(Aufloesung.titelVergeben(List.of(a, b), a, "Ziel")).isFalse();
        assertThat(Aufloesung.titelVergeben(List.of(a, b), b, "")).isFalse();
    }

    @Test
    void planZaehltLinksUndNotizen() {
        Notiz ziel = notiz("Alt", "", T0);
        Notiz x = notiz("X", "[[Alt]] und [[alt|Text]]", T0);
        Notiz y = notiz("Y", "[[ALT]]", T0);
        Notiz z = notiz("Z", "nichts", T0);
        Umbenennung u = Umbenennung.planen(List.of(ziel, x, y, z), ziel, "Neu", T1);
        assertThat(u.links()).isEqualTo(3);
        assertThat(u.geaenderte()).extracting(Notiz::inhalt)
                .containsExactly("[[Neu]] und [[Neu|Text]]", "[[Neu]]");
        assertThat(u.geaenderte()).allMatch(n -> n.geaendert().equals(T1));
    }

    @Test
    void nurGrossKleinAenderungMachtNichts() {
        Notiz ziel = notiz("Alt", "", T0);
        Notiz x = notiz("X", "[[Alt]]", T0);
        assertThat(Umbenennung.planen(List.of(ziel, x), ziel, "alt", T1)).isEqualTo(Umbenennung.LEER);
    }

    @Test
    void leereTitelMachenNichts() {
        Notiz ziel = notiz("", "", T0);
        Notiz x = notiz("X", "[[]]", T0);
        assertThat(Umbenennung.planen(List.of(ziel, x), ziel, "Neu", T1)).isEqualTo(Umbenennung.LEER);
        Notiz ziel2 = notiz("Alt", "", T0);
        assertThat(Umbenennung.planen(List.of(ziel2, x), ziel2, "", T1)).isEqualTo(Umbenennung.LEER);
    }

    @Test
    void mehrdeutigNurFuerDieZuletztGeaenderteNotiz() {
        Notiz alt = notiz("Alt", "", T0);
        Notiz neuer = notiz("Alt", "", T1);
        Notiz x = notiz("X", "[[Alt]]", T0);
        assertThat(Umbenennung.planen(List.of(alt, neuer, x), alt, "Neu", T1)).isEqualTo(Umbenennung.LEER);
        assertThat(Umbenennung.planen(List.of(alt, neuer, x), neuer, "Neu", T1).links()).isEqualTo(1);
    }
}
