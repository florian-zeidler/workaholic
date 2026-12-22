package de.florianzeidler.workaholic.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LineDisplayTest {

    private static LineDisplay a(String z) {
        return LineDisplay.from(z, MarkdownLines.split(z));
    }

    @Test
    void markupIsHidden() {
        assertThat(a("# Titel").text()).isEqualTo("Titel");
        assertThat(a("a **b** _c_ `d`").text()).isEqualTo("a b c d");
        assertThat(a("[[Ziel|Text]] und [[Ziel2]]").text()).isEqualTo("Text und Ziel2");
        assertThat(a("[Text](http://x.de)").text()).isEqualTo("Text");
        assertThat(a("> Zitat").text()).isEqualTo("Zitat");
    }

    @Test
    void bulletAndCheckboxAreReplaced() {
        assertThat(a("- Punkt").text()).isEqualTo("• Punkt");
        assertThat(a("- [ ] Aufgabe").text()).isEqualTo("☐ Aufgabe");
        assertThat(a("- [x] Aufgabe").text()).isEqualTo("☑ Aufgabe");
        assertThat(a("2. Zwei").text()).isEqualTo("2. Zwei");
    }

    @Test
    void checkboxIndexPointsToCharacterInBrackets() {
        assertThat(a("- [ ] a").checkboxSourceIndex()).isEqualTo(3);
        assertThat(a("  - [x] a").checkboxSourceIndex()).isEqualTo(5);
        assertThat(a("- a").checkboxSourceIndex()).isEqualTo(-1);
    }

    @Test
    void offsetConversion() {
        LineDisplay z = a("# Titel");
        assertThat(z.sourceOffset(0)).isEqualTo(2);
        assertThat(z.sourceOffset(5)).isEqualTo(7);
        assertThat(z.displayOffset(2)).isEqualTo(0);
        assertThat(z.displayOffset(0)).isEqualTo(0);
        assertThat(z.displayOffset(7)).isEqualTo(5);
    }

    @Test
    void emptyLine() {
        assertThat(a("").text()).isEmpty();
        assertThat(a("").sourceOffset(0)).isZero();
    }
}
