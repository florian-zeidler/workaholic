package de.florianzeidler.workaholic.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Eine Notiz. Zeitstempel sind UTC auf Sekunden genau. */
public record Note(UUID id, String title, Instant created, Instant modified, String content) {

    public static final String TYPE = "notiz";

    public Note {
        Objects.requireNonNull(id);
        Objects.requireNonNull(title);
        Objects.requireNonNull(created);
        Objects.requireNonNull(modified);
        Objects.requireNonNull(content);
    }

    public static Note create(Instant now) {
        Instant t = now.truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        return new Note(UUID.randomUUID(), "", t, t, "");
    }

    public Note withContent(String newTitle, String newContent, Instant now) {
        return new Note(id, newTitle, created,
                now.truncatedTo(java.time.temporal.ChronoUnit.SECONDS), newContent);
    }
}
