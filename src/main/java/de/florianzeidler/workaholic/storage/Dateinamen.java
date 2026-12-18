package de.florianzeidler.workaholic.storage;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/** Erzeugt windows-taugliche Dateinamen aus Titeln. */
public final class Dateinamen {

    static final String ENDUNG = ".md";
    private static final String STANDARD = "unbenannt";
    private static final int MAX_LAENGE = 80;
    private static final Set<String> RESERVIERT = Set.of("con", "prn", "aux", "nul",
            "com1", "com2", "com3", "com4", "com5", "com6", "com7", "com8", "com9",
            "lpt1", "lpt2", "lpt3", "lpt4", "lpt5", "lpt6", "lpt7", "lpt8", "lpt9");

    private Dateinamen() {}

    /** Basisname ohne Endung, z. B. "Grüße: Welt!" wird zu "gruesse-welt". */
    public static String basisname(String titel) {
        String s = titel.toLowerCase(Locale.ROOT)
                .replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss");
        s = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        s = s.replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (s.length() > MAX_LAENGE) {
            s = s.substring(0, MAX_LAENGE).replaceAll("-+$", "");
        }
        if (s.isEmpty()) {
            s = STANDARD;
        }
        if (RESERVIERT.contains(s)) {
            s = s + "-1";
        }
        return s;
    }

    /** Liefert den ersten freien Dateinamen: name.md, name-2.md, name-3.md ... */
    public static String eindeutig(String titel, Predicate<String> belegt) {
        String basis = basisname(titel);
        String name = basis + ENDUNG;
        for (int i = 2; belegt.test(name); i++) {
            name = basis + "-" + i + ENDUNG;
        }
        return name;
    }
}
