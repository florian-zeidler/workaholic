package de.florianzeidler.workaholic.domain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Suggestions while typing a wikilink: detects an open {@code [[} before the caret, filters and
 * sorts note titles and builds the line after a suggestion has been accepted.
 */
public final class LinkSuggestions {

    /** Maximum number of entries in the list. */
    public static final int MAX_ENTRIES = 10;

    /** An open {@code [[}: {@code start} is the column behind the brackets, {@code text} what was typed after them. */
    public record Typing(int start, String text) {}

    /** One entry of the list; {@code create} marks the entry for a title without a note. */
    public record Suggestion(String title, boolean create) {}

    /** Line after accepting a suggestion, with the caret column behind the link. */
    public record Insertion(String line, int caret) {}

    private LinkSuggestions() {}

    /**
     * Finds the unfinished link at the caret. Empty if there is no {@code [[} before the caret in the
     * line, if a closing bracket or {@code |} was typed since, or if the position is inside inline code.
     * Code blocks depend on other lines and are checked by the caller.
     */
    public static Optional<Typing> typing(String line, int caret) {
        if (caret < 2 || caret > line.length()) {
            return Optional.empty();
        }
        int open = line.lastIndexOf("[[", caret - 2);
        if (open < 0) {
            return Optional.empty();
        }
        String typed = line.substring(open + 2, caret);
        if (typed.indexOf('[') >= 0 || typed.indexOf(']') >= 0 || typed.indexOf('|') >= 0) {
            return Optional.empty();
        }
        for (MarkdownLines.Segment s : MarkdownLines.split(line)) {
            if (open >= s.start() && open < s.end() && s.styles().contains(MarkdownLines.Style.CODE)) {
                return Optional.empty();
            }
        }
        return Optional.of(new Typing(open + 2, typed));
    }

    /**
     * Up to {@link #MAX_ENTRIES} titles that contain {@code typed} (ignoring case): matches at the start of
     * a word first, then matches elsewhere; equally good ones by modification time, newest first.
     * Without a match the list holds one entry for a new note.
     */
    public static List<Suggestion> suggest(Collection<Note> notes, String typed) {
        String wanted = Wikilinks.normalized(typed);
        Map<String, Note> byTitle = new HashMap<>();
        for (Note n : notes) {
            if (Wikilinks.linkable(n.title())) {
                byTitle.merge(Wikilinks.normalized(n.title()), n,
                        (a, b) -> b.modified().isAfter(a.modified()) ? b : a);
            }
        }
        record Hit(Note note, int rank) {}
        List<Hit> hits = new ArrayList<>();
        for (Map.Entry<String, Note> e : byTitle.entrySet()) {
            int rank = rank(e.getKey(), wanted);
            if (rank >= 0) {
                hits.add(new Hit(e.getValue(), rank));
            }
        }
        hits.sort(Comparator.comparingInt(Hit::rank)
                .thenComparing((Hit h) -> h.note().modified(), Comparator.reverseOrder())
                .thenComparing(h -> h.note().title().toLowerCase(Locale.ROOT))
                .thenComparing(h -> h.note().id()));
        List<Suggestion> result = new ArrayList<>();
        for (Hit h : hits) {
            if (result.size() == MAX_ENTRIES) {
                break;
            }
            result.add(new Suggestion(h.note().title().strip(), false));
        }
        if (result.isEmpty() && Wikilinks.linkable(typed)) {
            result.add(new Suggestion(typed.strip(), true));
        }
        return result;
    }

    /** 0 = a word of the title starts with the text, 1 = text inside the title, -1 = no match. */
    private static int rank(String title, String wanted) {
        int i = title.indexOf(wanted);
        while (i >= 0) {
            if (i == 0 || !Character.isLetterOrDigit(title.codePointBefore(i))) {
                return 0;
            }
            i = title.indexOf(wanted, i + 1);
        }
        return title.contains(wanted) ? 1 : -1;
    }

    /**
     * Replaces what was typed after {@code [[} (column {@code start} up to {@code caret}) by the title and
     * closes the link. Closing brackets directly behind the caret are reused, not doubled; with a label
     * behind the caret ({@code |text]]}) the link stays as it is.
     */
    public static Insertion insert(String line, int start, int caret, String title) {
        String before = line.substring(0, start);
        String rest = line.substring(caret);
        if (rest.startsWith("|") && rest.contains("]]")) {
            int end = rest.indexOf("]]") + 2;
            return new Insertion(before + title + rest, start + title.length() + end);
        }
        int closing = 0;
        while (closing < 2 && closing < rest.length() && rest.charAt(closing) == ']') {
            closing++;
        }
        return new Insertion(before + title + "]]" + rest.substring(closing), start + title.length() + 2);
    }
}
