package de.florianzeidler.workaholic.ui;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.domain.Note;
import de.florianzeidler.workaholic.storage.NoteRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.input.KeyCode;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

/** Real mouse clicks in the note list while the note being left has pending changes. */
@ExtendWith(ApplicationExtension.class)
class NoteListClickUiIT {

    private Path data;
    private final List<String> questions = new ArrayList<>();

    /** Shows a window like the real dialogs, so that the main window loses the focus, and closes it again. */
    private final UserPrompts closingPrompts = new UserPrompts() {
        @Override
        public boolean confirm(String question) {
            questions.add(question);
            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.getDialogPane().getButtonTypes().add(ButtonType.YES);
            dialog.setOnShown(e -> Platform.runLater(
                    () -> Platform.runLater(dialog::close)));
            dialog.showAndWait();
            return true;
        }

        @Override
        public void warn(String text) {
            confirm(text);
        }
    };

    @Start
    void start(Stage stage) throws IOException {
        data = Files.createTempDirectory("workaholic-click");
        NoteRepository repo = new NoteRepository(data);
        createNote(repo, "Dora", "Text Dora", "2026-01-01T00:00:00Z");
        createNote(repo, "Caesar", "Text Caesar", "2026-02-01T00:00:00Z");
        createNote(repo, "Berta", "Siehe [[Dora]]", "2026-03-01T00:00:00Z");
        createNote(repo, "Anton", "Text Anton", "2026-04-01T00:00:00Z");
        stage.setScene(new Scene(new MainWindow(repo, closingPrompts), 800, 500));
        stage.show();
    }

    private static void createNote(NoteRepository repo, String title, String content, String time) {
        Instant t = Instant.parse(time);
        repo.save(Note.create(t).withContent(title, content, t));
    }

    private void clickNote(FxRobot robot, String title) {
        Node cell = robot.from(robot.lookup("#noteList"))
                .lookup((Node n) -> n instanceof ListCell<?> c && title.equals(c.getText())).query();
        robot.clickOn(cell);
        WaitForAsyncUtils.waitForFxEvents();
    }

    private void assertOpen(FxRobot robot, String title, String content) {
        ListView<Note> list = robot.lookup("#noteList").queryListView();
        assertThat(robot.lookup("#title").queryTextInputControl().getText()).isEqualTo(title);
        assertThat(robot.lookup("#text").queryAs(MarkdownEditor.class).getMarkdown()).isEqualTo(content);
        assertThat(list.getSelectionModel().getSelectedItem().title()).isEqualTo(title);
    }

    @Test
    void clickAfterTitleChangeOpensClickedNote(FxRobot robot) {
        clickNote(robot, "Caesar");
        robot.clickOn("#title").write("x");
        clickNote(robot, "Berta");
        assertOpen(robot, "Berta", "Siehe [[Dora]]");
        assertThat(data.resolve("notizen").resolve("caesarx.md")).isRegularFile();
        assertThat(data.resolve("notizen").resolve("caesar.md")).doesNotExist();
    }

    @Test
    void clickAfterTitleAndTextChangeOpensClickedNote(FxRobot robot) throws IOException {
        clickNote(robot, "Caesar");
        robot.clickOn("#text").write("y");
        robot.clickOn("#title").write("x");
        clickNote(robot, "Anton");
        assertOpen(robot, "Anton", "Text Anton");
        assertThat(Files.readString(data.resolve("notizen").resolve("caesarx.md"))).contains("y");
    }

    @Test
    void listDoesNotMoveWhileTypingAndIsSortedWhenNoteIsLeft(FxRobot robot) throws IOException {
        ListView<Note> list = robot.lookup("#noteList").queryListView();
        clickNote(robot, "Caesar");
        robot.clickOn("#text").write("y");
        robot.sleep((long) MainWindow.AUTOSAVE_DELAY.toMillis() + 600);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(Files.readString(data.resolve("notizen").resolve("caesar.md"))).contains("y");
        assertThat(list.getItems()).extracting(Note::title).containsExactly("Anton", "Berta", "Caesar", "Dora");
        assertThat(list.getSelectionModel().getSelectedItem().title()).isEqualTo("Caesar");

        clickNote(robot, "Berta");
        assertOpen(robot, "Berta", "Siehe [[Dora]]");
        assertThat(list.getItems()).extracting(Note::title).containsExactly("Caesar", "Anton", "Berta", "Dora");
    }

    @Test
    void clickAfterNewNoteOpensClickedNoteAndKeepsNewOne(FxRobot robot) {
        robot.clickOn("#newNote").write("Neu");
        robot.clickOn("#text").write("Hallo");
        clickNote(robot, "Berta");
        assertOpen(robot, "Berta", "Siehe [[Dora]]");
        clickNote(robot, "Neu");
        assertOpen(robot, "Neu", "Hallo");
    }

    @Test
    void clickAfterRenamingLinkedNoteAsksOnceAndOpensClickedNote(FxRobot robot) {
        clickNote(robot, "Dora");
        robot.clickOn("#title").write("x");
        clickNote(robot, "Berta");
        assertThat(questions).containsExactly("1 Links in 1 Notizen anpassen?");
        assertOpen(robot, "Berta", "Siehe [[Dorax]]");
    }

    @Test
    void enterAfterRenamingLinkedNoteAsksOnce(FxRobot robot) {
        clickNote(robot, "Dora");
        robot.clickOn("#title").write("x").push(KeyCode.ENTER);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(questions).containsExactly("1 Links in 1 Notizen anpassen?");
        assertOpen(robot, "Dorax", "Text Dora");
    }
}
