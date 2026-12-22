package de.florianzeidler.workaholic.storage;

import de.florianzeidler.workaholic.domain.Note;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.nodes.Tag;
import org.yaml.snakeyaml.representer.Representer;

/** Liest und schreibt Notizen als Markdown mit YAML-Front-Matter (siehe docs/datenformat.md). */
public final class NoteSerializer {

    private static final String DELIMITER = "---";

    private NoteSerializer() {}

    public static String write(Note n) {
        Map<String, Object> header = new LinkedHashMap<>();
        header.put("id", n.id().toString());
        header.put("typ", Note.TYPE);
        header.put("titel", n.title());
        header.put("erstellt", n.created().toString());
        header.put("geaendert", n.modified().toString());

        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        options.setLineBreak(DumperOptions.LineBreak.UNIX);
        options.setAllowUnicode(true);
        options.setDefaultScalarStyle(DumperOptions.ScalarStyle.PLAIN);
        options.setWidth(Integer.MAX_VALUE);
        Yaml yaml = new Yaml(new Representer(options), options);
        String yamlText = yaml.dump(header);

        String content = n.content().replace("\r\n", "\n").replace('\r', '\n');
        return DELIMITER + "\n" + yamlText + DELIMITER + "\n" + content;
    }

    public static Note read(String text) {
        String t = text.replace("\r\n", "\n").replace('\r', '\n');
        if (t.startsWith("﻿")) {
            t = t.substring(1);
        }
        if (!t.startsWith(DELIMITER + "\n")) {
            throw new IllegalArgumentException("Front-Matter fehlt");
        }
        int end = t.indexOf("\n" + DELIMITER + "\n", DELIMITER.length());
        int contentStart;
        String yamlText;
        if (end >= 0) {
            yamlText = t.substring(DELIMITER.length() + 1, end + 1);
            contentStart = end + DELIMITER.length() + 2;
        } else if (t.endsWith("\n" + DELIMITER)) {
            yamlText = t.substring(DELIMITER.length() + 1, t.length() - DELIMITER.length());
            contentStart = t.length();
        } else {
            throw new IllegalArgumentException("Front-Matter nicht abgeschlossen");
        }
        String content = t.substring(contentStart);

        LoaderOptions lo = new LoaderOptions();
        Yaml yaml = new Yaml(new SafeConstructor(lo));
        Object loaded = yaml.load(yamlText);
        if (!(loaded instanceof Map<?, ?> header)) {
            throw new IllegalArgumentException("Front-Matter ist keine Zuordnung");
        }
        try {
            String type = required(header, "typ");
            if (!Note.TYPE.equals(type)) {
                throw new IllegalArgumentException("Unbekannter Typ: " + type);
            }
            return new Note(
                    UUID.fromString(required(header, "id")),
                    header.get("titel") == null ? "" : String.valueOf(header.get("titel")),
                    timestamp(header, "erstellt"),
                    timestamp(header, "geaendert"),
                    content);
        } catch (java.time.format.DateTimeParseException e) {
            throw new IllegalArgumentException("Ungueltiger Zeitstempel", e);
        }
    }

    /** YAML liest unquotierte Zeitstempel als Datum, quotierte als Text; beides ist erlaubt. */
    private static Instant timestamp(Map<?, ?> header, String key) {
        Object value = header.get(key);
        if (value instanceof java.util.Date d) {
            return d.toInstant();
        }
        return Instant.parse(required(header, key));
    }

    private static String required(Map<?, ?> header, String key) {
        Object value = header.get(key);
        if (value == null) {
            throw new IllegalArgumentException("Feld fehlt: " + key);
        }
        return String.valueOf(value);
    }
}
