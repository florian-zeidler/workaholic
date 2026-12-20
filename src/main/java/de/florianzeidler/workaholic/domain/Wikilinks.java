package de.florianzeidler.workaholic.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Erkennt und ersetzt Wikilinks ({@code [[Titel]]}, {@code [[Titel|Anzeigetext]]}) im Markdown-Text.
 * Links in Code-Blöcken und Inline-Code zählen nicht.
 */
public final class Wikilinks {

    /**
     * Ein Link im Text.
     *
     * @param start Index von {@code [[}
     * @param ende Index hinter {@code ]]}
     * @param ziel Titel des Ziels (getrimmt)
     * @param anzeigeRoh Text hinter {@code |} unverändert, oder {@code null}
     */
    public record Link(int start, int ende, String ziel, String anzeigeRoh) {

        /** Angezeigter Text: der Anzeigetext, sonst der Titel. */
        public String anzeige() {
            return anzeigeRoh == null || anzeigeRoh.isBlank() ? ziel : anzeigeRoh.strip();
        }
    }

    private Wikilinks() {}

    /** Vergleichsform eines Titels: Ränder gekürzt, Groß-/Kleinschreibung egal. */
    public static String normalisiert(String titel) {
        return titel.strip().toLowerCase(Locale.ROOT);
    }

    /** Ob ein Titel in {@code [[…]]} stehen kann. */
    public static boolean verlinkbar(String titel) {
        String t = titel.strip();
        return !t.isEmpty() && t.indexOf('[') < 0 && t.indexOf(']') < 0
                && t.indexOf('|') < 0 && t.indexOf('\n') < 0 && t.indexOf('\r') < 0;
    }

    public static List<Link> finden(String text) {
        List<Link> ergebnis = new ArrayList<>();
        boolean[] code = codeMaske(text);
        int i = 0;
        while (i < text.length() - 1) {
            if (text.charAt(i) == '[' && text.charAt(i + 1) == '[' && !code[i]) {
                Link l = lesen(text, i, code);
                if (l != null) {
                    ergebnis.add(l);
                    i = l.ende();
                    continue;
                }
            }
            i++;
        }
        return ergebnis;
    }

    private static Link lesen(String text, int start, boolean[] code) {
        int j = start + 2;
        while (j < text.length()) {
            char c = text.charAt(j);
            if (c == ']') {
                break;
            }
            if (c == '[' || c == '\n' || c == '\r' || code[j]) {
                return null;
            }
            j++;
        }
        if (j + 1 >= text.length() || text.charAt(j + 1) != ']') {
            return null;
        }
        String inhalt = text.substring(start + 2, j);
        int bar = inhalt.indexOf('|');
        String ziel = (bar < 0 ? inhalt : inhalt.substring(0, bar)).strip();
        if (ziel.isEmpty()) {
            return null;
        }
        return new Link(start, j + 2, ziel, bar < 0 ? null : inhalt.substring(bar + 1));
    }

    /** Ersetzt alle Links auf {@code alt} durch Links auf {@code neu}; Anzeigetexte bleiben erhalten. */
    public static String umbenennen(String text, String alt, String neu) {
        if (!verlinkbar(neu)) {
            return text;
        }
        String gesucht = normalisiert(alt);
        StringBuilder sb = new StringBuilder();
        int pos = 0;
        for (Link l : finden(text)) {
            if (normalisiert(l.ziel()).equals(gesucht)) {
                sb.append(text, pos, l.start());
                sb.append("[[").append(neu.strip());
                if (l.anzeigeRoh() != null) {
                    sb.append('|').append(l.anzeigeRoh());
                }
                sb.append("]]");
                pos = l.ende();
            }
        }
        sb.append(text, pos, text.length());
        return sb.toString();
    }

    /** Anzahl der Links auf {@code titel}. */
    public static int zaehlen(String text, String titel) {
        String gesucht = normalisiert(titel);
        return (int) finden(text).stream().filter(l -> normalisiert(l.ziel()).equals(gesucht)).count();
    }

    /** Markiert Zeichen in Code-Blöcken (``` / ~~~) und Inline-Code. */
    private static boolean[] codeMaske(String text) {
        boolean[] maske = new boolean[text.length()];
        // 1. Zaeune
        char zaun = 0;
        int zaunLaenge = 0;
        int zeile = 0;
        while (zeile < text.length()) {
            int ende = text.indexOf('\n', zeile);
            int zeilenEnde = ende < 0 ? text.length() : ende;
            String z = text.substring(zeile, zeilenEnde);
            String s = z.stripLeading();
            boolean einzug = z.length() - s.length() <= 3;
            boolean markiere = zaun != 0;
            if (einzug && !s.isEmpty() && (s.charAt(0) == '`' || s.charAt(0) == '~')) {
                char c = s.charAt(0);
                int n = 0;
                while (n < s.length() && s.charAt(n) == c) {
                    n++;
                }
                if (zaun == 0 && n >= 3) {
                    zaun = c;
                    zaunLaenge = n;
                    markiere = true;
                } else if (zaun == c && n >= zaunLaenge && s.substring(n).isBlank()) {
                    zaun = 0;
                }
            }
            if (markiere) {
                java.util.Arrays.fill(maske, zeile, Math.min(zeilenEnde + 1, text.length()), true);
            }
            zeile = zeilenEnde + 1;
        }
        // 2. Inline-Code ausserhalb der Zaeune, nicht ueber Leerzeilen hinweg
        int i = 0;
        while (i < text.length()) {
            if (text.charAt(i) != '`' || maske[i]) {
                i++;
                continue;
            }
            int n = 0;
            while (i + n < text.length() && text.charAt(i + n) == '`') {
                n++;
            }
            int absatzEnde = text.indexOf("\n\n", i);
            if (absatzEnde < 0) {
                absatzEnde = text.length();
            }
            int j = i + n;
            int schluss = -1;
            while (j < absatzEnde) {
                if (text.charAt(j) == '`') {
                    int m = 0;
                    while (j + m < text.length() && text.charAt(j + m) == '`') {
                        m++;
                    }
                    if (m == n) {
                        schluss = j + m;
                        break;
                    }
                    j += m;
                } else {
                    j++;
                }
            }
            if (schluss < 0) {
                i += n;
            } else {
                java.util.Arrays.fill(maske, i, schluss, true);
                i = schluss;
            }
        }
        return maske;
    }
}
