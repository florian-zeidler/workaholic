package de.florianzeidler.workaholic.domain;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.domain.MarkdownLines.SegmentKind;
import de.florianzeidler.workaholic.domain.MarkdownLines.Segment;
import de.florianzeidler.workaholic.domain.MarkdownLines.Style;
import de.florianzeidler.workaholic.domain.MarkdownLines.LineKind;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class MarkdownLinesTest {

    /** Kurzform: "M:# |T:Titel" für Markierung bzw. Text, mit Stilen in eckigen Klammern. */
    private static String f(String line) {
        return describe(line, MarkdownLines.split(line));
    }

    private static String describe(String line, List<Segment> b) {
        return b.stream()
                .map(x -> (x.kind() == SegmentKind.TEXT ? "T" : "M") + ":" + x.text(line)
                        + (x.styles().isEmpty() ? "" : x.styles().stream().map(Enum::name)
                                .collect(Collectors.joining(",", "[", "]"))))
                .collect(Collectors.joining("|"));
    }

    @Test
    void headings() {
        assertThat(f("# Titel")).isEqualTo("M:# [H1]|T:Titel[H1]");
        assertThat(f("## Titel")).isEqualTo("M:## [H2]|T:Titel[H2]");
        assertThat(f("### Titel")).isEqualTo("M:### [H3]|T:Titel[H3]");
    }

    @Test
    void boldItalicAndCode() {
        assertThat(f("a **b** c")).isEqualTo("T:a |M:**[BOLD]|T:b[BOLD]|M:**[BOLD]|T: c");
        assertThat(f("a _b_ c")).isEqualTo("T:a |M:_[ITALIC]|T:b[ITALIC]|M:_[ITALIC]|T: c");
        assertThat(f("a *b* c")).isEqualTo("T:a |M:*[ITALIC]|T:b[ITALIC]|M:*[ITALIC]|T: c");
        assertThat(f("a `b` c")).isEqualTo("T:a |M:`[CODE]|T:b[CODE]|M:`[CODE]|T: c");
    }

    @Test
    void quote() {
        assertThat(f("> Zitat")).isEqualTo("M:> [QUOTE]|T:Zitat[QUOTE]");
    }

    @Test
    void bulletsAndNumbering() {
        assertThat(f("- Punkt")).isEqualTo("M:- [LIST]|T:Punkt[LIST]");
        assertThat(f("1. Punkt")).isEqualTo("T:1. [LIST,NUMBERED]|T:Punkt[LIST]");
    }

    @Test
    void indentedList() {
        assertThat(f("    - Punkt")).isEqualTo("T:    |M:- [LIST]|T:Punkt[LIST]");
    }

    @Test
    void checkboxes() {
        assertThat(f("- [ ] Aufgabe"))
                .isEqualTo("M:- [LIST]|M:[ ] [LIST,CHECKBOX_OPEN]|T:Aufgabe[LIST]");
        assertThat(f("- [x] Aufgabe"))
                .isEqualTo("M:- [LIST]|M:[x] [LIST,CHECKBOX_DONE]|T:Aufgabe[LIST]");
    }

    @Test
    void wikilinks() {
        assertThat(f("a [[Ziel]] b")).isEqualTo("T:a |M:[[[WIKILINK]|T:Ziel[WIKILINK]|M:]][WIKILINK]|T: b");
        assertThat(f("[[Ziel|Text]]")).isEqualTo("M:[[Ziel|[WIKILINK]|T:Text[WIKILINK]|M:]][WIKILINK]");
    }

    @Test
    void wikilinkInCodeIsNoLink() {
        assertThat(f("`[[Ziel]]`")).doesNotContain("WIKILINK");
    }

    @Test
    void plainLink() {
        assertThat(f("[Text](http://x.de)"))
                .isEqualTo("M:[[LINK]|T:Text[LINK]|M:](http://x.de)[LINK]");
    }

    @Test
    void boldNestedInLink() {
        assertThat(f("[**fett**](u)"))
                .isEqualTo("M:[[LINK]|M:**[BOLD,LINK]|T:fett[BOLD,LINK]|M:**[BOLD,LINK]|M:](u)[LINK]");
    }

    @Test
    void linkNestedInList() {
        assertThat(f("- [[Ziel]]"))
                .isEqualTo("M:- [LIST]|M:[[[LIST,WIKILINK]|T:Ziel[LIST,WIKILINK]|M:]][LIST,WIKILINK]");
    }

    @Test
    void wikilinkInBold() {
        assertThat(f("**[[Ziel]]**")).contains("T:Ziel[BOLD,WIKILINK]");
    }

    @Test
    void incompleteBoldStaysText() {
        assertThat(f("a **b")).isEqualTo("T:a **b");
    }

    @Test
    void emptyLine() {
        assertThat(MarkdownLines.split("")).isEmpty();
    }

    @Test
    void thematicBreakStaysVisible() {
        assertThat(f("---")).isEqualTo("T:---");
    }

    @Test
    void unicodeAndUmlauts() {
        assertThat(f("# Grüße 😀")).isEqualTo("M:# [H1]|T:Grüße 😀[H1]");
    }

    @Test
    void segmentsCoverTheLineWithoutGaps() {
        for (String z : List.of("# a **b** [[c|d]] `e`", "> - [x] [t](u) *k*", "  1. eins", "**", "[[", "[[]]")) {
            List<Segment> b = MarkdownLines.split(z);
            int pos = 0;
            for (Segment x : b) {
                assertThat(x.start()).isEqualTo(pos);
                pos = x.end();
            }
            assertThat(pos).isEqualTo(z.length());
        }
    }

    @Test
    void codeBlocksAcrossLines() {
        List<String> z = MarkdownLines.lines("a\n```java\n# kein Titel\n```\nb");
        assertThat(MarkdownLines.kinds(z)).containsExactly(LineKind.NORMAL, LineKind.FENCE_OPEN,
                LineKind.CODE, LineKind.FENCE_CLOSE, LineKind.NORMAL);
        assertThat(describe(z.get(2), MarkdownLines.split(z.get(2), LineKind.CODE)))
                .isEqualTo("T:# kein Titel[CODE_BLOCK]");
        assertThat(describe(z.get(1), MarkdownLines.split(z.get(1), LineKind.FENCE_OPEN)))
                .isEqualTo("M:```java[CODE_BLOCK]");
    }

    @Test
    void codeBlockWithoutEndRunsToTheEnd() {
        List<String> z = MarkdownLines.lines("```\nx\ny");
        assertThat(MarkdownLines.kinds(z)).containsExactly(LineKind.FENCE_OPEN, LineKind.CODE, LineKind.CODE);
        assertThat(MarkdownLines.blockBounds(MarkdownLines.kinds(z), 1)).containsExactly(0, 2);
    }

    @Test
    void tildesAndFenceLength() {
        List<String> z = MarkdownLines.lines("~~~~\n~~~\n~~~~\nx");
        assertThat(MarkdownLines.kinds(z)).containsExactly(LineKind.FENCE_OPEN, LineKind.CODE,
                LineKind.FENCE_CLOSE, LineKind.NORMAL);
        assertThat(MarkdownLines.blockBounds(MarkdownLines.kinds(z), 2)).containsExactly(0, 2);
        assertThat(MarkdownLines.blockBounds(MarkdownLines.kinds(z), 3)).containsExactly(3, 3);
    }

    @Test
    void emptyLinesAreKept() {
        assertThat(MarkdownLines.lines("a\n\nb\n")).containsExactly("a", "", "b", "");
    }
}
