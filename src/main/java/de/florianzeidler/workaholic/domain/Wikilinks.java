package de.florianzeidler.workaholic.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Detects and replaces wikilinks ({@code [[Title]]}, {@code [[Title|Label]]}) in Markdown text.
 * Links in code blocks and inline code do not count.
 */
public final class Wikilinks {

    /**
     * A link in the text.
     *
     * @param start index of {@code [[}
     * @param end index after {@code ]]}
     * @param target title of the target (trimmed)
     * @param rawLabel text after {@code |} unchanged, or {@code null}
     */
    public record Link(int start, int end, String target, String rawLabel) {

        /** Displayed text: the label, otherwise the title. */
        public String label() {
            return rawLabel == null || rawLabel.isBlank() ? target : rawLabel.strip();
        }
    }

    private Wikilinks() {}

    /** Comparison form of a title: edges trimmed, case ignored. */
    public static String normalized(String title) {
        return title.strip().toLowerCase(Locale.ROOT);
    }

    /** Whether a title can appear inside {@code [[…]]}. */
    public static boolean linkable(String title) {
        String t = title.strip();
        return !t.isEmpty() && t.indexOf('[') < 0 && t.indexOf(']') < 0
                && t.indexOf('|') < 0 && t.indexOf('\n') < 0 && t.indexOf('\r') < 0;
    }

    public static List<Link> find(String text) {
        List<Link> result = new ArrayList<>();
        boolean[] code = codeMask(text);
        int i = 0;
        while (i < text.length() - 1) {
            if (text.charAt(i) == '[' && text.charAt(i + 1) == '[' && !code[i]) {
                Link l = parseAt(text, i, code);
                if (l != null) {
                    result.add(l);
                    i = l.end();
                    continue;
                }
            }
            i++;
        }
        return result;
    }

    private static Link parseAt(String text, int start, boolean[] code) {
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
        String inner = text.substring(start + 2, j);
        int bar = inner.indexOf('|');
        String target = (bar < 0 ? inner : inner.substring(0, bar)).strip();
        if (target.isEmpty()) {
            return null;
        }
        return new Link(start, j + 2, target, bar < 0 ? null : inner.substring(bar + 1));
    }

    /** Replaces all links to {@code oldTitle} with links to {@code newTitle}; labels are kept. */
    public static String rename(String text, String oldTitle, String newTitle) {
        if (!linkable(newTitle)) {
            return text;
        }
        String wanted = normalized(oldTitle);
        StringBuilder sb = new StringBuilder();
        int pos = 0;
        for (Link l : find(text)) {
            if (normalized(l.target()).equals(wanted)) {
                sb.append(text, pos, l.start());
                sb.append("[[").append(newTitle.strip());
                if (l.rawLabel() != null) {
                    sb.append('|').append(l.rawLabel());
                }
                sb.append("]]");
                pos = l.end();
            }
        }
        sb.append(text, pos, text.length());
        return sb.toString();
    }

    /** Number of links to {@code title}. */
    public static int count(String text, String title) {
        String wanted = normalized(title);
        return (int) find(text).stream().filter(l -> normalized(l.target()).equals(wanted)).count();
    }

    /** Marks characters in code blocks (``` / ~~~) and inline code. */
    private static boolean[] codeMask(String text) {
        boolean[] mask = new boolean[text.length()];
        // 1. Fences
        char fence = 0;
        int fenceLength = 0;
        int lineStart = 0;
        while (lineStart < text.length()) {
            int end = text.indexOf('\n', lineStart);
            int lineEnd = end < 0 ? text.length() : end;
            String z = text.substring(lineStart, lineEnd);
            String s = z.stripLeading();
            boolean indent = z.length() - s.length() <= 3;
            boolean mark = fence != 0;
            if (indent && !s.isEmpty() && (s.charAt(0) == '`' || s.charAt(0) == '~')) {
                char c = s.charAt(0);
                int n = 0;
                while (n < s.length() && s.charAt(n) == c) {
                    n++;
                }
                if (fence == 0 && n >= 3) {
                    fence = c;
                    fenceLength = n;
                    mark = true;
                } else if (fence == c && n >= fenceLength && s.substring(n).isBlank()) {
                    fence = 0;
                }
            }
            if (mark) {
                java.util.Arrays.fill(mask, lineStart, Math.min(lineEnd + 1, text.length()), true);
            }
            lineStart = lineEnd + 1;
        }
        // 2. Inline code outside the fences, not across blank lines
        int i = 0;
        while (i < text.length()) {
            if (text.charAt(i) != '`' || mask[i]) {
                i++;
                continue;
            }
            int n = 0;
            while (i + n < text.length() && text.charAt(i + n) == '`') {
                n++;
            }
            int paragraphEnd = text.indexOf("\n\n", i);
            if (paragraphEnd < 0) {
                paragraphEnd = text.length();
            }
            int j = i + n;
            int closing = -1;
            while (j < paragraphEnd) {
                if (text.charAt(j) == '`') {
                    int m = 0;
                    while (j + m < text.length() && text.charAt(j + m) == '`') {
                        m++;
                    }
                    if (m == n) {
                        closing = j + m;
                        break;
                    }
                    j += m;
                } else {
                    j++;
                }
            }
            if (closing < 0) {
                i += n;
            } else {
                java.util.Arrays.fill(mask, i, closing, true);
                i = closing;
            }
        }
        return mask;
    }
}
