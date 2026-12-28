package de.florianzeidler.workaholic.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class WordListTest {

    private final WordList list = WordList.of(List.of("nicht", "Haus", "Hausaufgabe", "", "haus", "Haushalt", "Hase"));

    @Test
    void findsByBeginningIgnoringCaseInFrequencyOrder() {
        assertThat(list.startingWith("hau", 5)).containsExactly("Hausaufgabe", "Haushalt");
        assertThat(list.startingWith("hau", 4)).containsExactly("Haus", "Hausaufgabe", "haus", "Haushalt");
    }

    @Test
    void ignoresBlankLinesAndFindsNothingForUnknownPrefix() {
        assertThat(list.size()).isEqualTo(6);
        assertThat(list.startingWith("xyz", 3)).isEmpty();
    }

    @Test
    void worksWithLargeList() {
        List<String> words = new java.util.ArrayList<>();
        for (int i = 0; i < 100_000; i++) {
            words.add("wort" + Integer.toString(i, 36));
        }
        WordList big = WordList.of(words);
        assertThat(big.startingWith("wort10", 6)).first().isEqualTo("wort10");
        assertThat(big.startingWith("wort1000", 8)).contains("wort1000");
    }
}
