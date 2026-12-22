package de.florianzeidler.workaholic.ui;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.domain.Notiz;
import de.florianzeidler.workaholic.storage.NotizRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import javafx.scene.Scene;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

/** Laden, Bearbeiten und Speichern mit echten Dateien: die Anzeige ändert nie den Inhalt. */
@ExtendWith(ApplicationExtension.class)
class MarkdownEditorIT {

    private static final String INHALT = """
            # Überschrift mit Ümläuten 😀

            Text mit **fett**, _kursiv_, `code` und [[Ziel|Anzeige]] sowie [Link](http://x.de).

            > Zitat
            - [ ] offen
            - [x] erledigt
            1. eins

            ```
            # kein Titel
            **kein fett**
            ```
            Ende ohne Zeilenumbruch""";

    @TempDir
    Path daten;

    private MarkdownEditor editor;
    private NotizRepository repo;

    @Start
    void start(Stage stage) {
        editor = new MarkdownEditor();
        stage.setScene(new Scene(editor, 600, 400));
        stage.show();
    }

    private Path ablegen(String inhalt) {
        Instant t = Instant.parse("2026-01-01T00:00:00Z");
        repo = new NotizRepository(daten);
        repo.speichern(Notiz.neu(t).mitInhalt("Test", inhalt, t));
        return daten.resolve("notizen").resolve("test.md");
    }

    private Notiz laden() {
        return new NotizRepository(daten).laden().get(0);
    }

    @Test
    void ladenUndSpeichernOhneAenderungIstByteGleich(FxRobot robot) throws IOException {
        Path datei = ablegen(INHALT);
        byte[] vorher = Files.readAllBytes(datei);
        Notiz n = laden();
        repo = new NotizRepository(daten); // wie die App: ein Repository für Laden und Speichern
        repo.laden();

        robot.interact(() -> editor.setMarkdown(n.inhalt()));
        WaitForAsyncUtils.waitForFxEvents();
        // Schreibmarke durch alle Zeilen wandern lassen: Anzeige wechselt, Inhalt nicht
        int zeilen = n.inhalt().split("\n", -1).length;
        for (int i = 0; i < zeilen; i++) {
            int z = i;
            robot.interact(() -> editor.moveTo(z, 0));
            WaitForAsyncUtils.waitForFxEvents();
        }
        assertThat(editor.getMarkdown()).isEqualTo(n.inhalt());

        repo.speichern(n.mitInhalt(n.titel(), editor.getMarkdown(), n.geaendert()));
        assertThat(Files.readAllBytes(datei)).isEqualTo(vorher);
    }

    @Test
    void checkboxKlickAendertGenauEinZeichenInDerDatei(FxRobot robot) throws IOException {
        Path datei = ablegen(INHALT);
        String vorher = Files.readString(datei);
        Notiz n = laden();
        repo = new NotizRepository(daten); // wie die App: ein Repository für Laden und Speichern
        repo.laden();
        robot.interact(() -> editor.setMarkdown(n.inhalt()));
        WaitForAsyncUtils.waitForFxEvents();
        robot.interact(() -> editor.moveTo(0, 0));
        WaitForAsyncUtils.waitForFxEvents();

        robot.clickOn("☐ ");
        repo.speichern(n.mitInhalt(n.titel(), editor.getMarkdown(), n.geaendert()));

        String nachher = Files.readString(datei);
        assertThat(nachher).hasSameSizeAs(vorher);
        int unterschiede = 0;
        for (int i = 0; i < vorher.length(); i++) {
            if (vorher.charAt(i) != nachher.charAt(i)) {
                unterschiede++;
                assertThat(vorher.charAt(i)).isEqualTo(' ');
                assertThat(nachher.charAt(i)).isEqualTo('x');
            }
        }
        assertThat(unterschiede).isEqualTo(1);
        assertThat(nachher).contains("- [x] offen");
    }

    @Test
    void bearbeitenInDerCursorzeileAendertNurDiesenText(FxRobot robot) {
        robot.interact(() -> editor.setMarkdown(INHALT));
        WaitForAsyncUtils.waitForFxEvents();
        robot.interact(() -> editor.insertText(2, "X"));
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.getMarkdown()).isEqualTo(INHALT.substring(0, 2) + "X" + INHALT.substring(2));
    }
}
