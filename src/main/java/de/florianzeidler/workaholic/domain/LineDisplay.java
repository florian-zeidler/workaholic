package de.florianzeidler.workaholic.domain;

import de.florianzeidler.workaholic.domain.MarkdownLines.SegmentKind;
import de.florianzeidler.workaholic.domain.MarkdownLines.Segment;
import de.florianzeidler.workaholic.domain.MarkdownLines.Style;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Formatierte Anzeige einer Zeile: Markierungen sind ausgeblendet (Listenpunkt und Checkbox
 * werden durch Zeichen ersetzt). Merkt sich, welches Anzeigezeichen aus welchem Zeichen der
 * Quellzeile stammt. Die Quellzeile selbst wird nie verändert.
 */
public final class LineDisplay {

    public static final String BULLET = "• ";
    public static final String BOX_OPEN = "☐ ";
    public static final String BOX_DONE = "☑ ";

    /** Stil für Anzeigezeichen {@code [start, ende)}. */
    public record Run(int start, int end, Set<Style> styles, boolean markup) {}

    private final String source;
    private final String text;
    private final int[] toSource;
    private final List<Run> runs;
    private final int checkboxIndex;

    private LineDisplay(String source, String text, int[] toSource, List<Run> runs, int checkboxIndex) {
        this.source = source;
        this.text = text;
        this.toSource = toSource;
        this.runs = runs;
        this.checkboxIndex = checkboxIndex;
    }

    /** Formatierte Anzeige; ausgeblendete Markierungen kommen nicht vor. */
    public static LineDisplay from(String source, List<Segment> segments) {
        boolean hasBox = segments.stream().anyMatch(b -> b.styles().contains(Style.CHECKBOX_OPEN)
                || b.styles().contains(Style.CHECKBOX_DONE));
        StringBuilder sb = new StringBuilder();
        List<Integer> map = new ArrayList<>();
        List<Run> runs = new ArrayList<>();
        int box = -1;
        for (Segment b : segments) {
            String shown;
            if (b.kind() == SegmentKind.TEXT) {
                shown = b.text(source);
            } else if (b.styles().contains(Style.CHECKBOX_OPEN)) {
                shown = BOX_OPEN;
                box = b.start() + 1;
            } else if (b.styles().contains(Style.CHECKBOX_DONE)) {
                shown = BOX_DONE;
                box = b.start() + 1;
            } else if (b.styles().contains(Style.LIST) && !b.styles().contains(Style.NUMBERED) && !hasBox) {
                shown = BULLET;
            } else {
                shown = "";
            }
            if (shown.isEmpty()) {
                continue;
            }
            int from = sb.length();
            sb.append(shown);
            for (int i = 0; i < shown.length(); i++) {
                map.add(b.kind() == SegmentKind.TEXT ? b.start() + i : b.start());
            }
            runs.add(new Run(from, sb.length(), b.styles(), false));
        }
        map.add(source.length());
        int[] m = map.stream().mapToInt(Integer::intValue).toArray();
        return new LineDisplay(source, sb.toString(), m, runs, box);
    }

    /** Rohe Anzeige: Quelltext unverändert, aber mit den Stilen der Bereiche. */
    public static LineDisplay raw(String source, List<Segment> segments) {
        int[] m = new int[source.length() + 1];
        for (int i = 0; i < m.length; i++) {
            m[i] = i;
        }
        List<Run> runs = new ArrayList<>();
        for (Segment b : segments) {
            EnumSet<Style> s = b.styles().isEmpty() ? EnumSet.noneOf(Style.class) : EnumSet.copyOf(b.styles());
            runs.add(new Run(b.start(), b.end(), s, b.kind() == SegmentKind.MARKUP));
        }
        return new LineDisplay(source, source, m, runs, -1);
    }

    public String text() {
        return text;
    }

    public List<Run> runs() {
        return runs;
    }

    /** Stellen im Quelltext, die dem Anzeigeversatz {@code d} (0 bis Länge) entsprechen. */
    public int sourceOffset(int d) {
        return toSource[Math.max(0, Math.min(d, text.length()))];
    }

    /** Kleinster Anzeigeversatz, der nicht vor dem Quellversatz {@code q} liegt. */
    public int displayOffset(int q) {
        for (int d = 0; d < toSource.length; d++) {
            if (toSource[d] >= q) {
                return d;
            }
        }
        return text.length();
    }

    /** Stile des Anzeigezeichens {@code d}; leer außerhalb. */
    public Set<Style> stylesAt(int d) {
        for (Run l : runs) {
            if (d >= l.start() && d < l.end()) {
                return l.styles();
            }
        }
        return Set.of();
    }

    /** Index des Zeichens zwischen den Klammern der Checkbox in der Quellzeile, oder -1. */
    public int checkboxSourceIndex() {
        return checkboxIndex;
    }

    public String source() {
        return source;
    }
}
