package de.florianzeidler.workaholic.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ZeilenAnzeigeTest {

    private static ZeilenAnzeige a(String z) {
        return ZeilenAnzeige.von(z, MarkdownZeilen.zerlegen(z));
    }

    @Test
    void markierungenSindAusgeblendet() {
        assertThat(a("# Titel").text()).isEqualTo("Titel");
        assertThat(a("a **b** _c_ `d`").text()).isEqualTo("a b c d");
        assertThat(a("[[Ziel|Text]] und [[Ziel2]]").text()).isEqualTo("Text und Ziel2");
        assertThat(a("[Text](http://x.de)").text()).isEqualTo("Text");
        assertThat(a("> Zitat").text()).isEqualTo("Zitat");
    }

    @Test
    void listenpunktUndCheckboxWerdenErsetzt() {
        assertThat(a("- Punkt").text()).isEqualTo("• Punkt");
        assertThat(a("- [ ] Aufgabe").text()).isEqualTo("☐ Aufgabe");
        assertThat(a("- [x] Aufgabe").text()).isEqualTo("☑ Aufgabe");
        assertThat(a("2. Zwei").text()).isEqualTo("2. Zwei");
    }

    @Test
    void checkboxIndexZeigtAufDasZeichenInDenKlammern() {
        assertThat(a("- [ ] a").checkboxQuellIndex()).isEqualTo(3);
        assertThat(a("  - [x] a").checkboxQuellIndex()).isEqualTo(5);
        assertThat(a("- a").checkboxQuellIndex()).isEqualTo(-1);
    }

    @Test
    void versatzUmrechnung() {
        ZeilenAnzeige z = a("# Titel");
        assertThat(z.quellVersatz(0)).isEqualTo(2);
        assertThat(z.quellVersatz(5)).isEqualTo(7);
        assertThat(z.anzeigeVersatz(2)).isEqualTo(0);
        assertThat(z.anzeigeVersatz(0)).isEqualTo(0);
        assertThat(z.anzeigeVersatz(7)).isEqualTo(5);
    }

    @Test
    void leereZeile() {
        assertThat(a("").text()).isEmpty();
        assertThat(a("").quellVersatz(0)).isZero();
    }
}
