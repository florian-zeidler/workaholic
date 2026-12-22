package de.florianzeidler.workaholic.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class LinkIndexTest {

    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");

    private static Notiz notiz(String titel, String inhalt) {
        return Notiz.neu(T0).mitInhalt(titel, inhalt, T0);
    }

    private static List<String> titel(List<Rueckverweis> r) {
        return r.stream().map(x -> x.quelle().titel()).toList();
    }

    @Test
    void findetVerweisendeNotizMitZeile() {
        Notiz a = notiz("A", "");
        Notiz b = notiz("B", "erste\nsiehe [[A]] hier\nletzte");
        LinkIndex index = LinkIndex.aufbauen(List.of(a, b));
        List<Rueckverweis> r = index.rueckverweise(a);
        assertThat(titel(r)).containsExactly("B");
        assertThat(r.get(0).zeilen()).containsExactly("siehe [[A]] hier");
        assertThat(index.rueckverweise(b)).isEmpty();
    }

    @Test
    void anzeigetextLinkZaehltWieNormalerLink() {
        Notiz a = notiz("A", "");
        Notiz b = notiz("B", "[[a|dorthin]]");
        assertThat(titel(LinkIndex.aufbauen(List.of(a, b)).rueckverweise(a))).containsExactly("B");
    }

    @Test
    void mehrereLinksAusDerselbenNotizSindMehrereZeilen() {
        Notiz a = notiz("A", "");
        Notiz b = notiz("B", "[[A]] eins\nzwei [[A]] und [[A|nochmal]]\ndrei [[A]]");
        List<Rueckverweis> r = LinkIndex.aufbauen(List.of(a, b)).rueckverweise(a);
        assertThat(r).hasSize(1);
        assertThat(r.get(0).zeilen()).containsExactly("[[A]] eins", "zwei [[A]] und [[A|nochmal]]", "drei [[A]]");
    }

    @Test
    void linksInCodeZaehlenNicht() {
        Notiz a = notiz("A", "");
        Notiz b = notiz("B", "```\n[[A]]\n```\nund `[[A]]`");
        assertThat(LinkIndex.aufbauen(List.of(a, b)).rueckverweise(a)).isEmpty();
    }

    @Test
    void selbstverweisErscheintNicht() {
        Notiz a = notiz("A", "ich [[A]]");
        assertThat(LinkIndex.aufbauen(List.of(a)).rueckverweise(a)).isEmpty();
    }

    @Test
    void neueNotizLinkHinzugefuegtUndEntfernt() {
        Notiz a = notiz("A", "");
        Notiz b = notiz("B", "kein Link");
        LinkIndex index = LinkIndex.aufbauen(List.of(a));
        assertThat(index.rueckverweise(a)).isEmpty();
        index.aktualisieren(b);
        assertThat(index.rueckverweise(a)).isEmpty();
        Notiz b2 = b.mitInhalt("B", "jetzt [[A]]", T0);
        index.aktualisieren(b2);
        assertThat(titel(index.rueckverweise(a))).containsExactly("B");
        index.aktualisieren(b2.mitInhalt("B", "wieder weg", T0));
        assertThat(index.rueckverweise(a)).isEmpty();
    }

    @Test
    void geloeschteNotizVerschwindet() {
        Notiz a = notiz("A", "");
        Notiz b = notiz("B", "[[A]]");
        LinkIndex index = LinkIndex.aufbauen(List.of(a, b));
        index.entfernen(b.id());
        assertThat(index.rueckverweise(a)).isEmpty();
    }

    @Test
    void umbenennenWirktSofort() {
        Notiz a = notiz("A", "");
        Notiz b = notiz("B", "[[A]]");
        LinkIndex index = LinkIndex.aufbauen(List.of(a, b));
        Notiz neu = a.mitInhalt("Neu", "", T0);
        index.aktualisieren(neu);
        assertThat(index.rueckverweise(neu)).isEmpty();
        // B wird angepasst und neu aufgenommen
        index.aktualisieren(b.mitInhalt("B", "[[Neu]]", T0));
        assertThat(titel(index.rueckverweise(neu))).containsExactly("B");
        assertThat(index.rueckverweise(a)).isEmpty();
    }

    @Test
    void beiGleichemTitelNurDieZuletztGeaenderteNotiz() {
        Notiz alt = notiz("A", "");
        Notiz neu = Notiz.neu(T0).mitInhalt("A", "", T0.plusSeconds(60));
        Notiz b = notiz("B", "[[A]]");
        LinkIndex index = LinkIndex.aufbauen(List.of(alt, neu, b));
        assertThat(index.rueckverweise(alt)).isEmpty();
        assertThat(titel(index.rueckverweise(neu))).containsExactly("B");
    }

    @Test
    void kurzeZeileBleibtUnveraendert() {
        assertThat(LinkIndex.kuerzen("  [[A]] kurz  ", 2)).isEqualTo("[[A]] kurz");
    }

    @Test
    void langeZeileWirdAuf120ZeichenGekuerzt() {
        String zeile = "[[A]] " + "x".repeat(300);
        String k = LinkIndex.kuerzen(zeile, 0);
        assertThat(k).hasSize(LinkIndex.MAX_ZEILE).startsWith("[[A]] ").endsWith("…");
    }

    @Test
    void linkWeitHintenBleibtSichtbar() {
        String zeile = "x".repeat(300) + " [[A]] " + "y".repeat(300);
        String k = LinkIndex.kuerzen(zeile, 301);
        assertThat(k).contains("[[A]]").hasSizeLessThanOrEqualTo(LinkIndex.MAX_ZEILE);
    }
}
