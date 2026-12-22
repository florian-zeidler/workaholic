package de.florianzeidler.workaholic.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.commonmark.node.BlockQuote;
import org.commonmark.node.Code;
import org.commonmark.node.Emphasis;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.HtmlBlock;
import org.commonmark.node.HtmlInline;
import org.commonmark.node.Heading;
import org.commonmark.node.Image;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.Link;
import org.commonmark.node.LinkReferenceDefinition;
import org.commonmark.node.ListItem;
import org.commonmark.node.Node;
import org.commonmark.node.StrongEmphasis;
import org.commonmark.node.Text;
import org.commonmark.node.ThematicBreak;
import org.commonmark.parser.IncludeSourceSpans;
import org.commonmark.parser.Parser;
import org.commonmark.node.SourceSpan;

/**
 * Zerlegt Markdown-Zeilen in Bereiche (Text oder Markierung, jeweils mit Stilen).
 * Die Struktur kommt von commonmark-java; der Zustand von Code-Blöcken wird über Zeilen hinweg
 * geführt, Wikilinks werden mit {@link Wikilinks} erkannt. Der Text selbst wird nie verändert.
 */
public final class MarkdownZeilen {

    /** Ob ein Bereich sichtbarer Inhalt ist oder eine Markdown-Markierung. */
    public enum Art { TEXT, MARKIERUNG }

    /** Stile, die einem Bereich zugeordnet werden (auch mehrere, bei Verschachtelung). */
    public enum Stil {
        H1, H2, H3, FETT, KURSIV, CODE, CODEBLOCK, ZITAT, LISTE, NUMMERIERT,
        CHECKBOX_OFFEN, CHECKBOX_ERLEDIGT, WIKILINK, LINK
    }

    /** Rolle einer Zeile bezüglich der Code-Blöcke (``` und ~~~). */
    public enum ZeilenArt { NORMAL, ZAUN_AUF, CODE, ZAUN_ZU }

    /** Zeichen {@code [start, ende)} einer Zeile. */
    public record Bereich(int start, int ende, Art art, Set<Stil> stile) {
        public Bereich {
            stile = Collections.unmodifiableSet(stile.isEmpty() ? EnumSet.noneOf(Stil.class) : EnumSet.copyOf(stile));
        }

        public String text(String zeile) {
            return zeile.substring(start, ende);
        }
    }

    private static final Parser PARSER =
            Parser.builder().includeSourceSpans(IncludeSourceSpans.BLOCKS_AND_INLINES).build();
    private static final Pattern LISTENMARKE = Pattern.compile("^([-*+]|\\d{1,9}[.)])(?=[ \\t]|$)([ \\t]*)");
    private static final Pattern CHECKBOX = Pattern.compile("^(\\[( |x|X)\\])(?=[ \\t]|$)([ \\t]*)");

    private MarkdownZeilen() {}

    /** Zerlegt einen ganzen Text in Zeilen (getrennt durch LF, leere Zeilen bleiben erhalten). */
    public static List<String> zeilen(String text) {
        return new ArrayList<>(List.of(text.split("\n", -1)));
    }

    /** Rolle jeder Zeile; der Zaun-Zustand läuft über Zeilen, wie in {@link Wikilinks}. */
    public static ZeilenArt[] arten(List<String> zeilen) {
        ZeilenArt[] arten = new ZeilenArt[zeilen.size()];
        char offen = 0;
        int offenLaenge = 0;
        for (int i = 0; i < arten.length; i++) {
            Zaun zaun = zaunIn(zeilen.get(i));
            if (zaun != null && offen == 0 && zaun.laenge() >= 3) {
                offen = zaun.zeichen();
                offenLaenge = zaun.laenge();
                arten[i] = ZeilenArt.ZAUN_AUF;
            } else if (zaun != null && zaun.schliesst(offen, offenLaenge)) {
                offen = 0;
                arten[i] = ZeilenArt.ZAUN_ZU;
            } else {
                arten[i] = offen != 0 ? ZeilenArt.CODE : ZeilenArt.NORMAL;
            }
        }
        return arten;
    }

    /** Zaun-Zeichen ({@code `} oder {@code ~}) am Zeilenanfang, mit Länge und Rest der Zeile. */
    private record Zaun(char zeichen, int laenge, String rest) {
        boolean schliesst(char offen, int offenLaenge) {
            return zeichen == offen && laenge >= offenLaenge && rest.isBlank();
        }
    }

    /** Liefert den Zaun am Zeilenanfang (höchstens 3 Leerzeichen Einzug) oder {@code null}. */
    private static Zaun zaunIn(String z) {
        int s = 0;
        while (s < z.length() && z.charAt(s) == ' ') {
            s++;
        }
        if (s > 3 || s >= z.length() || (z.charAt(s) != '`' && z.charAt(s) != '~')) {
            return null;
        }
        char c = z.charAt(s);
        int ende = s;
        while (ende < z.length() && z.charAt(ende) == c) {
            ende++;
        }
        return new Zaun(c, ende - s, z.substring(ende));
    }

    /** Erste und letzte Zeile des Code-Blocks, zu dem Zeile {@code i} gehört; sonst {@code {i, i}}. */
    public static int[] blockGrenzen(ZeilenArt[] arten, int i) {
        if (arten[i] == ZeilenArt.NORMAL) {
            return new int[] {i, i};
        }
        int von = i;
        while (von > 0 && arten[von] != ZeilenArt.ZAUN_AUF) {
            von--;
        }
        int bis = i;
        while (bis < arten.length - 1 && arten[bis] != ZeilenArt.ZAUN_ZU) {
            bis++;
        }
        return new int[] {von, bis};
    }

    /** Zerlegt eine normale Zeile (außerhalb von Code-Blöcken). */
    public static List<Bereich> zerlegen(String zeile) {
        return zerlegen(zeile, ZeilenArt.NORMAL);
    }

    public static List<Bereich> zerlegen(String zeile, ZeilenArt art) {
        int len = zeile.length();
        if (len == 0) {
            return List.of();
        }
        if (art == ZeilenArt.ZAUN_AUF || art == ZeilenArt.ZAUN_ZU) {
            return List.of(new Bereich(0, len, Art.MARKIERUNG, EnumSet.of(Stil.CODEBLOCK)));
        }
        if (art == ZeilenArt.CODE) {
            return List.of(new Bereich(0, len, Art.TEXT, EnumSet.of(Stil.CODEBLOCK)));
        }
        return normal(zeile);
    }

    private static List<Bereich> normal(String zeile) {
        int len = zeile.length();
        boolean[] inhalt = new boolean[len];
        List<EnumSet<Stil>> stile = new ArrayList<>(len);
        for (int i = 0; i < len; i++) {
            stile.add(EnumSet.noneOf(Stil.class));
        }
        int einzug = 0;
        while (einzug < len && (zeile.charAt(einzug) == ' ' || zeile.charAt(einzug) == '\t')) {
            einzug++;
        }
        java.util.Arrays.fill(inhalt, 0, einzug, true);
        String rest = zeile.substring(einzug);
        if (!rest.isEmpty()) {
            Node doc = PARSER.parse(rest);
            Node erster = doc.getFirstChild();
            if (erster == null || unbehandelt(erster)) {
                java.util.Arrays.fill(inhalt, true);
            } else {
                besuchen(doc, zeile, einzug, inhalt, stile);
                listenmarken(zeile, einzug, inhalt, stile);
            }
        }
        wikilinks(zeile, inhalt, stile);
        return laeufe(len, inhalt, stile);
    }

    private static boolean unbehandelt(Node n) {
        return n instanceof ThematicBreak || n instanceof HtmlBlock || n instanceof LinkReferenceDefinition
                || n instanceof FencedCodeBlock || n instanceof IndentedCodeBlock;
    }

    private static void besuchen(Node knoten, String zeile, int versatz, boolean[] inhalt, List<EnumSet<Stil>> stile) {
        for (Node n = knoten.getFirstChild(); n != null; n = n.getNext()) {
            Stil stil = stilVon(n);
            if (stil != null) {
                for (SourceSpan s : n.getSourceSpans()) {
                    for (int i = 0; i < s.getLength(); i++) {
                        stile.get(versatz + s.getColumnIndex() + i).add(stil);
                    }
                }
            }
            if (n instanceof Text || n instanceof HtmlInline) {
                for (SourceSpan s : n.getSourceSpans()) {
                    int a = versatz + s.getColumnIndex();
                    java.util.Arrays.fill(inhalt, a, a + s.getLength(), true);
                }
            } else if (n instanceof Code) {
                for (SourceSpan s : n.getSourceSpans()) {
                    int a = versatz + s.getColumnIndex();
                    int e = a + s.getLength();
                    int ticks = 0;
                    while (a + ticks < e && zeile.charAt(a + ticks) == '`') {
                        ticks++;
                    }
                    for (int i = a; i < e; i++) {
                        stile.get(i).add(Stil.CODE);
                    }
                    if (e - a > 2 * ticks) {
                        java.util.Arrays.fill(inhalt, a + ticks, e - ticks, true);
                    }
                }
            } else {
                besuchen(n, zeile, versatz, inhalt, stile);
            }
        }
    }

    private static Stil stilVon(Node n) {
        if (n instanceof Heading h) {
            return h.getLevel() == 1 ? Stil.H1 : h.getLevel() == 2 ? Stil.H2 : Stil.H3;
        }
        if (n instanceof StrongEmphasis) {
            return Stil.FETT;
        }
        if (n instanceof Emphasis) {
            return Stil.KURSIV;
        }
        if (n instanceof BlockQuote) {
            return Stil.ZITAT;
        }
        if (n instanceof Link || n instanceof Image) {
            return Stil.LINK;
        }
        if (n instanceof ListItem) {
            return Stil.LISTE;
        }
        return null;
    }

    /** Listenmarke und Checkbox am Zeilenanfang (nach Zitat-Markierungen und Einzug). */
    private static void listenmarken(String zeile, int einzug, boolean[] inhalt, List<EnumSet<Stil>> stile) {
        // Position hinter ">"-Markierungen suchen
        int pos = einzug;
        while (pos < zeile.length() && zeile.charAt(pos) == '>') {
            pos++;
            if (pos < zeile.length() && zeile.charAt(pos) == ' ') {
                pos++;
            }
            while (pos < zeile.length() && zeile.charAt(pos) == ' ') {
                pos++;
            }
        }
        Matcher m = LISTENMARKE.matcher(zeile.substring(pos));
        if (!m.find()) {
            return;
        }
        int markeEnde = pos + m.end();
        boolean nummeriert = Character.isDigit(zeile.charAt(pos));
        Stil stil = nummeriert ? Stil.NUMMERIERT : Stil.LISTE;
        for (int i = pos; i < markeEnde; i++) {
            stile.get(i).add(stil);
            stile.get(i).add(Stil.LISTE);
            inhalt[i] = nummeriert;
        }
        Matcher c = CHECKBOX.matcher(zeile.substring(markeEnde));
        if (c.find()) {
            Stil box = c.group(2).equals(" ") ? Stil.CHECKBOX_OFFEN : Stil.CHECKBOX_ERLEDIGT;
            for (int i = markeEnde; i < markeEnde + c.end(); i++) {
                stile.get(i).add(box);
                inhalt[i] = false;
            }
        }
    }

    private static void wikilinks(String zeile, boolean[] inhalt, List<EnumSet<Stil>> stile) {
        for (Wikilinks.Link l : Wikilinks.finden(zeile)) {
            boolean code = false;
            for (int i = l.start(); i < l.ende(); i++) {
                code |= stile.get(i).contains(Stil.CODE);
            }
            if (code) {
                continue;
            }
            int innenVon = l.start() + 2;
            int innenBis = l.ende() - 2;
            int bar = l.anzeigeRoh() == null ? -1 : zeile.indexOf('|', innenVon);
            int textVon = innenVon;
            int textBis = innenBis;
            if (bar >= 0 && !l.anzeigeRoh().isBlank()) {
                textVon = bar + 1;
            } else if (bar >= 0) {
                textBis = bar;
            }
            while (textVon < textBis && Character.isWhitespace(zeile.charAt(textVon))) {
                textVon++;
            }
            while (textBis > textVon && Character.isWhitespace(zeile.charAt(textBis - 1))) {
                textBis--;
            }
            for (int i = l.start(); i < l.ende(); i++) {
                stile.get(i).add(Stil.WIKILINK);
                inhalt[i] = i >= textVon && i < textBis;
            }
        }
    }

    private static List<Bereich> laeufe(int len, boolean[] inhalt, List<EnumSet<Stil>> stile) {
        List<Bereich> ergebnis = new ArrayList<>();
        int start = 0;
        for (int i = 1; i <= len; i++) {
            if (i == len || inhalt[i] != inhalt[start] || !stile.get(i).equals(stile.get(start))) {
                ergebnis.add(new Bereich(start, i, inhalt[start] ? Art.TEXT : Art.MARKIERUNG, stile.get(start)));
                start = i;
            }
        }
        return ergebnis;
    }
}
