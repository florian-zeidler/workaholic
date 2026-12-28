package de.florianzeidler.workaholic.domain;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.domain.MarkdownLines.LineKind;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class WordCompletionTest {

    private static Optional<WordCompletion.Typing> md(String line) {
        return WordCompletion.typing(line, line.length(), LineKind.NORMAL);
    }

    @Test
    void wordAtCaretFromThreeLetters() {
        assertThat(WordCompletion.typing("Das Hau", 7)).contains(new WordCompletion.Typing(4, "Hau"));
        assertThat(WordCompletion.typing("Das Ha", 6)).isEmpty();
    }

    @Test
    void caretInTheMiddleOfAWordGivesNothing() {
        assertThat(WordCompletion.typing("Haus", 3)).isEmpty();
        assertThat(WordCompletion.typing("Haus", 4)).isPresent();
    }

    @Test
    void caretBeforeSpaceCounts() {
        assertThat(WordCompletion.typing("Hau etwas", 3)).contains(new WordCompletion.Typing(0, "Hau"));
    }

    @Test
    void umlautsAndEszettBelongToTheWord() {
        assertThat(WordCompletion.typing("Fu", 2)).isEmpty();
        assertThat(WordCompletion.typing("Fuß", 3)).contains(new WordCompletion.Typing(0, "Fuß"));
        assertThat(WordCompletion.typing("Übergr", 6)).contains(new WordCompletion.Typing(0, "Übergr"));
    }

    @Test
    void hyphenStartsANewWord() {
        assertThat(WordCompletion.typing("Nord-Sü", 7)).isEmpty();
        assertThat(WordCompletion.typing("Nord-Süd", 8)).contains(new WordCompletion.Typing(5, "Süd"));
    }

    @Test
    void digitsEndAWord() {
        assertThat(WordCompletion.typing("12abc", 5)).contains(new WordCompletion.Typing(2, "abc"));
        assertThat(WordCompletion.typing("ab1", 3)).isEmpty();
    }

    @Test
    void noWordInInlineCode() {
        assertThat(WordCompletion.typing("Ein `Hau`", 8, LineKind.NORMAL)).isEmpty();
        assertThat(md("Ein `code` Hau")).isPresent();
    }

    @Test
    void noWordInWebAddressOrLinkTarget() {
        assertThat(md("Siehe https://example.org/Hau")).isEmpty();
        assertThat(md("Siehe www.beispiel")).isEmpty();
        assertThat(md("Siehe [Text](ordner/Hau")).isEmpty();
        assertThat(md("Siehe [Text](ordner/Haus) und Hau")).isPresent();
    }

    @Test
    void noWordInCodeBlock() {
        assertThat(WordCompletion.typing("Hau", 3, LineKind.CODE)).isEmpty();
    }

    @Test
    void noWordInsideWikilinkTitle() {
        assertThat(md("Siehe [[Hau")).isEmpty();
        assertThat(WordCompletion.typing("Siehe [[Hau]]", 11, LineKind.NORMAL)).isEmpty();
        assertThat(md("Siehe [[Haus]] Hau")).isPresent();
    }

    @Test
    void capitalizedInputGivesCapitalizedSuggestion() {
        assertThat(WordCompletion.adapt("Sch", "schreiben")).isEqualTo("Schreiben");
        assertThat(WordCompletion.adapt("sch", "Schreiben")).isEqualTo("Schreiben");
        assertThat(WordCompletion.adapt("hau", "haus")).isEqualTo("haus");
    }

    @Test
    void insertReplacesWordWithoutSpace() {
        var r = WordCompletion.insert("Das Hau ist", 4, 7, "Haus");
        assertThat(r.line()).isEqualTo("Das Haus ist");
        assertThat(r.caret()).isEqualTo(8);
    }

    @Test
    void wordsOfANoteSkipCodeAndAddresses() {
        var words = WordCompletion.words("Gartenarbeit",
                "Gartenarbeit heute\n`geheim` Wurzel https://beispiel.org/adresse\n```\nblockwort\n```\nkurz");
        assertThat(words).containsEntry("Gartenarbeit", 2).containsEntry("heute", 1).containsEntry("Wurzel", 1)
                .doesNotContainKeys("geheim", "adresse", "blockwort", "kurz");
    }
}
