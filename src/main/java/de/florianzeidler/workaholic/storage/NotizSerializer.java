package de.florianzeidler.workaholic.storage;

import de.florianzeidler.workaholic.domain.Notiz;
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
public final class NotizSerializer {

    private static final String TRENNER = "---";

    private NotizSerializer() {}

    public static String schreiben(Notiz n) {
        Map<String, Object> kopf = new LinkedHashMap<>();
        kopf.put("id", n.id().toString());
        kopf.put("typ", Notiz.TYP);
        kopf.put("titel", n.titel());
        kopf.put("erstellt", n.erstellt().toString());
        kopf.put("geaendert", n.geaendert().toString());

        DumperOptions opt = new DumperOptions();
        opt.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        opt.setLineBreak(DumperOptions.LineBreak.UNIX);
        opt.setAllowUnicode(true);
        opt.setDefaultScalarStyle(DumperOptions.ScalarStyle.PLAIN);
        opt.setWidth(Integer.MAX_VALUE);
        Yaml yaml = new Yaml(new Representer(opt), opt);
        String yamlText = yaml.dump(kopf);

        String inhalt = n.inhalt().replace("\r\n", "\n").replace('\r', '\n');
        return TRENNER + "\n" + yamlText + TRENNER + "\n" + inhalt;
    }

    public static Notiz lesen(String text) {
        String t = text.replace("\r\n", "\n").replace('\r', '\n');
        if (t.startsWith("﻿")) {
            t = t.substring(1);
        }
        if (!t.startsWith(TRENNER + "\n")) {
            throw new IllegalArgumentException("Front-Matter fehlt");
        }
        int ende = t.indexOf("\n" + TRENNER + "\n", TRENNER.length());
        int inhaltStart;
        String yamlText;
        if (ende >= 0) {
            yamlText = t.substring(TRENNER.length() + 1, ende + 1);
            inhaltStart = ende + TRENNER.length() + 2;
        } else if (t.endsWith("\n" + TRENNER)) {
            yamlText = t.substring(TRENNER.length() + 1, t.length() - TRENNER.length());
            inhaltStart = t.length();
        } else {
            throw new IllegalArgumentException("Front-Matter nicht abgeschlossen");
        }
        String inhalt = t.substring(inhaltStart);

        LoaderOptions lo = new LoaderOptions();
        Yaml yaml = new Yaml(new SafeConstructor(lo));
        Object geladen = yaml.load(yamlText);
        if (!(geladen instanceof Map<?, ?> kopf)) {
            throw new IllegalArgumentException("Front-Matter ist keine Zuordnung");
        }
        try {
            String typ = pflicht(kopf, "typ");
            if (!Notiz.TYP.equals(typ)) {
                throw new IllegalArgumentException("Unbekannter Typ: " + typ);
            }
            return new Notiz(
                    UUID.fromString(pflicht(kopf, "id")),
                    kopf.get("titel") == null ? "" : String.valueOf(kopf.get("titel")),
                    zeit(kopf, "erstellt"),
                    zeit(kopf, "geaendert"),
                    inhalt);
        } catch (java.time.format.DateTimeParseException e) {
            throw new IllegalArgumentException("Ungueltiger Zeitstempel", e);
        }
    }

    /** YAML liest unquotierte Zeitstempel als Datum, quotierte als Text; beides ist erlaubt. */
    private static Instant zeit(Map<?, ?> kopf, String schluessel) {
        Object wert = kopf.get(schluessel);
        if (wert instanceof java.util.Date d) {
            return d.toInstant();
        }
        return Instant.parse(pflicht(kopf, schluessel));
    }

    private static String pflicht(Map<?, ?> kopf, String schluessel) {
        Object wert = kopf.get(schluessel);
        if (wert == null) {
            throw new IllegalArgumentException("Feld fehlt: " + schluessel);
        }
        return String.valueOf(wert);
    }
}
