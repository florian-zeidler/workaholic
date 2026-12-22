package de.florianzeidler.workaholic.ui;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.storage.NoteRepository;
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
class NoteUiIT {

    @TempDir
    static Path data;

    @Start
    void start(Stage stage) {
        stage.setScene(new Scene(new MainWindow(new NoteRepository(data)), 800, 500));
        stage.show();
    }

    @Test
    void createAndSaveNewNote(FxRobot robot) throws IOException {
        robot.clickOn("#newNote");
        robot.clickOn("#title").write("Meine erste Notiz");
        robot.clickOn("#text").write("Hallo Welt");
        robot.clickOn("#save");

        ListView<?> noteList = robot.lookup("#noteList").queryListView();
        assertThat(noteList.getItems()).hasSize(1);

        Path file = data.resolve("notizen").resolve("meine-erste-notiz.md");
        assertThat(file).isRegularFile();
        String content = Files.readString(file, StandardCharsets.UTF_8);
        assertThat(content).contains("titel: Meine erste Notiz").endsWith("\n---\nHallo Welt");
    }

    @Test
    void labelsAndPromptText(FxRobot robot) {
        assertThat(robot.lookup("#newNote").queryButton().getText()).isEqualTo("Neue Notiz");
        assertThat(robot.lookup("#save").queryButton().getText()).isEqualTo("Speichern");
        assertThat(robot.lookup("#title").queryTextInputControl().getPromptText()).isEqualTo("Titel");
    }
}
