package de.florianzeidler.workaholic.storage;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.domain.Note;
import de.florianzeidler.workaholic.domain.OwnWords;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OwnWordsIT {

    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");

    @TempDir
    Path data;

    private static Note note(String title, String content) {
        return Note.create(T0).withContent(title, content, T0);
    }

    @Test
    void ownWordsFromFilesAfterLoadingAndAfterSaving() {
        NoteRepository repo = new NoteRepository(data);
        Note a = note("Pflanzenpflege", "Die Pflanzenpflege im Winter");
        repo.save(a);
        repo.save(note("Anderes", "Nichts Besonderes"));

        OwnWords words = OwnWords.build(new NoteRepository(data).load());
        assertThat(words.startingWith("pfla", 6)).containsExactly("Pflanzenpflege");
        assertThat(words.startingWith("bes", 5)).isEmpty();

        Note changed = a.withContent("Pflanzenpflege", "Besonderes Besonderes", T0.plusSeconds(5));
        repo.save(changed);
        words.update(changed);

        OwnWords fresh = OwnWords.build(new NoteRepository(data).load());
        assertThat(words.startingWith("bes", 5)).containsExactly("Besonderes").isEqualTo(fresh.startingWith("bes", 5));
        assertThat(words.startingWith("pfla", 6)).isEqualTo(fresh.startingWith("pfla", 6)).isEmpty();
    }

    @Test
    void thousandNotesAreFast() {
        OwnWords words = new OwnWords();
        for (int i = 0; i < 1000; i++) {
            words.update(note("Notiz " + i, "Wochenplanung Projektbesprechung Einkaufsliste Notiz" + i % 50
                    + "\nWochenplanung für die nächste Woche mit Projektbesprechung"));
        }
        long start = System.nanoTime();
        for (int i = 0; i < 100; i++) {
            assertThat(words.startingWith("woch", 6)).isNotEmpty();
        }
        assertThat((System.nanoTime() - start) / 1_000_000 / 100).isLessThan(50);
    }
}
