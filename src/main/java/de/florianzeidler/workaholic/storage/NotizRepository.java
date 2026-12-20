package de.florianzeidler.workaholic.storage;

import de.florianzeidler.workaholic.domain.Notiz;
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

/** Speichert Notizen als Dateien im Ordner "notizen" unterhalb des Datenordners. */
public final class NotizRepository {

    private final Path ordner;
    private final Map<UUID, String> dateinamen = new HashMap<>();

    public NotizRepository(Path datenordner) {
        this.ordner = datenordner.resolve("notizen");
    }

    public static Path standardDatenordner() {
        return Path.of(System.getProperty("user.home")).resolve("workaholic-daten");
    }

    public Path notizenOrdner() {
        return ordner;
    }

    /** Legt den Ordner an, falls er fehlt, und liest alle lesbaren Notizen (neueste zuerst). */
    public List<Notiz> laden() {
        try {
            Files.createDirectories(ordner);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        dateinamen.clear();
        List<Notiz> ergebnis = new ArrayList<>();
        try (Stream<Path> dateien = Files.list(ordner)) {
            for (Path p : dateien.filter(f -> f.getFileName().toString().endsWith(Dateinamen.ENDUNG))
                    .sorted().toList()) {
                try {
                    Notiz n = NotizSerializer.lesen(Files.readString(p, StandardCharsets.UTF_8));
                    dateinamen.put(n.id(), p.getFileName().toString());
                    ergebnis.add(n);
                } catch (IllegalArgumentException | IOException e) {
                    System.err.println("Datei uebersprungen: " + p.getFileName() + " (" + e.getMessage() + ")");
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        ergebnis.sort(Comparator.comparing(Notiz::geaendert).reversed());
        return ergebnis;
    }

    /** Ob zu dieser Notiz bereits eine Datei geladen oder geschrieben wurde. */
    public boolean gespeichert(UUID id) {
        return dateinamen.containsKey(id);
    }

    /** Schreibt die Notiz. Der Dateiname folgt dem Titel; ändert sich der Titel, wird umbenannt. */
    public void speichern(Notiz n) {
        try {
            Files.createDirectories(ordner);
            String alt = dateinamen.get(n.id());
            String neu = alt;
            String gewuenscht = Dateinamen.basisname(n.titel());
            if (alt == null || !passt(alt, gewuenscht)) {
                String vergeben = alt;
                neu = Dateinamen.eindeutig(n.titel(),
                        name -> !name.equals(vergeben) && Files.exists(ordner.resolve(name)));
            }
            Path ziel = ordner.resolve(neu);
            Files.writeString(ziel, NotizSerializer.schreiben(n), StandardCharsets.UTF_8);
            if (alt != null && !alt.equals(neu)) {
                Files.deleteIfExists(ordner.resolve(alt));
            }
            dateinamen.put(n.id(), neu);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Der bestehende Name passt, wenn er basis.md oder basis-N.md lautet. */
    private static boolean passt(String dateiname, String basis) {
        String ohne = dateiname.substring(0, dateiname.length() - Dateinamen.ENDUNG.length());
        return ohne.equals(basis) || ohne.matches(java.util.regex.Pattern.quote(basis) + "-\\d+");
    }
}
