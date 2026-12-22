package de.florianzeidler.workaholic.storage;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.domain.LinkResolution;
import de.florianzeidler.workaholic.domain.Note;
import de.florianzeidler.workaholic.domain.RenamePlan;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WikilinkIT {

    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant T1 = Instant.parse("2026-02-01T00:00:00Z");

    @TempDir
    Path data;

    private Note createNote(NoteRepository repo, String title, String content, Instant timestamp) {
        Note n = Note.create(timestamp).withContent(title, content, timestamp);
        repo.save(n);
        return n;
    }

    @Test
    void renameAdjustsLinksInSeveralFilesAndLeavesOthersByteIdentical() throws IOException {
        NoteRepository repo = new NoteRepository(data);
        Note target = createNote(repo, "Alt", "Inhalt", T0);
        createNote(repo, "Eins", "Siehe [[Alt]] und [[alt|dort]].\nÄÖ `[[Alt]]`", T0);
        createNote(repo, "Zwei", "```\n[[Alt]]\n```\n[[ALT]]", T0);
        createNote(repo, "Drei", "Kein Link, nur [[Anderes]].\r\nZeile", T0);
        Path three = data.resolve("notizen").resolve("drei.md");
        byte[] before = Files.readAllBytes(three);

        NoteRepository fresh = new NoteRepository(data);
        List<Note> all = fresh.load();
        RenamePlan plan = RenamePlan.plan(all, target, "Neu", T1);
        assertThat(plan.links()).isEqualTo(3);
        assertThat(plan.changed()).hasSize(2);
        plan.changed().forEach(fresh::save);

        String one = Files.readString(data.resolve("notizen").resolve("eins.md"));
        assertThat(one).endsWith("---\nSiehe [[Neu]] und [[Neu|dort]].\nÄÖ `[[Alt]]`");
        String two = Files.readString(data.resolve("notizen").resolve("zwei.md"));
        assertThat(two).endsWith("---\n```\n[[Alt]]\n```\n[[Neu]]");
        assertThat(Files.readAllBytes(three)).isEqualTo(before);
        assertThat(data.resolve("notizen").resolve("alt.md")).isRegularFile();
    }

    @Test
    void missingAndAmbiguousTargetsAreResolved() {
        NoteRepository repo = new NoteRepository(data);
        createNote(repo, "Ziel", "alt", T0);
        Note newer = createNote(repo, "ziel", "neu", T1);
        createNote(repo, "Einzel", "x", T0);

        List<Note> all = new NoteRepository(data).load();
        LinkResolution more = LinkResolution.resolve(all, "ZIEL");
        assertThat(more.ambiguous()).isTrue();
        assertThat(more.target().id()).isEqualTo(newer.id());
        assertThat(LinkResolution.resolve(all, " einzel ").hitCount()).isEqualTo(1);
        assertThat(LinkResolution.resolve(all, "Gibt es nicht").missing()).isTrue();
    }
}
