package de.florianzeidler.workaholic.storage;

import de.florianzeidler.workaholic.domain.Note;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/** Stores notes as files in the folder "notizen" below the data folder. */
public final class NoteRepository {

    private final Path folder;
    private final Map<UUID, String> fileNames = new HashMap<>();

    public NoteRepository(Path dataFolder) {
        this.folder = dataFolder.resolve("notizen");
    }

    public static Path defaultDataFolder() {
        return Path.of(System.getProperty("user.home")).resolve("workaholic-daten");
    }

    public Path notesFolder() {
        return folder;
    }

    /** Creates the folder if it is missing and reads all readable notes (newest first). */
    public List<Note> load() {
        try {
            Files.createDirectories(folder);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        fileNames.clear();
        List<Note> result = new ArrayList<>();
        try (Stream<Path> files = Files.list(folder)) {
            for (Path p : files.filter(f -> f.getFileName().toString().endsWith(FileNames.EXTENSION))
                    .sorted().toList()) {
                try {
                    Note n = NoteSerializer.read(Files.readString(p, StandardCharsets.UTF_8));
                    fileNames.put(n.id(), p.getFileName().toString());
                    result.add(n);
                } catch (IllegalArgumentException | IOException e) {
                    System.err.println("Datei uebersprungen: " + p.getFileName() + " (" + e.getMessage() + ")");
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        result.sort(Comparator.comparing(Note::modified).reversed());
        return result;
    }

    /** Whether a file has already been loaded or written for this note. */
    public boolean saved(UUID id) {
        return fileNames.containsKey(id);
    }

    /** Writes the note. The file name follows the title; if the title changes, the file is renamed. */
    public void save(Note n) {
        try {
            Files.createDirectories(folder);
            String old = fileNames.get(n.id());
            String fresh = old;
            String desired = FileNames.baseName(n.title());
            if (old == null || !fits(old, desired)) {
                String taken = old;
                fresh = FileNames.unique(n.title(),
                        name -> !name.equals(taken) && Files.exists(folder.resolve(name)));
            }
            Path target = folder.resolve(fresh);
            Files.writeString(target, NoteSerializer.write(n), StandardCharsets.UTF_8);
            if (old != null && !old.equals(fresh)) {
                Files.deleteIfExists(folder.resolve(old));
            }
            fileNames.put(n.id(), fresh);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The existing name fits if it is base.md or base-N.md. */
    private static boolean fits(String fileName, String base) {
        String without = fileName.substring(0, fileName.length() - FileNames.EXTENSION.length());
        return without.equals(base) || without.matches(java.util.regex.Pattern.quote(base) + "-\\d+");
    }
}
