package de.florianzeidler.workaholic.storage;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.domain.Note;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NoteRepositoryIT {

    @TempDir
    Path tmp;

    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void missingDataFolderIsCreated() {
        Path data = tmp.resolve("gibt-es-nicht");
        assertThat(new NoteRepository(data).load()).isEmpty();
        assertThat(data.resolve("notizen")).isDirectory();
    }

    @Test
    void emptyDataFolder() throws IOException {
        Files.createDirectories(tmp.resolve("notizen"));
        assertThat(new NoteRepository(tmp).load()).isEmpty();
    }

    @Test
    void saveAndReload() {
        NoteRepository repo = new NoteRepository(tmp);
        repo.load();
        Note n = Note.create(T0).withContent("Erste Notiz", "Hallo\nWelt", T0);
        repo.save(n);

        assertThat(tmp.resolve("notizen").resolve("erste-notiz.md")).isRegularFile();
        assertThat(new NoteRepository(tmp).load()).containsExactly(n);
    }

    @Test
    void changeOverwritesAndRenamesFile() {
        NoteRepository repo = new NoteRepository(tmp);
        repo.load();
        Note n = Note.create(T0).withContent("Alt", "a", T0);
        repo.save(n);
        Note n2 = n.withContent("Neu", "b", T0.plusSeconds(60));
        repo.save(n2);

        assertThat(tmp.resolve("notizen")).isDirectoryContaining(p -> p.getFileName().toString().equals("neu.md"))
                .isDirectoryNotContaining(p -> p.getFileName().toString().equals("alt.md"));
        assertThat(new NoteRepository(tmp).load()).containsExactly(n2);
    }

    @Test
    void equalTitlesGetCounterAndStayStable() {
        NoteRepository repo = new NoteRepository(tmp);
        repo.load();
        Note a = Note.create(T0).withContent("Gleich", "a", T0);
        Note b = Note.create(T0).withContent("Gleich", "b", T0);
        repo.save(a);
        repo.save(b);
        repo.save(b.withContent("Gleich", "b2", T0.plusSeconds(5)));

        assertThat(tmp.resolve("notizen").resolve("gleich.md")).isRegularFile();
        assertThat(tmp.resolve("notizen").resolve("gleich-2.md")).isRegularFile();
        assertThat(tmp.resolve("notizen").resolve("gleich-3.md")).doesNotExist();
        assertThat(new NoteRepository(tmp).load()).hasSize(2);
    }

    @Test
    void sortsByModifiedDateAndSkipsBrokenFiles() throws IOException {
        NoteRepository repo = new NoteRepository(tmp);
        repo.load();
        Note old = Note.create(T0).withContent("Alt", "", T0);
        Note fresh = Note.create(T0).withContent("Neu", "", T0.plusSeconds(10));
        repo.save(old);
        repo.save(fresh);
        Files.writeString(tmp.resolve("notizen").resolve("kaputt.md"), "nur text", StandardCharsets.UTF_8);
        Files.writeString(tmp.resolve("notizen").resolve("andere.txt"), "egal", StandardCharsets.UTF_8);

        List<Note> loaded = new NoteRepository(tmp).load();
        assertThat(loaded).containsExactly(fresh, old);
    }

    @Test
    void fileIsUtf8WithLf() throws IOException {
        NoteRepository repo = new NoteRepository(tmp);
        repo.load();
        repo.save(Note.create(T0).withContent("Ü", "ä\r\nö", T0));
        byte[] bytes = Files.readAllBytes(tmp.resolve("notizen").resolve("ue.md"));
        String s = new String(bytes, StandardCharsets.UTF_8);
        assertThat(s).contains("ä\nö").doesNotContain("\r");
    }
}
