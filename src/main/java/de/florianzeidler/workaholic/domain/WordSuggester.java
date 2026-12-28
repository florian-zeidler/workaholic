package de.florianzeidler.workaholic.domain;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Suggestions for an unfinished word: the user's own words first, then the supplied word list, both by
 * frequency. The word list may arrive later (loaded in the background); until then only own words appear.
 */
public final class WordSuggester {

    /** Maximum number of entries in the list. */
    public static final int MAX_ENTRIES = 5;

    private final OwnWords own = new OwnWords();
    private volatile WordList list;

    /** The own words, to be updated whenever a note changes. */
    public OwnWords own() {
        return own;
    }

    public void setList(WordList list) {
        this.list = list;
    }

    /** Up to {@link #MAX_ENTRIES} different words that continue {@code typed}, in the spelling to insert. */
    public List<String> suggest(String typed) {
        String lower = typed.toLowerCase(Locale.ROOT);
        int minLength = typed.length() + WordCompletion.MIN_EXTRA;
        Set<String> result = new LinkedHashSet<>();
        addAll(result, typed, own.startingWith(lower, minLength));
        WordList words = list;
        if (words != null && result.size() < MAX_ENTRIES) {
            addAll(result, typed, words.startingWith(lower, minLength));
        }
        return List.copyOf(result);
    }

    private static void addAll(Set<String> result, String typed, List<String> words) {
        for (String w : words) {
            if (result.size() == MAX_ENTRIES) {
                return;
            }
            result.add(WordCompletion.adapt(typed, w));
        }
    }
}
