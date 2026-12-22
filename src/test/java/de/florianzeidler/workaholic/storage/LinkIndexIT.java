package de.florianzeidler.workaholic.storage;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.domain.LinkIndex;
import de.florianzeidler.workaholic.domain.Note;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LinkIndexIT {

    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");

    @TempDir
    Path data;

    private Note createNote(NoteRepository repo, String title, String content) {
        Note n = Note.create(T0).withContent(title, content, T0);
        repo.save(n);
        return n;
    }

    @Test
    void incrementallyUpdatedIndexEqualsFreshlyBuiltOne() {
        NoteRepository repo = new NoteRepository(data);
        Note a = createNote(repo, "A", "Text");
        Note b = createNote(repo, "B", "[[A]]");
        Note c = createNote(repo, "C", "[[A|a]] und [[B]]");
        LinkIndex index = LinkIndex.build(repo.load());
        assertThat(index.backlinks(a)).hasSize(2);

        Note c2 = c.withContent("C", "kein Link mehr\nnur [[B]]", T0.plusSeconds(5));
        repo.save(c2);
        index.update(c2);

        LinkIndex fresh = LinkIndex.build(new NoteRepository(data).load());
        for (Note n : List.of(a, b, c2)) {
            assertThat(index.backlinks(n)).as(n.title()).isEqualTo(fresh.backlinks(n));
        }
        assertThat(index.backlinks(a)).hasSize(1);
    }

    @Test
    void buildWithThousandNotesIsFast() {
        NoteRepository repo = new NoteRepository(data);
        for (int i = 0; i < 1000; i++) {
            createNote(repo, "Notiz " + i, "Text\nSiehe [[Notiz " + ((i + 1) % 1000) + "]] und [[Notiz 0]].");
        }
        long start = System.nanoTime();
        LinkIndex index = LinkIndex.build(new NoteRepository(data).load());
        Duration duration = Duration.ofNanos(System.nanoTime() - start);
        System.out.println("Laden und Index fuer 1000 Notizen: " + duration.toMillis() + " ms");
        Note zero = new NoteRepository(data).load().stream()
                .filter(n -> n.title().equals("Notiz 0")).findFirst().orElseThrow();
        assertThat(index.backlinks(zero)).hasSize(999);
        assertThat(duration).isLessThan(Duration.ofSeconds(5));
    }
}
