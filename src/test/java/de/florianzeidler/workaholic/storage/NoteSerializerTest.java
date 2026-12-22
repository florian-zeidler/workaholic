package de.florianzeidler.workaholic.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.florianzeidler.workaholic.domain.Note;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NoteSerializerTest {

    private static Note note(String title, String content) {
        return new Note(UUID.randomUUID(), title, Instant.parse("2026-01-02T03:04:05Z"),
                Instant.parse("2026-02-03T04:05:06Z"), content);
    }

    @Test
    void roundTrip() {
        Note n = note("Grüße: \"Welt\" # 1", "# Überschrift\n\nText mit ---\n---\nund Umlauten äöüß\n");
        assertThat(NoteSerializer.read(NoteSerializer.write(n))).isEqualTo(n);
    }

    @Test
    void roundTripEmpty() {
        Note n = note("", "");
        assertThat(NoteSerializer.read(NoteSerializer.write(n))).isEqualTo(n);
    }

    @Test
    void roundTripTitleThatLooksLikeYaml() {
        for (String t : new String[] {"true", "123", "null", "- a", "a: b", "'x'", " eingerückt "}) {
            Note n = note(t, "x");
            assertThat(NoteSerializer.read(NoteSerializer.write(n)).title()).isEqualTo(t);
        }
    }

    @Test
    void writesReadableFormatWithLf() {
        String s = NoteSerializer.write(note("Titel", "Inhalt"));
        assertThat(s).startsWith("---\nid: ").contains("\ntyp: notiz\n").contains("\ntitel: Titel\n")
                .contains("\nerstellt: '2026-01-02T03:04:05Z'\n").endsWith("\n---\nInhalt")
                .doesNotContain("\r");
    }

    @Test
    void readsUnquotedTimestamps() {
        String s = "---\nid: 56cd8fa9-bfb3-465d-825a-35dd467aff81\ntyp: notiz\ntitel: T\n"
                + "erstellt: 2026-01-02T03:04:05Z\ngeaendert: 2026-02-03T04:05:06Z\n---\nx";
        Note n = NoteSerializer.read(s);
        assertThat(n.created()).isEqualTo(Instant.parse("2026-01-02T03:04:05Z"));
        assertThat(n.modified()).isEqualTo(Instant.parse("2026-02-03T04:05:06Z"));
    }

    @Test
    void readsCrLf() {
        String s = NoteSerializer.write(note("T", "a\nb")).replace("\n", "\r\n");
        assertThat(NoteSerializer.read(s).content()).isEqualTo("a\nb");
    }

    @Test
    void malformedFilesThrow() {
        assertThatThrownBy(() -> NoteSerializer.read("kein front matter"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> NoteSerializer.read("---\nid: x\n"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> NoteSerializer.read("---\ntyp: notiz\n---\n"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> NoteSerializer.read("---\n: [\n---\n"))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void fileWithGermanKeysIsWrittenBackByteIdentical() {
        String file = "---\nid: 56cd8fa9-bfb3-465d-825a-35dd467aff81\ntyp: notiz\ntitel: Grüße\n"
                + "erstellt: '2026-01-02T03:04:05Z'\ngeaendert: '2026-02-03T04:05:06Z'\n---\nInhalt\näöü";
        assertThat(NoteSerializer.write(NoteSerializer.read(file))).isEqualTo(file);
    }
}
