package de.florianzeidler.workaholic.domain;

import de.florianzeidler.workaholic.domain.MarkdownZeilen.Art;
import de.florianzeidler.workaholic.domain.MarkdownZeilen.Bereich;
import de.florianzeidler.workaholic.domain.MarkdownZeilen.Stil;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Formatierte Anzeige einer Zeile: Markierungen sind ausgeblendet (Listenpunkt und Checkbox
 * werden durch Zeichen ersetzt). Merkt sich, welches Anzeigezeichen aus welchem Zeichen der
 * Quellzeile stammt. Die Quellzeile selbst wird nie verändert.
 */
public final class ZeilenAnzeige {

    public static final String PUNKT = "• ";
    public static final String BOX_OFFEN = "☐ ";
    public static final String BOX_ERLEDIGT = "☑ ";

    /** Stil für Anzeigezeichen {@code [start, ende)}. */
    public record Lauf(int start, int ende, Set<Stil> stile, boolean markierung) {}

    private final String quelle;
    private final String text;
    private final int[] zuQuelle;
    private final List<Lauf> laeufe;
    private final int checkboxIndex;

    private ZeilenAnzeige(String quelle, String text, int[] zuQuelle, List<Lauf> laeufe, int checkboxIndex) {
        this.quelle = quelle;
        this.text = text;
        this.zuQuelle = zuQuelle;
        this.laeufe = laeufe;
        this.checkboxIndex = checkboxIndex;
    }

    /** Formatierte Anzeige; ausgeblendete Markierungen kommen nicht vor. */
    public static ZeilenAnzeige von(String quelle, List<Bereich> bereiche) {
        boolean hatBox = bereiche.stream().anyMatch(b -> b.stile().contains(Stil.CHECKBOX_OFFEN)
                || b.stile().contains(Stil.CHECKBOX_ERLEDIGT));
        StringBuilder sb = new StringBuilder();
        List<Integer> map = new ArrayList<>();
        List<Lauf> laeufe = new ArrayList<>();
        int box = -1;
        for (Bereich b : bereiche) {
            String anzeige;
            if (b.art() == Art.TEXT) {
                anzeige = b.text(quelle);
            } else if (b.stile().contains(Stil.CHECKBOX_OFFEN)) {
                anzeige = BOX_OFFEN;
                box = b.start() + 1;
            } else if (b.stile().contains(Stil.CHECKBOX_ERLEDIGT)) {
                anzeige = BOX_ERLEDIGT;
                box = b.start() + 1;
            } else if (b.stile().contains(Stil.LISTE) && !b.stile().contains(Stil.NUMMERIERT) && !hatBox) {
                anzeige = PUNKT;
            } else {
                anzeige = "";
            }
            if (anzeige.isEmpty()) {
                continue;
            }
            int von = sb.length();
            sb.append(anzeige);
            for (int i = 0; i < anzeige.length(); i++) {
                map.add(b.art() == Art.TEXT ? b.start() + i : b.start());
            }
            laeufe.add(new Lauf(von, sb.length(), b.stile(), false));
        }
        map.add(quelle.length());
        int[] m = map.stream().mapToInt(Integer::intValue).toArray();
        return new ZeilenAnzeige(quelle, sb.toString(), m, laeufe, box);
    }

    /** Rohe Anzeige: Quelltext unverändert, aber mit den Stilen der Bereiche. */
    public static ZeilenAnzeige roh(String quelle, List<Bereich> bereiche) {
        int[] m = new int[quelle.length() + 1];
        for (int i = 0; i < m.length; i++) {
            m[i] = i;
        }
        List<Lauf> laeufe = new ArrayList<>();
        for (Bereich b : bereiche) {
            EnumSet<Stil> s = b.stile().isEmpty() ? EnumSet.noneOf(Stil.class) : EnumSet.copyOf(b.stile());
            laeufe.add(new Lauf(b.start(), b.ende(), s, b.art() == Art.MARKIERUNG));
        }
        return new ZeilenAnzeige(quelle, quelle, m, laeufe, -1);
    }

    public String text() {
        return text;
    }

    public List<Lauf> laeufe() {
        return laeufe;
    }

    /** Stellen im Quelltext, die dem Anzeigeversatz {@code d} (0 bis Länge) entsprechen. */
    public int quellVersatz(int d) {
        return zuQuelle[Math.max(0, Math.min(d, text.length()))];
    }

    /** Kleinster Anzeigeversatz, der nicht vor dem Quellversatz {@code q} liegt. */
    public int anzeigeVersatz(int q) {
        for (int d = 0; d < zuQuelle.length; d++) {
            if (zuQuelle[d] >= q) {
                return d;
            }
        }
        return text.length();
    }

    /** Stile des Anzeigezeichens {@code d}; leer außerhalb. */
    public Set<Stil> stileAn(int d) {
        for (Lauf l : laeufe) {
            if (d >= l.start() && d < l.ende()) {
                return l.stile();
            }
        }
        return Set.of();
    }

    /** Index des Zeichens zwischen den Klammern der Checkbox in der Quellzeile, oder -1. */
    public int checkboxQuellIndex() {
        return checkboxIndex;
    }

    public String quelle() {
        return quelle;
    }
}
