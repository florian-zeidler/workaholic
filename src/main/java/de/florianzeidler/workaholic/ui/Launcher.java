package de.florianzeidler.workaholic.ui;

/**
 * Entry point for the executable JAR. The class deliberately does not extend
 * {@code Application}, otherwise JavaFX does not start on the class path.
 */
public final class Launcher {

    private Launcher() {}

    public static void main(String[] args) {
        Main.main(args);
    }
}
