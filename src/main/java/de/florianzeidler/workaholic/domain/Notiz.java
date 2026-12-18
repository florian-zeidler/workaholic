package de.florianzeidler.workaholic.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Eine Notiz. Zeitstempel sind UTC auf Sekunden genau. */
public record Notiz(UUID id, String titel, Instant erstellt, Instant geaendert, String inhalt) {

    public static final String TYP = "notiz";

    public Notiz {
        Objects.requireNonNull(id);
        Objects.requireNonNull(titel);
        Objects.requireNonNull(erstellt);
        Objects.requireNonNull(geaendert);
        Objects.requireNonNull(inhalt);
    }

    public static Notiz neu(Instant jetzt) {
        Instant t = jetzt.truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        return new Notiz(UUID.randomUUID(), "", t, t, "");
    }

    public Notiz mitInhalt(String neuerTitel, String neuerInhalt, Instant jetzt) {
        return new Notiz(id, neuerTitel, erstellt,
                jetzt.truncatedTo(java.time.temporal.ChronoUnit.SECONDS), neuerInhalt);
    }
}
