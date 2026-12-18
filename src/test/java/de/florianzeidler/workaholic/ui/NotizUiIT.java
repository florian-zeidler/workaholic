package de.florianzeidler.workaholic.ui;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.storage.NotizRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javafx.scene.Scene;
import javafx.scene.control.ListView;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

@ExtendWith(ApplicationExtension.class)
class NotizUiIT {

    @TempDir
    static Path daten;

    @Start
    void start(Stage stage) {
        stage.setScene(new Scene(new Hauptfenster(new NotizRepository(daten)), 800, 500));
        stage.show();
    }

    @Test
    void neueNotizAnlegenUndSpeichern(FxRobot robot) throws IOException {
        robot.clickOn("#neueNotiz");
        robot.clickOn("#titel").write("Meine erste Notiz");
        robot.clickOn("#text").write("Hallo Welt");
        robot.clickOn("#speichern");

        ListView<?> liste = robot.lookup("#liste").queryListView();
        assertThat(liste.getItems()).hasSize(1);

        Path datei = daten.resolve("notizen").resolve("meine-erste-notiz.md");
        assertThat(datei).isRegularFile();
        String inhalt = Files.readString(datei, StandardCharsets.UTF_8);
        assertThat(inhalt).contains("titel: Meine erste Notiz").endsWith("\n---\nHallo Welt");
    }
}
