package de.florianzeidler.workaholic.storage;

import de.florianzeidler.workaholic.domain.WordList;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Loads the word list shipped with the app. */
public final class WordLists {

    static final String GERMAN = "/de/florianzeidler/workaholic/words/words-de.txt";

    private static CompletableFuture<WordList> german;

    private WordLists() {}

    /** Loads the German list once in the background; fails (the future completes exceptionally) if it cannot be read. */
    public static synchronized CompletableFuture<WordList> german() {
        if (german == null) {
            german = CompletableFuture.supplyAsync(() -> read(GERMAN), runnable -> {
                Thread t = new Thread(runnable, "word-list-loader");
                t.setDaemon(true);
                t.start();
            });
        }
        return german;
    }

    /** Reads a resource line by line as UTF-8 (line endings may differ between systems). */
    static WordList read(String resource) {
        try (InputStream in = WordLists.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IOException("Resource not found: " + resource);
            }
            List<String> lines = new ArrayList<>();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    lines.add(line);
                }
            }
            return WordList.of(lines);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
