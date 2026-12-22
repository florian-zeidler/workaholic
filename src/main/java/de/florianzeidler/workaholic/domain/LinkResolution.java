package de.florianzeidler.workaholic.domain;

import java.util.Comparator;
import java.util.List;

/**
 * Result of resolving a link title.
 *
 * @param target the note found, or {@code null} if there is none
 * @param hitCount number of notes with this title (more than 1 = ambiguous)
 */
public record LinkResolution(Note target, int hitCount) {

    public boolean missing() {
        return target == null;
    }

    public boolean ambiguous() {
        return hitCount > 1;
    }

    /** With several matches, picks the most recently modified note. */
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

    /** Whether a note other than {@code n} itself has the same title. */
    public static boolean titleTaken(List<Note> notes, Note n, String title) {
        String t = Wikilinks.normalized(title);
        return !t.isEmpty() && notes.stream()
                .anyMatch(x -> !x.id().equals(n.id()) && Wikilinks.normalized(x.title()).equals(t));
    }
}
