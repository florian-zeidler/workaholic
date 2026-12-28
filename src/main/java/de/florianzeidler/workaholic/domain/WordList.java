package de.florianzeidler.workaholic.domain;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Word list ordered by frequency (most frequent first). Looking up words by their beginning uses a
 * sorted index and binary search, not a pass over all words.
 */
public final class WordList {

    private final String[] words;
    private final String[] keys;
    private final int[] ranks;

    private WordList(String[] words, String[] keys, int[] ranks) {
        this.words = words;
        this.keys = keys;
        this.ranks = ranks;
    }

    /** Builds the list from lines, most frequent word first. Blank lines are ignored. */
    public static WordList of(List<String> lines) {
        List<String> clean = new ArrayList<>(lines.size());
        for (String l : lines) {
            String w = l.strip();
            if (!w.isEmpty()) {
                clean.add(w);
            }
        }
        String[] words = clean.toArray(String[]::new);
        Integer[] order = new Integer[words.length];
        String[] lower = new String[words.length];
        for (int i = 0; i < words.length; i++) {
            order[i] = i;
            lower[i] = words[i].toLowerCase(Locale.ROOT);
        }
        Arrays.sort(order, Comparator.<Integer, String>comparing(i -> lower[i]).thenComparingInt(i -> i));
        String[] keys = new String[words.length];
        int[] ranks = new int[words.length];
        for (int i = 0; i < order.length; i++) {
            keys[i] = lower[order[i]];
            ranks[i] = order[i];
        }
        return new WordList(words, keys, ranks);
    }

    public int size() {
        return words.length;
    }

    /**
     * Words that start with {@code lowerPrefix} (ignoring case) and are at least {@code minLength}
     * letters long, most frequent first.
     */
    public List<String> startingWith(String lowerPrefix, int minLength) {
        int lo = 0;
        int hi = keys.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (keys[mid].compareTo(lowerPrefix) < 0) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        List<Integer> hits = new ArrayList<>();
        for (int i = lo; i < keys.length && keys[i].startsWith(lowerPrefix); i++) {
            if (words[ranks[i]].length() >= minLength) {
                hits.add(ranks[i]);
            }
        }
        hits.sort(null);
        List<String> result = new ArrayList<>(hits.size());
        for (int r : hits) {
            result.add(words[r]);
        }
        return result;
    }
}
