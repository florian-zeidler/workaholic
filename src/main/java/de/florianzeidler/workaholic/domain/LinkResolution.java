package de.florianzeidler.workaholic.domain;

import java.util.Comparator;
import java.util.List;

/**
 * Ergebnis der Auflösung eines Linktitels.
 *
 * @param ziel die gefundene Notiz oder {@code null}, wenn es keine gibt
 * @param treffer Anzahl der Notizen mit diesem Titel (mehr als 1 = mehrdeutig)
 */
public record LinkResolution(Note target, int hitCount) {

    public boolean missing() {
        return target == null;
    }

    public boolean ambiguous() {
        return hitCount > 1;
    }

    /** Wählt bei mehreren Treffern die zuletzt geänderte Notiz. */
    public static LinkResolution resolve(List<Note> notes, String title) {
        String wanted = Wikilinks.normalized(title);
        if (wanted.isEmpty()) {
            return new LinkResolution(null, 0);
        }
        List<Note> hitCount = notes.stream()
                .filter(n -> Wikilinks.normalized(n.title()).equals(wanted))
                .toList();
        return new LinkResolution(hitCount.stream().max(Comparator.comparing(Note::modified)).orElse(null),
                hitCount.size());
    }

    /** Ob außer {@code n} selbst eine Notiz denselben Titel trägt. */
    public static boolean titleTaken(List<Note> notes, Note n, String title) {
        String t = Wikilinks.normalized(title);
        return !t.isEmpty() && notes.stream()
                .anyMatch(x -> !x.id().equals(n.id()) && Wikilinks.normalized(x.title()).equals(t));
    }
}
