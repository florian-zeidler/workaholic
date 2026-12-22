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
    public static final int MAX_ZEILE = 120;

    private record Treffer(String ziel, int zeilenStart, String zeile) {}

    private final Map<UUID, Notiz> notizen = new HashMap<>();
    private final Map<UUID, List<Treffer>> ausgehend = new HashMap<>();
    private final Map<String, Set<UUID>> eingehend = new HashMap<>();

    public static LinkIndex aufbauen(Collection<Notiz> alle) {
        LinkIndex index = new LinkIndex();
        alle.forEach(index::aktualisieren);
        return index;
    }

    /** Nimmt eine neue Notiz auf oder ersetzt die bisherige mit derselben ID. */
    public void aktualisieren(Notiz n) {
        entfernen(n.id());
        notizen.put(n.id(), n);
        List<Treffer> treffer = treffer(n.inhalt());
        if (treffer.isEmpty()) {
            return;
        }
        ausgehend.put(n.id(), treffer);
        for (Treffer t : treffer) {
            eingehend.computeIfAbsent(t.ziel(), k -> new HashSet<>()).add(n.id());
        }
    }

    public void entfernen(UUID id) {
        notizen.remove(id);
        List<Treffer> alt = ausgehend.remove(id);
        if (alt == null) {
            return;
        }
        for (Treffer t : alt) {
            Set<UUID> quellen = eingehend.get(t.ziel());
            if (quellen != null) {
                quellen.remove(id);
                if (quellen.isEmpty()) {
                    eingehend.remove(t.ziel());
                }
            }
        }
    }

    /**
     * Notizen, die auf {@code ziel} verlinken, nach Titel sortiert. Ein Link zählt, wenn sein Titel
     * zu {@code ziel} aufgelöst wird (bei gleichen Titeln: die zuletzt geänderte Notiz). Selbstverweise
     * entfallen.
     */
    public List<Rueckverweis> rueckverweise(Notiz ziel) {
        String titel = Wikilinks.normalisiert(ziel.titel());
        Set<UUID> quellen = eingehend.get(titel);
        if (titel.isEmpty() || quellen == null || !aufgeloestZu(ziel, titel)) {
            return List.of();
        }
        List<Rueckverweis> ergebnis = new ArrayList<>();
        for (UUID id : quellen) {
            if (id.equals(ziel.id())) {
                continue;
            }
            List<String> zeilen = new ArrayList<>();
            int letzte = -1;
            for (Treffer t : ausgehend.get(id)) {
                if (t.ziel().equals(titel) && t.zeilenStart() != letzte) {
                    zeilen.add(t.zeile());
                    letzte = t.zeilenStart();
                }
            }
            ergebnis.add(new Rueckverweis(notizen.get(id), zeilen));
        }
        ergebnis.sort(Comparator.comparing((Rueckverweis r) -> r.quelle().titel().toLowerCase())
                .thenComparing(r -> r.quelle().id()));
        return ergebnis;
    }

    private boolean aufgeloestZu(Notiz ziel, String titel) {
        Notiz gewinner = null;
        for (Notiz n : notizen.values()) {
            if (Wikilinks.normalisiert(n.titel()).equals(titel)
                    && (gewinner == null || n.geaendert().isAfter(gewinner.geaendert()))) {
                gewinner = n;
            }
        }
        return gewinner != null && gewinner.id().equals(ziel.id());
    }

    private static List<Treffer> treffer(String text) {
        List<Treffer> ergebnis = new ArrayList<>();
        Set<String> gesehen = new LinkedHashSet<>();
        for (Wikilinks.Link l : Wikilinks.finden(text)) {
            int von = text.lastIndexOf('\n', l.start() - 1) + 1;
            int bis = text.indexOf('\n', l.start());
            if (bis < 0) {
                bis = text.length();
            }
            String zeile = text.substring(von, bis);
            if (zeile.endsWith("\r")) {
                zeile = zeile.substring(0, zeile.length() - 1);
            }
            // Je Ziel und Zeile nur ein Eintrag, auch bei mehreren Links in einer Zeile.
            String ziel = Wikilinks.normalisiert(l.ziel());
            if (gesehen.add(ziel + "\u0000" + von)) {
                ergebnis.add(new Treffer(ziel, von, kuerzen(zeile, l.start() - von)));
            }
        }
        return ergebnis;
    }

    /** Kürzt eine Zeile auf {@link #MAX_ZEILE} Zeichen und hält dabei die Stelle des Links sichtbar. */
    static String kuerzen(String zeile, int linkStart) {
        String s = zeile.strip();
        int abzug = zeile.length() - zeile.stripLeading().length();
        if (s.length() <= MAX_ZEILE) {
            return s;
        }
        int pos = Math.max(0, linkStart - abzug);
        if (pos + 2 < MAX_ZEILE - 1) {
            return s.substring(0, MAX_ZEILE - 1) + "…";
        }
        int von = Math.min(pos - 20, s.length() - (MAX_ZEILE - 1));
        von = Math.max(von, 1);
        int bis = Math.min(s.length(), von + MAX_ZEILE - 2);
        return "…" + s.substring(von, bis) + (bis < s.length() ? "…" : "");
    }
}
