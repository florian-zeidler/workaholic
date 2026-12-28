package de.florianzeidler.workaholic.domain;

import de.florianzeidler.workaholic.domain.MarkdownLines.LineKind;
import de.florianzeidler.workaholic.domain.MarkdownLines.Segment;
import de.florianzeidler.workaholic.domain.MarkdownLines.Style;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Completion of the word at the caret: detects the unfinished word, adapts the spelling of a
 * suggestion and builds the line after a suggestion has been accepted. A word consists of letters
 * only; every other character (hyphen, digit, apostrophe) ends it.
 */
public final class WordCompletion {

    /** Number of letters that must be typed before suggestions appear. */
    public static final int MIN_TYPED = 3;

    /** A suggestion is at least this many letters longer than what was typed. */
    public static final int MIN_EXTRA = 2;

    private static final Pattern URL = Pattern.compile("(?:https?://|www\\.)\\S*", Pattern.CASE_INSENSITIVE);
    private static final Pattern LINK_TARGET = Pattern.compile("\\]\\([^)\\s]*\\)?");

    /** The unfinished word: {@code start} is its column, {@code prefix} what was typed. */
    public record Typing(int start, String prefix) {}

    /** Line after accepting a suggestion, with the caret column behind the word. */
    public record Insertion(String line, int caret) {}

    private WordCompletion() {}

    /** The word before the caret in a plain text (title field). Empty if the caret is not at a word end or too few letters. */
    public static Optional<Typing> typing(String text, int caret) {
        return typing(text, caret, List.of());
    }

    /**
     * The word before the caret in a Markdown line. Empty additionally inside inline code, web addresses
     * and link targets, in code blocks and behind an open {@code [[} (there only note titles are suggested).
     */
    public static Optional<Typing> typing(String line, int caret, LineKind kind) {
        if (kind != LineKind.NORMAL || LinkSuggestions.typing(line, caret).isPresent()) {
            return Optional.empty();
        }
        return typing(line, caret, ignored(line));
    }

    private static Optional<Typing> typing(String line, int caret, List<int[]> ignored) {
        if (caret < 0 || caret > line.length()) {
            return Optional.empty();
        }
        if (caret < line.length() && isLetter(line.codePointAt(caret))) {
            return Optional.empty();
        }
        int start = caret;
        while (start > 0 && isLetter(line.codePointBefore(start))) {
            start -= Character.charCount(line.codePointBefore(start));
        }
        if (line.codePointCount(start, caret) < MIN_TYPED) {
            return Optional.empty();
        }
        for (int[] r : ignored) {
            if (start >= r[0] && start < r[1]) {
                return Optional.empty();
            }
        }
        return Optional.of(new Typing(start, line.substring(start, caret)));
    }

    /** Spelling of a suggestion: capitalized if the typed word starts with a capital letter. */
    public static String adapt(String typed, String word) {
        if (typed.isEmpty() || word.isEmpty() || !Character.isUpperCase(typed.codePointAt(0))) {
            return word;
        }
        int first = word.codePointAt(0);
        return new StringBuilder().appendCodePoint(Character.toUpperCase(first))
                .append(word, Character.charCount(first), word.length()).toString();
    }

    /** Replaces the typed word (column {@code start} up to {@code caret}) by {@code word}, without a trailing space. */
    public static Insertion insert(String line, int start, int caret, String word) {
        return new Insertion(line.substring(0, start) + word + line.substring(caret), start + word.length());
    }

    /**
     * Words of a note that can be suggested later: letter runs from the title and from the text outside
     * of code and web addresses, with their number of occurrences. Words too short to be a suggestion
     * are left out.
     */
    public static Map<String, Integer> words(String title, String content) {
        Map<String, Integer> result = new HashMap<>();
        collect(title, List.of(), result);
        List<String> lines = MarkdownLines.lines(content);
        LineKind[] kinds = MarkdownLines.kinds(lines);
        for (int i = 0; i < kinds.length; i++) {
            if (kinds[i] == LineKind.NORMAL) {
                collect(lines.get(i), ignored(lines.get(i)), result);
            }
        }
        return result;
    }

    private static void collect(String line, List<int[]> ignored, Map<String, Integer> result) {
        int i = 0;
        int n = line.length();
        while (i < n) {
            if (!isLetter(line.codePointAt(i))) {
                i += Character.charCount(line.codePointAt(i));
                continue;
            }
            int start = i;
            while (i < n && isLetter(line.codePointAt(i))) {
                i += Character.charCount(line.codePointAt(i));
            }
            if (line.codePointCount(start, i) >= MIN_TYPED + MIN_EXTRA && !inside(ignored, start)) {
                result.merge(line.substring(start, i), 1, Integer::sum);
            }
        }
    }

    private static boolean inside(List<int[]> ranges, int pos) {
        for (int[] r : ranges) {
            if (pos >= r[0] && pos < r[1]) {
                return true;
            }
        }
        return false;
    }

    private static boolean isLetter(int codePoint) {
        return Character.isLetter(codePoint);
    }

    /** Ranges {@code [from, to)} of a normal line without words: inline code, web addresses, link targets. */
    private static List<int[]> ignored(String line) {
        List<int[]> ranges = new ArrayList<>();
        boolean maybeCode = line.indexOf('`') >= 0 || line.startsWith("    ") || line.startsWith("\t");
        if (maybeCode) {
            for (Segment s : MarkdownLines.split(line)) {
                if (s.styles().contains(Style.CODE) || s.styles().contains(Style.CODE_BLOCK)) {
                    ranges.add(new int[] {s.start(), s.end()});
                }
            }
        }
        if (line.indexOf("//") >= 0 || line.toLowerCase(Locale.ROOT).contains("www.")) {
            Matcher m = URL.matcher(line);
            while (m.find()) {
                ranges.add(new int[] {m.start(), m.end()});
            }
        }
        if (line.contains("](")) {
            Matcher m = LINK_TARGET.matcher(line);
            while (m.find()) {
                ranges.add(new int[] {m.start(), m.end()});
            }
        }
        return ranges;
    }
}
