package de.florianzeidler.workaholic.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class LinkIndexTest {

    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");

    private static Note note(String title, String content) {
        return Note.create(T0).withContent(title, content, T0);
    }

    private static List<String> title(List<Backlink> r) {
        return r.stream().map(x -> x.source().title()).toList();
    }

    @Test
    void findsLinkingNoteWithLine() {
        Note a = note("A", "");
        Note b = note("B", "erste\nsiehe [[A]] hier\nletzte");
        LinkIndex index = LinkIndex.build(List.of(a, b));
        List<Backlink> r = index.backlinks(a);
        assertThat(title(r)).containsExactly("B");
        assertThat(r.get(0).lines()).containsExactly("siehe [[A]] hier");
        assertThat(index.backlinks(b)).isEmpty();
    }

    @Test
    void labelLinkCountsLikePlainLink() {
        Note a = note("A", "");
        Note b = note("B", "[[a|dorthin]]");
        assertThat(title(LinkIndex.build(List.of(a, b)).backlinks(a))).containsExactly("B");
    }

    @Test
    void severalLinksFromSameNoteAreSeveralLines() {
        Note a = note("A", "");
        Note b = note("B", "[[A]] eins\nzwei [[A]] und [[A|nochmal]]\ndrei [[A]]");
        List<Backlink> r = LinkIndex.build(List.of(a, b)).backlinks(a);
        assertThat(r).hasSize(1);
        assertThat(r.get(0).lines()).containsExactly("[[A]] eins", "zwei [[A]] und [[A|nochmal]]", "drei [[A]]");
    }

    @Test
    void linksInCodeDoNotCount() {
        Note a = note("A", "");
        Note b = note("B", "```\n[[A]]\n```\nund `[[A]]`");
        assertThat(LinkIndex.build(List.of(a, b)).backlinks(a)).isEmpty();
    }

    @Test
    void selfLinkDoesNotAppear() {
        Note a = note("A", "ich [[A]]");
        assertThat(LinkIndex.build(List.of(a)).backlinks(a)).isEmpty();
    }

    @Test
    void newNoteLinkAddedAndRemoved() {
        Note a = note("A", "");
        Note b = note("B", "kein Link");
        LinkIndex index = LinkIndex.build(List.of(a));
        assertThat(index.backlinks(a)).isEmpty();
        index.update(b);
        assertThat(index.backlinks(a)).isEmpty();
        Note b2 = b.withContent("B", "jetzt [[A]]", T0);
        index.update(b2);
        assertThat(title(index.backlinks(a))).containsExactly("B");
        index.update(b2.withContent("B", "wieder weg", T0));
        assertThat(index.backlinks(a)).isEmpty();
    }

    @Test
    void deletedNoteDisappears() {
        Note a = note("A", "");
        Note b = note("B", "[[A]]");
        LinkIndex index = LinkIndex.build(List.of(a, b));
        index.remove(b.id());
        assertThat(index.backlinks(a)).isEmpty();
    }

    @Test
    void renameTakesEffectImmediately() {
        Note a = note("A", "");
        Note b = note("B", "[[A]]");
        LinkIndex index = LinkIndex.build(List.of(a, b));
        Note fresh = a.withContent("Neu", "", T0);
        index.update(fresh);
        assertThat(index.backlinks(fresh)).isEmpty();
        // B wird angepasst und neu aufgenommen
        index.update(b.withContent("B", "[[Neu]]", T0));
        assertThat(title(index.backlinks(fresh))).containsExactly("B");
        assertThat(index.backlinks(a)).isEmpty();
    }

    @Test
    void withSameTitleOnlyTheLastModifiedNote() {
        Note old = note("A", "");
        Note fresh = Note.create(T0).withContent("A", "", T0.plusSeconds(60));
        Note b = note("B", "[[A]]");
        LinkIndex index = LinkIndex.build(List.of(old, fresh, b));
        assertThat(index.backlinks(old)).isEmpty();
        assertThat(title(index.backlinks(fresh))).containsExactly("B");
    }

    @Test
    void shortLineStaysUnchanged() {
        assertThat(LinkIndex.shorten("  [[A]] kurz  ", 2)).isEqualTo("[[A]] kurz");
    }

    @Test
    void longLineIsShortenedTo120Characters() {
        String line = "[[A]] " + "x".repeat(300);
        String k = LinkIndex.shorten(line, 0);
        assertThat(k).hasSize(LinkIndex.MAX_LINE_LENGTH).startsWith("[[A]] ").endsWith("…");
    }

    @Test
    void linkFarBackStaysVisible() {
        String line = "x".repeat(300) + " [[A]] " + "y".repeat(300);
        String k = LinkIndex.shorten(line, 301);
        assertThat(k).contains("[[A]]").hasSizeLessThanOrEqualTo(LinkIndex.MAX_LINE_LENGTH);
    }
}
