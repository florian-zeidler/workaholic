package de.florianzeidler.workaholic.ui;

/**
 * Einstiegspunkt fuer das ausfuehrbare JAR. Die Klasse erbt bewusst nicht von
 * {@code Application}, sonst startet JavaFX auf dem Klassenpfad nicht.
 */
public final class Launcher {

    private Launcher() {}

    public static void main(String[] args) {
        Main.main(args);
    }
}
