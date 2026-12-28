package de.florianzeidler.workaholic.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class WordListResourceTest {

    private static final String BASE = "/de/florianzeidler/workaholic/words/";

    private static String read(String name) throws IOException {
        try (var in = WordListResourceTest.class.getResourceAsStream(BASE + name)) {
            assertThat(in).as(name).isNotNull();
            var decoder = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT);
            try {
                return decoder.decode(java.nio.ByteBuffer.wrap(in.readAllBytes())).toString();
            } catch (CharacterCodingException e) {
                throw new AssertionError(name + " is not UTF-8", e);
            }
        }
    }

    @Test
    void listAndLicenseAreShipped() throws IOException {
        assertThat(read("words-de-license.txt")).isNotBlank();
        assertThat(read("words-de.txt")).isNotBlank();
    }

    @Test
    void listHasNoBlankLinesNoDuplicatesNoNumbers() throws IOException {
        List<String> lines = read("words-de.txt").lines().toList();
        assertThat(lines).isNotEmpty().noneMatch(String::isBlank);
        assertThat(lines).noneMatch(l -> l.chars().anyMatch(Character::isDigit));
        assertThat(new HashSet<>(lines)).hasSameSizeAs(lines);
    }

    @Test
    void loadedListFindsWords() {
        var list = WordLists.read(WordLists.GERMAN);
        assertThat(list.size()).isGreaterThan(1000);
        assertThat(list.startingWith("hau", 5)).isNotEmpty().allMatch(w -> w.toLowerCase().startsWith("hau"));
    }
}
