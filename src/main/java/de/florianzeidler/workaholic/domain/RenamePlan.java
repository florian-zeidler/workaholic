package de.florianzeidler.workaholic.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Plan für das Anpassen der Links, wenn eine Notiz einen neuen Titel bekommt.
 *
 * @param links Anzahl der anzupassenden Links
 * @param geaenderte die Notizen mit angepasstem Text (nur solche, deren Text sich ändert)
 */
public record RenamePlan(int links, List<Note> changed) {

    public static final RenamePlan EMPTY = new RenamePlan(0, List.of());

    /**
     * Berechnet die Anpassung. Links werden nur angepasst, wenn der alte Titel die umbenannte Notiz
     * trifft (bei mehrdeutigem Titel: sie ist die zuletzt geänderte) und der neue Titel verlinkbar ist.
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
