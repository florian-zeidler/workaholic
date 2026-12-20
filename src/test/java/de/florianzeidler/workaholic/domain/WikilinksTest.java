package de.florianzeidler.workaholic.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class WikilinksTest {

    private static List<String> ziele(String text) {
        return Wikilinks.finden(text).stream().map(Wikilinks.Link::ziel).toList();
    }

    @Test
    void einfacherLink() {
        List<Wikilinks.Link> l = Wikilinks.finden("Siehe [[Meine Notiz]] hier.");
        assertThat(l).hasSize(1);
        assertThat(l.get(0).ziel()).isEqualTo("Meine Notiz");
        assertThat(l.get(0).anzeige()).isEqualTo("Meine Notiz");
        assertThat(l.get(0).start()).isEqualTo(6);
        assertThat(l.get(0).ende()).isEqualTo(21);
    }

    @Test
    void linkMitAnzeigetext() {
        Wikilinks.Link l = Wikilinks.finden("[[Ziel|dieser Text]]").get(0);
        assertThat(l.ziel()).isEqualTo("Ziel");
        assertThat(l.anzeige()).isEqualTo("dieser Text");
    }

    @Test
    void leererAnzeigetextZeigtTitel() {
        assertThat(Wikilinks.finden("[[Ziel|]]").get(0).anzeige()).isEqualTo("Ziel");
    }

    @Test
    void mehrereProZeile() {
        assertThat(ziele("[[A]] und [[B|b]] sowie [[C]]")).containsExactly("A", "B", "C");
    }

    @Test
    void umlauteUndSonderzeichen() {
        assertThat(ziele("[[Äpfel & Öl: 100% süß?]] [[日本語]]")).containsExactly("Äpfel & Öl: 100% süß?", "日本語");
    }

    @Test
    void randLeerzeichenWerdenGekuerzt() {
        assertThat(ziele("[[  Ziel  | Text ]]")).containsExactly("Ziel");
    }

    @Test
    void codeBlockUndInlineCodeZaehlenNicht() {
        String text = "[[A]]\n```\n[[B]]\n```\n`[[C]]` und ``[[D]]`` [[E]]\n~~~\n[[F]]\n~~~\n[[G]]";
        assertThat(ziele(text)).containsExactly("A", "E", "G");
    }

    @Test
    void laengererZaunSchliesstNichtMitKuerzerem() {
        assertThat(ziele("````\n[[A]]\n```\n[[B]]\n````\n[[C]]")).containsExactly("C");
    }

    @Test
    void ungeschlossenerInlineCodeIstKeiner() {
        assertThat(ziele("`kein Ende [[A]]")).containsExactly("A");
    }

    @Test
    void unvollstaendigeLinksWerdenIgnoriert() {
        assertThat(ziele("Text [[ohne Ende")).isEmpty();
        assertThat(ziele("[[A]")).isEmpty();
        assertThat(ziele("[[]] [[ | x]]")).isEmpty();
        assertThat(ziele("[[a\nb]]")).isEmpty();
        assertThat(ziele("[[kaputt [[Gut]]")).containsExactly("Gut");
    }

    @Test
    void umbenennenBehaeltAnzeigetextUndIgnoriertGrossKlein() {
        String text = "[[alt]] [[ALT|Text]] [[Anders]] `[[Alt]]`";
        assertThat(Wikilinks.umbenennen(text, "Alt", "Neu"))
                .isEqualTo("[[Neu]] [[Neu|Text]] [[Anders]] `[[Alt]]`");
    }

    @Test
    void umbenennenOhneTreffer() {
        String text = "nichts [[Anderes]]";
        assertThat(Wikilinks.umbenennen(text, "Alt", "Neu")).isEqualTo(text);
    }

    @Test
    void nichtVerlinkbarerNeuerTitelAendertNichts() {
        assertThat(Wikilinks.umbenennen("[[Alt]]", "Alt", "a|b")).isEqualTo("[[Alt]]");
        assertThat(Wikilinks.verlinkbar("a]b")).isFalse();
        assertThat(Wikilinks.verlinkbar("Gut")).isTrue();
    }

    @Test
    void zaehlen() {
        assertThat(Wikilinks.zaehlen("[[a]] [[A|x]] [[b]]", " a ")).isEqualTo(2);
    }
}
