package de.florianzeidler.workaholic.domain;

import java.util.Comparator;
import java.util.List;

/**
 * Ergebnis der Auflösung eines Linktitels.
 *
 * @param ziel die gefundene Notiz oder {@code null}, wenn es keine gibt
 * @param treffer Anzahl der Notizen mit diesem Titel (mehr als 1 = mehrdeutig)
 */
public record Aufloesung(Notiz ziel, int treffer) {

    public boolean fehlt() {
        return ziel == null;
    }

    public boolean mehrdeutig() {
        return treffer > 1;
    }

    /** Wählt bei mehreren Treffern die zuletzt geänderte Notiz. */
    public static Aufloesung aufloesen(List<Notiz> notizen, String titel) {
        String gesucht = Wikilinks.normalisiert(titel);
        if (gesucht.isEmpty()) {
            return new Aufloesung(null, 0);
        }
        List<Notiz> treffer = notizen.stream()
                .filter(n -> Wikilinks.normalisiert(n.titel()).equals(gesucht))
                .toList();
        return new Aufloesung(treffer.stream().max(Comparator.comparing(Notiz::geaendert)).orElse(null),
                treffer.size());
    }

    /** Ob außer {@code n} selbst eine Notiz denselben Titel trägt. */
    public static boolean titelVergeben(List<Notiz> notizen, Notiz n, String titel) {
        String t = Wikilinks.normalisiert(titel);
        return !t.isEmpty() && notizen.stream()
                .anyMatch(x -> !x.id().equals(n.id()) && Wikilinks.normalisiert(x.titel()).equals(t));
    }
}
