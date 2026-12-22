package de.florianzeidler.workaholic.domain;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.domain.LinkSuggestions.Suggestion;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class LinkSuggestionsTest {

    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");

    private static Note note(String title, int day) {
        Instant t = T0.plusSeconds(day * 86400L);
        return Note.create(t).withContent(title, "", t);
    }

    private static List<String> titles(List<Note> notes, String typed) {
        return LinkSuggestions.suggest(notes, typed).stream().map(Suggestion::title).toList();
    }

    // ---- filter and order

    @Test
    void wordStartBeforeInnerMatch() {
        List<Note> notes = List.of(note("Urlaubsplan", 3), note("Plan B", 1), note("Aplanung", 2));
        assertThat(titles(notes, "pla")).containsExactly("Plan B", "Urlaubsplan", "Aplanung");
    }

    @Test
    void matchesAtStartOfLaterWordCountAsWordStart() {
        List<Note> notes = List.of(note("Mein Plan", 1), note("Xplan", 5));
        assertThat(titles(notes, "plan")).containsExactly("Mein Plan", "Xplan");
    }

    @Test
    void ignoresCaseAndHandlesUmlauts() {
        List<Note> notes = List.of(note("Änderungen", 1), note("Übersicht", 2));
        assertThat(titles(notes, "ÄNDER")).containsExactly("Änderungen");
        assertThat(titles(notes, "übers")).containsExactly("Übersicht");
    }

    @Test
    void equalRankNewestFirst() {
        List<Note> notes = List.of(note("Alpha", 1), note("Almanach", 3), note("Alter", 2));
        assertThat(titles(notes, "al")).containsExactly("Almanach", "Alter", "Alpha");
    }

    @Test
    void emptyTextListsAllByModification() {
        List<Note> notes = List.of(note("A", 1), note("B", 2));
        assertThat(titles(notes, "")).containsExactly("B", "A");
    }

    @Test
    void limitedToTenEntries() {
        List<Note> notes = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            notes.add(note("Notiz " + i, i));
        }
        List<String> result = titles(notes, "notiz");
        assertThat(result).hasSize(10);
        assertThat(result.get(0)).isEqualTo("Notiz 24");
    }

    @Test
    void sameTitleOnlyOnce() {
        List<Note> notes = List.of(note("Doppelt", 1), note("doppelt", 2));
        assertThat(titles(notes, "dopp")).containsExactly("doppelt");
    }

    @Test
    void noMatchOffersNewNote() {
        List<Suggestion> result = LinkSuggestions.suggest(List.of(note("Eins", 1)), "Zwei ");
        assertThat(result).containsExactly(new Suggestion("Zwei", true));
    }

    @Test
    void nothingForEmptyTextWithoutNotes() {
        assertThat(LinkSuggestions.suggest(List.of(), "")).isEmpty();
    }

    // ---- recognizing the typing position

    @Test
    void findsOpenBrackets() {
        assertThat(LinkSuggestions.typing("Siehe [[Mei", 11))
                .contains(new LinkSuggestions.Typing(8, "Mei"));
        assertThat(LinkSuggestions.typing("[[", 2)).contains(new LinkSuggestions.Typing(2, ""));
    }

    @Test
    void noTypingWithoutBracketsOrAfterEnd() {
        assertThat(LinkSuggestions.typing("[Mei", 4)).isEmpty();
        assertThat(LinkSuggestions.typing("[[Titel]] danach", 16)).isEmpty();
        assertThat(LinkSuggestions.typing("[[Titel]", 8)).isEmpty();
    }

    @Test
    void barClosesTheList() {
        assertThat(LinkSuggestions.typing("[[Titel|Anz", 11)).isEmpty();
    }

    @Test
    void noTypingInInlineCode() {
        assertThat(LinkSuggestions.typing("`x [[Ti` y", 7)).isEmpty();
        assertThat(LinkSuggestions.typing("`x` [[Ti", 8)).isPresent();
    }

    // ---- insert

    @Test
    void insertAddsClosingBrackets() {
        var r = LinkSuggestions.insert("a [[Mei b", 4, 7, "Meine Notiz");
        assertThat(r.line()).isEqualTo("a [[Meine Notiz]] b");
        assertThat(r.caret()).isEqualTo("a [[Meine Notiz]]".length());
    }

    @Test
    void insertReusesExistingClosingBrackets() {
        var r = LinkSuggestions.insert("[[Mei]] b", 2, 5, "Meine Notiz");
        assertThat(r.line()).isEqualTo("[[Meine Notiz]] b");
        assertThat(r.caret()).isEqualTo(15);
        assertThat(LinkSuggestions.insert("[[Mei]", 2, 5, "X").line()).isEqualTo("[[X]]");
    }

    @Test
    void insertKeepsLabelBehindCaret() {
        var r = LinkSuggestions.insert("[[Mei|Text]] b", 2, 5, "Meine");
        assertThat(r.line()).isEqualTo("[[Meine|Text]] b");
        assertThat(r.caret()).isEqualTo("[[Meine|Text]]".length());
    }

    @Test
    void thousandNotesAreFilteredQuickly() {
        List<Note> notes = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            notes.add(note("Notiz Nummer " + i, i % 300));
        }
        long start = System.nanoTime();
        for (int i = 0; i < 20; i++) {
            LinkSuggestions.suggest(notes, "nummer 1");
        }
        long perCallMs = (System.nanoTime() - start) / 20 / 1_000_000;
        assertThat(perCallMs).isLessThan(50);
    }
}
