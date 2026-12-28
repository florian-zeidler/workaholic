package de.florianzeidler.workaholic.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class OwnWordsTest {

    private static final Instant T = Instant.parse("2026-01-01T00:00:00Z");

    private static Note note(String title, String content) {
        return Note.create(T).withContent(title, content, T);
    }

    @Test
    void wordCountsFromTwoOccurrencesOverTitlesAndTexts() {
        OwnWords words = OwnWords.build(List.of(note("Gartenzaun", "Der Gartenzaun ist neu"),
                note("Einmalwort", "Etwas anderes")));
        assertThat(words.startingWith("gart", 6)).containsExactly("Gartenzaun");
        assertThat(words.startingWith("einm", 6)).isEmpty();
    }

    @Test
    void sortedByFrequencyThenAlphabetically() {
        OwnWords words = OwnWords.build(List.of(
                note("", "Zebrafell Zebrafell Zebraherde Zebraherde Zebraherde Zebrabaum Zebrabaum")));
        assertThat(words.startingWith("zebra", 6)).containsExactly("Zebraherde", "Zebrabaum", "Zebrafell");
    }

    @Test
    void spellingIsTheMostFrequentOne() {
        OwnWords words = OwnWords.build(List.of(note("", "Baustelle baustelle baustelle")));
        assertThat(words.startingWith("bau", 5)).containsExactly("baustelle");
    }

    @Test
    void updateAndRemoveAdjustTheCounts() {
        Note a = note("", "Gartenhaus Gartenhaus");
        OwnWords words = OwnWords.build(List.of(a));
        assertThat(words.startingWith("gart", 5)).containsExactly("Gartenhaus");
        words.update(a.withContent("", "Gartenhaus", T));
        assertThat(words.startingWith("gart", 5)).isEmpty();
        words.update(a.withContent("", "Gartenhaus Gartenhaus Gartenhaus", T));
        assertThat(words.startingWith("gart", 5)).containsExactly("Gartenhaus");
        words.remove(a.id());
        assertThat(words.startingWith("gart", 5)).isEmpty();
    }

    @Test
    void countsAcrossNotes() {
        OwnWords words = new OwnWords();
        words.update(note("", "Gartenhaus"));
        assertThat(words.startingWith("gart", 5)).isEmpty();
        words.update(note("Gartenhaus", ""));
        assertThat(words.startingWith("gart", 5)).containsExactly("Gartenhaus");
    }
}
