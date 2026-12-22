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
public final class MarkdownLines {

    /** Ob ein Bereich sichtbarer Inhalt ist oder eine Markdown-Markierung. */
    public enum SegmentKind { TEXT, MARKUP }

    /** Stile, die einem Bereich zugeordnet werden (auch mehrere, bei Verschachtelung). */
    public enum Style {
        H1, H2, H3, BOLD, ITALIC, CODE, CODE_BLOCK, QUOTE, LIST, NUMBERED,
        CHECKBOX_OPEN, CHECKBOX_DONE, WIKILINK, LINK
    }

    /** Rolle einer Zeile bezüglich der Code-Blöcke (``` und ~~~). */
    public enum LineKind { NORMAL, FENCE_OPEN, CODE, FENCE_CLOSE }

    /** Zeichen {@code [start, ende)} einer Zeile. */
    public record Segment(int start, int end, SegmentKind kind, Set<Style> styles) {
        public Segment {
            styles = Collections.unmodifiableSet(styles.isEmpty() ? EnumSet.noneOf(Style.class) : EnumSet.copyOf(styles));
        }

        public String text(String line) {
            return line.substring(start, end);
        }
    }

    private static final Parser PARSER =
            Parser.builder().includeSourceSpans(IncludeSourceSpans.BLOCKS_AND_INLINES).build();
    private static final Pattern LIST_MARKER = Pattern.compile("^([-*+]|\\d{1,9}[.)])(?=[ \\t]|$)([ \\t]*)");
    private static final Pattern CHECKBOX = Pattern.compile("^(\\[( |x|X)\\])(?=[ \\t]|$)([ \\t]*)");

    private MarkdownLines() {}

    /** Zerlegt einen ganzen Text in Zeilen (getrennt durch LF, leere Zeilen bleiben erhalten). */
    public static List<String> lines(String text) {
        return new ArrayList<>(List.of(text.split("\n", -1)));
    }

    /** Rolle jeder Zeile; der Zaun-Zustand läuft über Zeilen, wie in {@link Wikilinks}. */
    public static LineKind[] kinds(List<String> lines) {
        LineKind[] kinds = new LineKind[lines.size()];
        char open = 0;
        int openLength = 0;
        for (int i = 0; i < kinds.length; i++) {
            Fence fence = fenceAt(lines.get(i));
            if (fence != null && open == 0 && fence.length() >= 3) {
                open = fence.character();
                openLength = fence.length();
                kinds[i] = LineKind.FENCE_OPEN;
            } else if (fence != null && fence.closes(open, openLength)) {
                open = 0;
                kinds[i] = LineKind.FENCE_CLOSE;
            } else {
                kinds[i] = open != 0 ? LineKind.CODE : LineKind.NORMAL;
            }
        }
        return kinds;
    }

    /** Zaun-Zeichen ({@code `} oder {@code ~}) am Zeilenanfang, mit Länge und Rest der Zeile. */
    private record Fence(char character, int length, String rest) {
        boolean closes(char open, int openLength) {
            return character == open && length >= openLength && rest.isBlank();
        }
    }

    /** Liefert den Zaun am Zeilenanfang (höchstens 3 Leerzeichen Einzug) oder {@code null}. */
    private static Fence fenceAt(String z) {
        int s = 0;
        while (s < z.length() && z.charAt(s) == ' ') {
            s++;
        }
        if (s > 3 || s >= z.length() || (z.charAt(s) != '`' && z.charAt(s) != '~')) {
            return null;
        }
        char c = z.charAt(s);
        int end = s;
        while (end < z.length() && z.charAt(end) == c) {
            end++;
        }
        return new Fence(c, end - s, z.substring(end));
    }

    /** Erste und letzte Zeile des Code-Blocks, zu dem Zeile {@code i} gehört; sonst {@code {i, i}}. */
    public static int[] blockBounds(LineKind[] kinds, int i) {
        if (kinds[i] == LineKind.NORMAL) {
            return new int[] {i, i};
        }
        int from = i;
        while (from > 0 && kinds[from] != LineKind.FENCE_OPEN) {
            from--;
        }
        int to = i;
        while (to < kinds.length - 1 && kinds[to] != LineKind.FENCE_CLOSE) {
            to++;
        }
        return new int[] {from, to};
    }

    /** Zerlegt eine normale Zeile (außerhalb von Code-Blöcken). */
    public static List<Segment> split(String line) {
        return split(line, LineKind.NORMAL);
    }

    public static List<Segment> split(String line, LineKind kind) {
        int len = line.length();
        if (len == 0) {
            return List.of();
        }
        if (kind == LineKind.FENCE_OPEN || kind == LineKind.FENCE_CLOSE) {
            return List.of(new Segment(0, len, SegmentKind.MARKUP, EnumSet.of(Style.CODE_BLOCK)));
        }
        if (kind == LineKind.CODE) {
            return List.of(new Segment(0, len, SegmentKind.TEXT, EnumSet.of(Style.CODE_BLOCK)));
        }
        return plainLine(line);
    }

    private static List<Segment> plainLine(String line) {
        int len = line.length();
        boolean[] visible = new boolean[len];
        List<EnumSet<Style>> styles = emptyStyles(len);
        int indent = 0;
        while (indent < len && (line.charAt(indent) == ' ' || line.charAt(indent) == '\t')) {
            indent++;
        }
        java.util.Arrays.fill(visible, 0, indent, true);
        String rest = line.substring(indent);
        if (!rest.isEmpty()) {
            Node doc = PARSER.parse(rest);
            Node first = doc.getFirstChild();
            if (first == null || unhandled(first)) {
                java.util.Arrays.fill(visible, true);
            } else {
                visit(doc, line, indent, visible, styles);
                listMarkers(line, indent, visible, styles);
            }
        }
        applyWikilinks(line, visible, styles);
        return runs(len, visible, styles);
    }

    /** Pro Zeichen eine leere Stilmenge. */
    private static List<EnumSet<Style>> emptyStyles(int len) {
        List<EnumSet<Style>> styles = new ArrayList<>(len);
        for (int i = 0; i < len; i++) {
            styles.add(EnumSet.noneOf(Style.class));
        }
        return styles;
    }

    private static boolean unhandled(Node n) {
        return n instanceof ThematicBreak || n instanceof HtmlBlock || n instanceof LinkReferenceDefinition
                || n instanceof FencedCodeBlock || n instanceof IndentedCodeBlock;
    }

    private static void visit(Node node, String line, int offset, boolean[] visible, List<EnumSet<Style>> styles) {
        for (Node n = node.getFirstChild(); n != null; n = n.getNext()) {
            Style style = styleOf(n);
            if (style != null) {
                for (SourceSpan s : n.getSourceSpans()) {
                    addStyle(styles, offset + s.getColumnIndex(), s.getLength(), style);
                }
            }
            if (n instanceof Text || n instanceof HtmlInline) {
                for (SourceSpan s : n.getSourceSpans()) {
                    int a = offset + s.getColumnIndex();
                    java.util.Arrays.fill(visible, a, a + s.getLength(), true);
                }
            } else if (n instanceof Code) {
                for (SourceSpan s : n.getSourceSpans()) {
                    markCodeSpan(line, offset + s.getColumnIndex(), s.getLength(), visible, styles);
                }
            } else {
                visit(n, line, offset, visible, styles);
            }
        }
    }

    /** Fügt {@code stil} den {@code laenge} Zeichen ab {@code start} hinzu. */
    private static void addStyle(List<EnumSet<Style>> styles, int start, int length, Style style) {
        for (int i = start; i < start + length; i++) {
            styles.get(i).add(style);
        }
    }

    /** Inline-Code: das ganze Span bekommt CODE, nur das Innere zwischen den Backticks ist Inhalt. */
    private static void markCodeSpan(String line, int start, int length, boolean[] visible,
            List<EnumSet<Style>> styles) {
        int end = start + length;
        int ticks = 0;
        while (start + ticks < end && line.charAt(start + ticks) == '`') {
            ticks++;
        }
        addStyle(styles, start, length, Style.CODE);
        if (length > 2 * ticks) {
            java.util.Arrays.fill(visible, start + ticks, end - ticks, true);
        }
    }

    private static Style styleOf(Node n) {
        if (n instanceof Heading h) {
            return h.getLevel() == 1 ? Style.H1 : h.getLevel() == 2 ? Style.H2 : Style.H3;
        }
        if (n instanceof StrongEmphasis) {
            return Style.BOLD;
        }
        if (n instanceof Emphasis) {
            return Style.ITALIC;
        }
        if (n instanceof BlockQuote) {
            return Style.QUOTE;
        }
        if (n instanceof Link || n instanceof Image) {
            return Style.LINK;
        }
        if (n instanceof ListItem) {
            return Style.LIST;
        }
        return null;
    }

    /** Listenmarke und Checkbox am Zeilenanfang (nach Zitat-Markierungen und Einzug). */
    private static void listMarkers(String line, int indent, boolean[] visible, List<EnumSet<Style>> styles) {
        // Position hinter ">"-Markierungen suchen
        int pos = indent;
        while (pos < line.length() && line.charAt(pos) == '>') {
            pos++;
            while (pos < line.length() && line.charAt(pos) == ' ') {
                pos++;
            }
        }
        Matcher m = LIST_MARKER.matcher(line.substring(pos));
        if (!m.find()) {
            return;
        }
        int markerEnd = pos + m.end();
        boolean numbered = Character.isDigit(line.charAt(pos));
        Style style = numbered ? Style.NUMBERED : Style.LIST;
        addStyle(styles, pos, markerEnd - pos, style);
        addStyle(styles, pos, markerEnd - pos, Style.LIST);
        java.util.Arrays.fill(visible, pos, markerEnd, numbered);
        Matcher c = CHECKBOX.matcher(line.substring(markerEnd));
        if (c.find()) {
            Style box = c.group(2).equals(" ") ? Style.CHECKBOX_OPEN : Style.CHECKBOX_DONE;
            addStyle(styles, markerEnd, c.end(), box);
            java.util.Arrays.fill(visible, markerEnd, markerEnd + c.end(), false);
        }
    }

    private static void applyWikilinks(String line, boolean[] visible, List<EnumSet<Style>> styles) {
        for (Wikilinks.Link l : Wikilinks.find(line)) {
            if (containsStyle(styles, l.start(), l.end(), Style.CODE)) {
                continue;
            }
            int innerStart = l.start() + 2;
            int innerEnd = l.end() - 2;
            int bar = l.rawLabel() == null ? -1 : line.indexOf('|', innerStart);
            int textFrom = innerStart;
            int textTo = innerEnd;
            if (bar >= 0 && !l.rawLabel().isBlank()) {
                textFrom = bar + 1;
            } else if (bar >= 0) {
                textTo = bar;
            }
            while (textFrom < textTo && Character.isWhitespace(line.charAt(textFrom))) {
                textFrom++;
            }
            while (textTo > textFrom && Character.isWhitespace(line.charAt(textTo - 1))) {
                textTo--;
            }
            addStyle(styles, l.start(), l.end() - l.start(), Style.WIKILINK);
            for (int i = l.start(); i < l.end(); i++) {
                visible[i] = i >= textFrom && i < textTo;
            }
        }
    }

    /** Ob mindestens ein Zeichen in {@code [von, bis)} den Stil hat. */
    private static boolean containsStyle(List<EnumSet<Style>> styles, int from, int to, Style style) {
        for (int i = from; i < to; i++) {
            if (styles.get(i).contains(style)) {
                return true;
            }
        }
        return false;
    }

    private static List<Segment> runs(int len, boolean[] visible, List<EnumSet<Style>> styles) {
        List<Segment> result = new ArrayList<>();
        int start = 0;
        for (int i = 1; i <= len; i++) {
            if (i == len || visible[i] != visible[start] || !styles.get(i).equals(styles.get(start))) {
                result.add(new Segment(start, i, visible[start] ? SegmentKind.TEXT : SegmentKind.MARKUP, styles.get(start)));
                start = i;
            }
        }
        return result;
    }
}
