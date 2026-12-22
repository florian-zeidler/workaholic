package de.florianzeidler.workaholic.domain;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.domain.MarkdownZeilen.Art;
import de.florianzeidler.workaholic.domain.MarkdownZeilen.Bereich;
import de.florianzeidler.workaholic.domain.MarkdownZeilen.Stil;
import de.florianzeidler.workaholic.domain.MarkdownZeilen.ZeilenArt;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class MarkdownZeilenTest {

    /** Kurzform: "M:# |T:Titel" für Markierung bzw. Text, mit Stilen in eckigen Klammern. */
    private static String f(String zeile) {
        return beschreiben(zeile, MarkdownZeilen.zerlegen(zeile));
    }

    private static String beschreiben(String zeile, List<Bereich> b) {
        return b.stream()
                .map(x -> (x.art() == Art.TEXT ? "T" : "M") + ":" + x.text(zeile)
                        + (x.stile().isEmpty() ? "" : x.stile().stream().map(Enum::name)
                                .collect(Collectors.joining(",", "[", "]"))))
                .collect(Collectors.joining("|"));
    }

    @Test
    void ueberschriften() {
        assertThat(f("# Titel")).isEqualTo("M:# [H1]|T:Titel[H1]");
        assertThat(f("## Titel")).isEqualTo("M:## [H2]|T:Titel[H2]");
        assertThat(f("### Titel")).isEqualTo("M:### [H3]|T:Titel[H3]");
    }

    @Test
    void fettKursivUndCode() {
        assertThat(f("a **b** c")).isEqualTo("T:a |M:**[FETT]|T:b[FETT]|M:**[FETT]|T: c");
        assertThat(f("a _b_ c")).isEqualTo("T:a |M:_[KURSIV]|T:b[KURSIV]|M:_[KURSIV]|T: c");
        assertThat(f("a *b* c")).isEqualTo("T:a |M:*[KURSIV]|T:b[KURSIV]|M:*[KURSIV]|T: c");
        assertThat(f("a `b` c")).isEqualTo("T:a |M:`[CODE]|T:b[CODE]|M:`[CODE]|T: c");
    }

    @Test
    void zitat() {
        assertThat(f("> Zitat")).isEqualTo("M:> [ZITAT]|T:Zitat[ZITAT]");
    }

    @Test
    void aufzaehlungUndNummerierung() {
        assertThat(f("- Punkt")).isEqualTo("M:- [LISTE]|T:Punkt[LISTE]");
        assertThat(f("1. Punkt")).isEqualTo("T:1. [LISTE,NUMMERIERT]|T:Punkt[LISTE]");
    }

    @Test
    void eingerueckteListe() {
        assertThat(f("    - Punkt")).isEqualTo("T:    |M:- [LISTE]|T:Punkt[LISTE]");
    }

    @Test
    void checkboxen() {
        assertThat(f("- [ ] Aufgabe"))
                .isEqualTo("M:- [LISTE]|M:[ ] [LISTE,CHECKBOX_OFFEN]|T:Aufgabe[LISTE]");
        assertThat(f("- [x] Aufgabe"))
                .isEqualTo("M:- [LISTE]|M:[x] [LISTE,CHECKBOX_ERLEDIGT]|T:Aufgabe[LISTE]");
    }

    @Test
    void wikilinks() {
        assertThat(f("a [[Ziel]] b")).isEqualTo("T:a |M:[[[WIKILINK]|T:Ziel[WIKILINK]|M:]][WIKILINK]|T: b");
        assertThat(f("[[Ziel|Text]]")).isEqualTo("M:[[Ziel|[WIKILINK]|T:Text[WIKILINK]|M:]][WIKILINK]");
    }

    @Test
    void wikilinkInCodeIstKeinLink() {
        assertThat(f("`[[Ziel]]`")).doesNotContain("WIKILINK");
    }

    @Test
    void normalerLink() {
        assertThat(f("[Text](http://x.de)"))
                .isEqualTo("M:[[LINK]|T:Text[LINK]|M:](http://x.de)[LINK]");
    }

    @Test
    void verschachteltFettInLink() {
        assertThat(f("[**fett**](u)"))
                .isEqualTo("M:[[LINK]|M:**[FETT,LINK]|T:fett[FETT,LINK]|M:**[FETT,LINK]|M:](u)[LINK]");
    }

    @Test
    void verschachteltLinkInListe() {
        assertThat(f("- [[Ziel]]"))
                .isEqualTo("M:- [LISTE]|M:[[[LISTE,WIKILINK]|T:Ziel[LISTE,WIKILINK]|M:]][LISTE,WIKILINK]");
    }

    @Test
    void wikilinkInFett() {
        assertThat(f("**[[Ziel]]**")).contains("T:Ziel[FETT,WIKILINK]");
    }

    @Test
    void unvollstaendigesFettBleibtText() {
        assertThat(f("a **b")).isEqualTo("T:a **b");
    }

    @Test
    void leereZeile() {
        assertThat(MarkdownZeilen.zerlegen("")).isEmpty();
    }

    @Test
    void trennlinieBleibtSichtbar() {
        assertThat(f("---")).isEqualTo("T:---");
    }

    @Test
    void unicodeUndUmlaute() {
        assertThat(f("# Grüße 😀")).isEqualTo("M:# [H1]|T:Grüße 😀[H1]");
    }

    @Test
    void bereicheDeckenDieZeileLueckenlosAb() {
        for (String z : List.of("# a **b** [[c|d]] `e`", "> - [x] [t](u) *k*", "  1. eins", "**", "[[", "[[]]")) {
            List<Bereich> b = MarkdownZeilen.zerlegen(z);
            int pos = 0;
            for (Bereich x : b) {
                assertThat(x.start()).isEqualTo(pos);
                pos = x.ende();
            }
            assertThat(pos).isEqualTo(z.length());
        }
    }

    @Test
    void codeBloeckeUeberZeilen() {
        List<String> z = MarkdownZeilen.zeilen("a\n```java\n# kein Titel\n```\nb");
        assertThat(MarkdownZeilen.arten(z)).containsExactly(ZeilenArt.NORMAL, ZeilenArt.ZAUN_AUF,
                ZeilenArt.CODE, ZeilenArt.ZAUN_ZU, ZeilenArt.NORMAL);
        assertThat(beschreiben(z.get(2), MarkdownZeilen.zerlegen(z.get(2), ZeilenArt.CODE)))
                .isEqualTo("T:# kein Titel[CODEBLOCK]");
        assertThat(beschreiben(z.get(1), MarkdownZeilen.zerlegen(z.get(1), ZeilenArt.ZAUN_AUF)))
                .isEqualTo("M:```java[CODEBLOCK]");
    }

    @Test
    void codeBlockOhneEndeLaeuftBisZumSchluss() {
        List<String> z = MarkdownZeilen.zeilen("```\nx\ny");
        assertThat(MarkdownZeilen.arten(z)).containsExactly(ZeilenArt.ZAUN_AUF, ZeilenArt.CODE, ZeilenArt.CODE);
        assertThat(MarkdownZeilen.blockGrenzen(MarkdownZeilen.arten(z), 1)).containsExactly(0, 2);
    }

    @Test
    void tildenUndZaunlaenge() {
        List<String> z = MarkdownZeilen.zeilen("~~~~\n~~~\n~~~~\nx");
        assertThat(MarkdownZeilen.arten(z)).containsExactly(ZeilenArt.ZAUN_AUF, ZeilenArt.CODE,
                ZeilenArt.ZAUN_ZU, ZeilenArt.NORMAL);
        assertThat(MarkdownZeilen.blockGrenzen(MarkdownZeilen.arten(z), 2)).containsExactly(0, 2);
        assertThat(MarkdownZeilen.blockGrenzen(MarkdownZeilen.arten(z), 3)).containsExactly(3, 3);
    }

    @Test
    void leereZeilenBleibenErhalten() {
        assertThat(MarkdownZeilen.zeilen("a\n\nb\n")).containsExactly("a", "", "b", "");
    }
}
