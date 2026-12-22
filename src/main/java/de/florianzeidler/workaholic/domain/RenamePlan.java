package de.florianzeidler.workaholic.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Plan for adjusting links when a note gets a new title.
 *
 * @param links number of links to adjust
 * @param changed the notes with adjusted text (only those whose text changes)
 */
public record RenamePlan(int links, List<Note> changed) {

    public static final RenamePlan EMPTY = new RenamePlan(0, List.of());

    /**
     * Computes the adjustment. Links are only adjusted if the old title resolves to the renamed note
     * (for an ambiguous title: it is the most recently modified one) and the new title can be linked.
     */
    public static RenamePlan plan(List<Note> all, Note renamed, String newTitle, Instant now) {
        String old = renamed.title();
        if (Wikilinks.normalized(old).isEmpty() || !Wikilinks.linkable(newTitle)
                || Wikilinks.normalized(old).equals(Wikilinks.normalized(newTitle))) {
            return EMPTY;
        }
        LinkResolution a = LinkResolution.resolve(all, old);
        if (a.target() == null || !a.target().id().equals(renamed.id())) {
            return EMPTY;
        }
        int total = 0;
        List<Note> modified = new ArrayList<>();
        for (Note n : all) {
            if (n.id().equals(renamed.id())) {
                continue;
            }
            int count = Wikilinks.count(n.content(), old);
            if (count == 0) {
                continue;
            }
            String fresh = Wikilinks.rename(n.content(), old, newTitle);
            if (!fresh.equals(n.content())) {
                total += count;
                modified.add(n.withContent(n.title(), fresh, now));
            }
        }
        return new RenamePlan(total, modified);
    }
}
