package de.florianzeidler.workaholic.storage;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/** Erzeugt windows-taugliche Dateinamen aus Titeln. */
public final class FileNames {

    static final String EXTENSION = ".md";
    private static final String DEFAULT_NAME = "unbenannt";
    private static final int MAX_LENGTH = 80;
    private static final Set<String> RESERVED = Set.of("con", "prn", "aux", "nul",
            "com1", "com2", "com3", "com4", "com5", "com6", "com7", "com8", "com9",
            "lpt1", "lpt2", "lpt3", "lpt4", "lpt5", "lpt6", "lpt7", "lpt8", "lpt9");

    private FileNames() {}

    /** Basisname ohne Endung, z. B. "Grüße: Welt!" wird zu "gruesse-welt". */
    public static String baseName(String title) {
        String s = title.toLowerCase(Locale.ROOT)
                .replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss");
        s = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        s = s.replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (s.length() > MAX_LENGTH) {
            s = s.substring(0, MAX_LENGTH).replaceAll("-+$", "");
        }
        if (s.isEmpty()) {
            s = DEFAULT_NAME;
        }
        if (RESERVED.contains(s)) {
            s = s + "-1";
        }
        return s;
    }

    /** Liefert den ersten freien Dateinamen: name.md, name-2.md, name-3.md ... */
    public static String unique(String title, Predicate<String> taken) {
        String base = baseName(title);
        String name = base + EXTENSION;
        for (int i = 2; taken.test(name); i++) {
            name = base + "-" + i + EXTENSION;
        }
        return name;
    }
}
