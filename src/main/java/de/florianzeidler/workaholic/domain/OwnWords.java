package de.florianzeidler.workaholic.domain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * The user's own words, counted over all titles and texts. Held in memory and updated per note, like
 * {@link LinkIndex}; nothing is stored. A word counts from {@link #MIN_COUNT} occurrences, so single
 * typing errors are not suggested. Not thread-safe.
 */
public final class OwnWords {

    /** Occurrences (ignoring case) from which a word is suggested. */
    public static final int MIN_COUNT = 2;

    private final Map<UUID, Map<String, Integer>> perNote = new HashMap<>();
    private final TreeMap<String, Map<String, Integer>> byKey = new TreeMap<>();

    public static OwnWords build(Collection<Note> all) {
        OwnWords words = new OwnWords();
        all.forEach(words::update);
        return words;
    }

    /** Adds a new note or replaces the existing one with the same ID. */
    public void update(Note n) {
        remove(n.id());
        Map<String, Integer> words = WordCompletion.words(n.title(), n.content());
        if (words.isEmpty()) {
            return;
        }
        perNote.put(n.id(), words);
        words.forEach((form, count) -> byKey
                .computeIfAbsent(form.toLowerCase(Locale.ROOT), k -> new HashMap<>()).merge(form, count, Integer::sum));
    }

    public void remove(UUID id) {
        Map<String, Integer> old = perNote.remove(id);
        if (old == null) {
            return;
        }
        old.forEach((form, count) -> {
            String key = form.toLowerCase(Locale.ROOT);
            Map<String, Integer> forms = byKey.get(key);
            if (forms.merge(form, -count, Integer::sum) <= 0) {
                forms.remove(form);
            }
            if (forms.isEmpty()) {
                byKey.remove(key);
            }
        });
    }

    /**
     * Words that start with {@code lowerPrefix} and are at least {@code minLength} letters long, most
     * frequent first, equally frequent ones alphabetically. Each word is spelled as it is written most
     * often.
     */
    public List<String> startingWith(String lowerPrefix, int minLength) {
        record Hit(String word, int count) {}
        List<Hit> hits = new ArrayList<>();
        for (Map<String, Integer> forms : byKey.subMap(lowerPrefix, true, lowerPrefix + Character.MAX_VALUE, true)
                .values()) {
            int total = forms.values().stream().mapToInt(Integer::intValue).sum();
            if (total < MIN_COUNT) {
                continue;
            }
            String best = forms.entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                    .findFirst().orElseThrow().getKey();
            if (best.length() >= minLength) {
                hits.add(new Hit(best, total));
            }
        }
        hits.sort(Comparator.comparingInt(Hit::count).reversed().thenComparing(Hit::word));
        return hits.stream().map(Hit::word).toList();
    }
}
