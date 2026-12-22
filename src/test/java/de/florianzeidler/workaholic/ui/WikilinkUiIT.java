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
import javafx.scene.Scene;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

@ExtendWith(ApplicationExtension.class)
class WikilinkUiIT {

    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant T1 = Instant.parse("2026-02-01T00:00:00Z");

    private Path data;
    private final List<String> questions = new ArrayList<>();
    private final List<String> warnings = new ArrayList<>();

    private void createNote(NoteRepository repo, String title, String content, Instant timestamp) {
        repo.save(Note.create(timestamp).withContent(title, content, timestamp));
    }

    @Start
    void start(Stage stage) throws IOException {
        data = Files.createTempDirectory("workaholic-ui");
        NoteRepository repo = new NoteRepository(data);
        createNote(repo, "Ziel", "Zielinhalt", T0);
        createNote(repo, "Start", "Erste Zeile\nGehe zu [[Ziel|dorthin]] oder [[Neues Thema]].", T1);
        UserPrompts yes = new UserPrompts() {
            @Override
            public boolean confirm(String question) {
                questions.add(question);
                return true;
            }

            @Override
            public void warn(String text) {
                warnings.add(text);
            }
        };
        stage.setScene(new Scene(new MainWindow(repo, yes), 800, 500));
        stage.show();
    }

    private static String title(FxRobot robot) {
        return robot.lookup("#title").queryAs(TextField.class).getText();
    }

    @Test
    void linkInEditorOpensTargetNote(FxRobot robot) {
        assertThat(title(robot)).isEqualTo("Start");
        robot.clickOn("dorthin");
        assertThat(title(robot)).isEqualTo("Ziel");
        assertThat(robot.lookup("#text").queryAs(MarkdownEditor.class).getMarkdown()).isEqualTo("Zielinhalt");
    }

    @Test
    void linkWithoutTargetCreatesNewNoteAndOpensIt(FxRobot robot) {
        robot.clickOn(".wikilink-missing");
        assertThat(title(robot)).isEqualTo("Neues Thema");
        assertThat(data.resolve("notizen").resolve("neues-thema.md")).isRegularFile();
        assertThat(robot.lookup("#noteList").queryListView().getItems()).hasSize(3);
    }

    @Test
    void renameAdjustsLinkAfterConfirmation(FxRobot robot) throws IOException {
        ListView<Note> noteList = robot.lookup("#noteList").queryListView();
        Note target = noteList.getItems().stream().filter(n -> n.title().equals("Ziel")).findFirst().orElseThrow();
        robot.interact(() -> noteList.getSelectionModel().select(target));
        robot.interact(() -> robot.lookup("#title").queryAs(TextField.class).setText("Umbenannt"));
        robot.clickOn("#title").push(KeyCode.ENTER);

        assertThat(questions).containsExactly("1 Links in 1 Notizen anpassen?");
        String start = Files.readString(data.resolve("notizen").resolve("start.md"));
        assertThat(start).endsWith("Erste Zeile\nGehe zu [[Umbenannt|dorthin]] oder [[Neues Thema]].");

        robot.interact(() -> noteList.getSelectionModel().select(noteList.getItems().stream()
                .filter(n -> n.title().equals("Start")).findFirst().orElseThrow()));
        robot.clickOn("dorthin");
        assertThat(title(robot)).isEqualTo("Umbenannt");
    }

    @Test
    void duplicateTitleWarns(FxRobot robot) {
        robot.interact(() -> robot.lookup("#title").queryAs(TextField.class).setText("Ziel"));
        robot.clickOn("#title").push(KeyCode.ENTER);
        assertThat(warnings).hasSize(1);
    }

    private void selectNote(FxRobot robot, String title) {
        ListView<Note> noteList = robot.lookup("#noteList").queryListView();
        robot.interact(() -> noteList.getSelectionModel().select(noteList.getItems().stream()
                .filter(n -> n.title().equals(title)).findFirst().orElseThrow()));
    }

    @Test
    void backlinksShowLinkingNoteAndClickOpensIt(FxRobot robot) {
        selectNote(robot, "Ziel");
        assertThat(robot.lookup("#backlinksTitle").queryLabeled().getText()).isEqualTo("Rückverweise (1)");
        assertThat(robot.lookup("#backlinks").queryListView().getItems()).hasSize(1);
        robot.clickOn("Gehe zu [[Ziel|dorthin]] oder [[Neues Thema]].");
        assertThat(title(robot)).isEqualTo("Start");
    }

    @Test
    void removingLinkAndSavingMakesEntryDisappear(FxRobot robot) {
        selectNote(robot, "Start");
        robot.interact(() -> robot.lookup("#text").queryAs(MarkdownEditor.class).setMarkdown("ohne Links"));
        // Leaving the note saves the pending change.
        selectNote(robot, "Ziel");
        assertThat(robot.lookup("#backlinksTitle").queryLabeled().getText()).isEqualTo("Rückverweise (0)");
        assertThat(robot.lookup("#backlinks").queryListView().getItems()).isEmpty();
    }
}
