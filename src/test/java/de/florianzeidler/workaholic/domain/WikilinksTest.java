package de.florianzeidler.workaholic.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class WikilinksTest {

    private static List<String> targets(String text) {
        return Wikilinks.find(text).stream().map(Wikilinks.Link::target).toList();
    }

    @Test
    void simpleLink() {
        List<Wikilinks.Link> l = Wikilinks.find("Siehe [[Meine Notiz]] hier.");
        assertThat(l).hasSize(1);
        assertThat(l.get(0).target()).isEqualTo("Meine Notiz");
        assertThat(l.get(0).label()).isEqualTo("Meine Notiz");
        assertThat(l.get(0).start()).isEqualTo(6);
        assertThat(l.get(0).end()).isEqualTo(21);
    }

    @Test
    void linkWithLabel() {
        Wikilinks.Link l = Wikilinks.find("[[Ziel|dieser Text]]").get(0);
        assertThat(l.target()).isEqualTo("Ziel");
        assertThat(l.label()).isEqualTo("dieser Text");
    }

    @Test
    void emptyLabelShowsTitle() {
        assertThat(Wikilinks.find("[[Ziel|]]").get(0).label()).isEqualTo("Ziel");
    }

    @Test
    void severalPerLine() {
        assertThat(targets("[[A]] und [[B|b]] sowie [[C]]")).containsExactly("A", "B", "C");
    }

    @Test
    void umlautsAndSpecialCharacters() {
        assertThat(targets("[[Äpfel & Öl: 100% süß?]] [[日本語]]")).containsExactly("Äpfel & Öl: 100% süß?", "日本語");
    }

    @Test
    void edgeBlanksAreTrimmed() {
        assertThat(targets("[[  Ziel  | Text ]]")).containsExactly("Ziel");
    }

    @Test
    void codeBlockAndInlineCodeDoNotCount() {
        String text = "[[A]]\n```\n[[B]]\n```\n`[[C]]` und ``[[D]]`` [[E]]\n~~~\n[[F]]\n~~~\n[[G]]";
        assertThat(targets(text)).containsExactly("A", "E", "G");
    }

    @Test
    void longerFenceDoesNotCloseWithShorterOne() {
        assertThat(targets("````\n[[A]]\n```\n[[B]]\n````\n[[C]]")).containsExactly("C");
    }

    @Test
    void unclosedInlineCodeIsNone() {
        assertThat(targets("`kein Ende [[A]]")).containsExactly("A");
    }

    @Test
    void incompleteLinksAreIgnored() {
        assertThat(targets("Text [[ohne Ende")).isEmpty();
        assertThat(targets("[[A]")).isEmpty();
        assertThat(targets("[[]] [[ | x]]")).isEmpty();
        assertThat(targets("[[a\nb]]")).isEmpty();
        assertThat(targets("[[kaputt [[Gut]]")).containsExactly("Gut");
    }

    @Test
    void renameKeepsLabelAndIgnoresCase() {
        String text = "[[alt]] [[ALT|Text]] [[Anders]] `[[Alt]]`";
        assertThat(Wikilinks.rename(text, "Alt", "Neu"))
                .isEqualTo("[[Neu]] [[Neu|Text]] [[Anders]] `[[Alt]]`");
    }

    @Test
    void renameWithoutMatch() {
        String text = "nichts [[Anderes]]";
        assertThat(Wikilinks.rename(text, "Alt", "Neu")).isEqualTo(text);
    }

    @Test
    void unlinkableNewTitleChangesNothing() {
        assertThat(Wikilinks.rename("[[Alt]]", "Alt", "a|b")).isEqualTo("[[Alt]]");
        assertThat(Wikilinks.linkable("a]b")).isFalse();
        assertThat(Wikilinks.linkable("Gut")).isTrue();
    }

    @Test
    void count() {
        assertThat(Wikilinks.count("[[a]] [[A|x]] [[b]]", " a ")).isEqualTo(2);
    }
}
