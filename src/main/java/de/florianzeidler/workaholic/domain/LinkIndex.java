package de.florianzeidler.workaholic.domain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Link-Index im Speicher: welche Notiz verlinkt per Wikilink auf welchen Titel (Quelle → Ziele,
 * Ziel → Quellen). Wird je Notiz aktualisiert, ohne die übrigen neu zu lesen. Links sind über den
 * Titel gespeichert und werden erst bei der Abfrage aufgelöst, daher wirkt sich Umbenennen sofort aus.
 */
public final class LinkIndex {

    /** Maximale Länge einer Kontextzeile. */
    public static final int MAX_LINE_LENGTH = 120;

    private record Hit(String target, int lineStart, String line) {}

    private final Map<UUID, Note> notes = new HashMap<>();
    private final Map<UUID, List<Hit>> outgoing = new HashMap<>();
    private final Map<String, Set<UUID>> incoming = new HashMap<>();

    public static LinkIndex build(Collection<Note> all) {
        LinkIndex index = new LinkIndex();
        all.forEach(index::update);
        return index;
    }

    /** Nimmt eine neue Notiz auf oder ersetzt die bisherige mit derselben ID. */
    public void update(Note n) {
        remove(n.id());
        notes.put(n.id(), n);
        List<Hit> hits = hits(n.content());
        if (hits.isEmpty()) {
            return;
        }
        outgoing.put(n.id(), hits);
        for (Hit t : hits) {
            incoming.computeIfAbsent(t.target(), k -> new HashSet<>()).add(n.id());
        }
    }

    public void remove(UUID id) {
        notes.remove(id);
        List<Hit> old = outgoing.remove(id);
        if (old == null) {
            return;
        }
        for (Hit t : old) {
            Set<UUID> sources = incoming.get(t.target());
            if (sources != null) {
                sources.remove(id);
                if (sources.isEmpty()) {
                    incoming.remove(t.target());
                }
            }
        }
    }

    /**
     * Notizen, die auf {@code ziel} verlinken, nach Titel sortiert. Ein Link zählt, wenn sein Titel
     * zu {@code ziel} aufgelöst wird (bei gleichen Titeln: die zuletzt geänderte Notiz). Selbstverweise
     * entfallen.
     */
    public List<Backlink> backlinks(Note target) {
        String title = Wikilinks.normalized(target.title());
        Set<UUID> sources = incoming.get(title);
        if (title.isEmpty() || sources == null || !resolvesTo(target, title)) {
            return List.of();
        }
        List<Backlink> result = new ArrayList<>();
        for (UUID id : sources) {
            if (id.equals(target.id())) {
                continue;
            }
            List<String> lines = new ArrayList<>();
            int last = -1;
            for (Hit t : outgoing.get(id)) {
                if (t.target().equals(title) && t.lineStart() != last) {
                    lines.add(t.line());
                    last = t.lineStart();
                }
            }
            result.add(new Backlink(notes.get(id), lines));
        }
        result.sort(Comparator.comparing((Backlink r) -> r.source().title().toLowerCase())
                .thenComparing(r -> r.source().id()));
        return result;
    }

    private boolean resolvesTo(Note target, String title) {
        Note winner = null;
        for (Note n : notes.values()) {
            if (Wikilinks.normalized(n.title()).equals(title)
                    && (winner == null || n.modified().isAfter(winner.modified()))) {
                winner = n;
            }
        }
        return winner != null && winner.id().equals(target.id());
    }

    private static List<Hit> hits(String text) {
        List<Hit> result = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (Wikilinks.Link l : Wikilinks.find(text)) {
            int from = text.lastIndexOf('\n', l.start() - 1) + 1;
            int to = text.indexOf('\n', l.start());
            if (to < 0) {
                to = text.length();
            }
            String line = text.substring(from, to);
            if (line.endsWith("\r")) {
                line = line.substring(0, line.length() - 1);
            }
            // Je Ziel und Zeile nur ein Eintrag, auch bei mehreren Links in einer Zeile.
            String target = Wikilinks.normalized(l.target());
            if (seen.add(target + "\u0000" + from)) {
                result.add(new Hit(target, from, shorten(line, l.start() - from)));
            }
        }
        return result;
    }

    /** Kürzt eine Zeile auf {@link #MAX_LINE_LENGTH} Zeichen und hält dabei die Stelle des Links sichtbar. */
    static String shorten(String line, int linkStart) {
        String s = line.strip();
        int leadingBlanks = line.length() - line.stripLeading().length();
        if (s.length() <= MAX_LINE_LENGTH) {
            return s;
        }
        int pos = Math.max(0, linkStart - leadingBlanks);
        if (pos + 2 < MAX_LINE_LENGTH - 1) {
            return s.substring(0, MAX_LINE_LENGTH - 1) + "…";
        }
        int from = Math.min(pos - 20, s.length() - (MAX_LINE_LENGTH - 1));
        from = Math.max(from, 1);
        int to = Math.min(s.length(), from + MAX_LINE_LENGTH - 2);
        return "…" + s.substring(from, to) + (to < s.length() ? "…" : "");
    }
}
