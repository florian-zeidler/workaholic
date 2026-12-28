package de.florianzeidler.workaholic.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class WordSuggesterTest {

    private static final Instant T = Instant.parse("2026-01-01T00:00:00Z");

    private static WordSuggester suggester(String ownText, String... listWords) {
        WordSuggester s = new WordSuggester();
        s.own().update(Note.create(T).withContent("", ownText, T));
        s.setList(WordList.of(List.of(listWords)));
        return s;
    }

    @Test
    void ownWordsComeBeforeTheList() {
        var s = suggester("Hausmeisterei Hausmeisterei", "Hausarbeit", "Haushalt");
        assertThat(s.suggest("hau")).containsExactly("Hausmeisterei", "Hausarbeit", "Haushalt");
    }

    @Test
    void worksWithoutListAndAtMostFiveEntries() {
        WordSuggester s = new WordSuggester();
        assertThat(s.suggest("hau")).isEmpty();
        s.setList(WordList.of(List.of("hausa", "hausb", "hausc", "hausd", "hause", "hausf")));
        assertThat(s.suggest("hau")).hasSize(5).doesNotContain("hausf");
    }

    @Test
    void mustBeAtLeastTwoLettersLonger() {
        var s = suggester("", "Haus", "Hausa", "Hausab");
        assertThat(s.suggest("hau")).containsExactly("Hausa", "Hausab");
        assertThat(s.suggest("haus")).containsExactly("Hausab");
    }

    @Test
    void spellingOfTheSourceAndCapitalizedInput() {
        var s = suggester("", "Haus", "Hausa", "schreiben", "Schreibtisch");
        assertThat(s.suggest("hau")).containsExactly("Hausa");
        assertThat(s.suggest("Sch")).containsExactly("Schreiben", "Schreibtisch");
        assertThat(s.suggest("sch")).containsExactly("schreiben", "Schreibtisch");
    }

    @Test
    void identicalSuggestionsOnlyOnce() {
        var s = suggester("schreiben schreiben", "Schreiben", "schreiben");
        assertThat(s.suggest("Sch")).containsExactly("Schreiben");
    }
}
