package de.florianzeidler.workaholic.ui;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.domain.Note;
import de.florianzeidler.workaholic.storage.NoteRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import javafx.event.Event;
import javafx.scene.Scene;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

/** Notes are saved without a save button: after a pause, when leaving the title field, and when leaving the note. */
@ExtendWith(ApplicationExtension.class)
class AutoSaveUiIT {

    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant T1 = Instant.parse("2026-02-01T00:00:00Z");
    /** A bit more than the pause before saving. */
    private static final int WAIT_MS = 1600;

    private Path data;
    private Stage stage;
    private boolean confirmAnswer = true;
    private final List<String> questions = new ArrayList<>();
    private final List<String> warnings = new ArrayList<>();

    @Start
    void start(Stage stage) throws IOException {
        this.stage = stage;
        data = Files.createTempDirectory("workaholic-autosave");
        NoteRepository repo = new NoteRepository(data);
        repo.save(Note.create(T0).withContent("Alpha", "Text A", T0));
        repo.save(Note.create(T1).withContent("Beta", "Text B", T1));
        UserPrompts prompts = new UserPrompts() {
            @Override
            public boolean confirm(String question) {
                questions.add(question);
                return confirmAnswer;
            }

            @Override
            public void warn(String text) {
                warnings.add(text);
            }
        };
        stage.setScene(new Scene(new MainWindow(repo, prompts), 800, 500));
        stage.show();
    }

    private Path file(String name) {
        return data.resolve("notizen").resolve(name);
    }

    private String read(String name) throws IOException {
        return Files.readString(file(name), StandardCharsets.UTF_8);
    }

    private MarkdownEditor editor(FxRobot robot) {
        return robot.lookup("#text").queryAs(MarkdownEditor.class);
    }

    private TextField title(FxRobot robot) {
        return robot.lookup("#title").queryAs(TextField.class);
    }

    @SuppressWarnings("unchecked")
    private String selectedTitle(FxRobot robot) {
        ListView<Note> list = robot.lookup("#noteList").queryListView();
        return list.getSelectionModel().getSelectedItem().title();
    }

    private void select(FxRobot robot, String noteTitle) {
        ListView<Note> list = robot.lookup("#noteList").queryListView();
        robot.interact(() -> list.getSelectionModel().select(list.getItems().stream()
                .filter(n -> n.title().equals(noteTitle)).findFirst().orElseThrow()));
        WaitForAsyncUtils.waitForFxEvents();
    }

    @Test
    void switchingNoteInListKeepsChanges(FxRobot robot) throws IOException {
        robot.clickOn(editor(robot)).write(" mehr");
        select(robot, "Alpha");
        assertThat(editor(robot).getMarkdown()).isEqualTo("Text A");
        select(robot, "Beta");
        assertThat(editor(robot).getMarkdown()).isEqualTo("Text B mehr");
        assertThat(read("beta.md")).endsWith("\n---\nText B mehr");
    }

    @Test
    void textIsSavedAfterPauseAndCaretStays(FxRobot robot) throws IOException {
        robot.clickOn(editor(robot)).write(" mehr");
        int caret = editor(robot).getCaretPosition();
        robot.sleep(WAIT_MS);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(read("beta.md")).endsWith("\n---\nText B mehr");
        assertThat(editor(robot).getCaretPosition()).isEqualTo(caret);
        assertThat(editor(robot).isFocused()).isTrue();
        assertThat(selectedTitle(robot))
                .isEqualTo("Beta");
        // Undo still works after saving.
        robot.push(KeyCode.SHORTCUT, KeyCode.Z);
        assertThat(editor(robot).getMarkdown()).isEqualTo("Text B");
        robot.sleep(WAIT_MS);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(read("beta.md")).endsWith("\n---\nText B");
    }

    @Test
    void checkboxClickIsSaved(FxRobot robot) throws IOException {
        robot.interact(() -> editor(robot).setMarkdown("Anfang\n- [ ] Aufgabe"));
        WaitForAsyncUtils.waitForFxEvents();
        robot.clickOn("☐ ");
        robot.sleep(WAIT_MS);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(read("beta.md")).endsWith("\n---\nAnfang\n- [x] Aufgabe");
    }

    @Test
    void titleIsOnlyTakenOverWhenFieldIsLeft(FxRobot robot) throws IOException {
        robot.clickOn(title(robot)).write(" neu");
        robot.sleep(WAIT_MS);
        assertThat(file("beta.md")).isRegularFile();
        assertThat(file("beta-neu.md")).doesNotExist();
        robot.push(KeyCode.ENTER);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(file("beta-neu.md")).isRegularFile();
        assertThat(file("beta.md")).doesNotExist();
        // Leaving the field afterwards does not ask again.
        robot.clickOn(editor(robot));
        assertThat(warnings).isEmpty();
    }

    @Test
    void duplicateTitleWarnsOnceWhenLeavingField(FxRobot robot) {
        robot.clickOn(title(robot)).write("x");
        robot.interact(() -> title(robot).setText("Alpha"));
        robot.push(KeyCode.ENTER);
        robot.clickOn(editor(robot));
        assertThat(warnings).hasSize(1);
    }

    @Test
    void closingWindowRightAfterTypingSaves(FxRobot robot) throws IOException {
        robot.clickOn(editor(robot)).write(" mehr");
        robot.interact(() -> Event.fireEvent(stage, new WindowEvent(stage, WindowEvent.WINDOW_CLOSE_REQUEST)));
        assertThat(read("beta.md")).endsWith("\n---\nText B mehr");
    }

    @Test
    void emptyNewNoteCreatesNoFile(FxRobot robot) throws IOException {
        robot.clickOn("#newNote");
        select(robot, "Alpha");
        robot.clickOn("#newNote");
        ListView<?> list = robot.lookup("#noteList").queryListView();
        robot.interact(() -> Event.fireEvent(stage, new WindowEvent(stage, WindowEvent.WINDOW_CLOSE_REQUEST)));
        try (Stream<Path> files = Files.list(data.resolve("notizen"))) {
            assertThat(files.map(f -> f.getFileName().toString())).containsExactlyInAnyOrder("alpha.md", "beta.md");
        }
        assertThat(list.getItems()).hasSize(2);
    }

    @Test
    void unchangedNoteIsNotWritten(FxRobot robot) throws IOException {
        FileTime old = FileTime.fromMillis(1_000_000_000L);
        Files.setLastModifiedTime(file("alpha.md"), old);
        Files.setLastModifiedTime(file("beta.md"), old);
        select(robot, "Alpha");
        select(robot, "Beta");
        robot.sleep(WAIT_MS);
        assertThat(Files.getLastModifiedTime(file("alpha.md"))).isEqualTo(old);
        assertThat(Files.getLastModifiedTime(file("beta.md"))).isEqualTo(old);
        assertThat(read("beta.md")).contains("geaendert: '2026-02-01T00:00:00Z'");
    }

    @Test
    void failedSaveWarnsKeepsTextAndAsksBeforeLeaving(FxRobot robot) throws IOException {
        // A regular file in place of the folder makes every write fail, on all platforms.
        Path folder = data.resolve("notizen");
        try (Stream<Path> files = Files.list(folder)) {
            for (Path f : files.toList()) {
                Files.delete(f);
            }
        }
        Files.delete(folder);
        Files.writeString(folder, "blockiert");

        robot.clickOn(editor(robot)).write(" mehr");
        robot.sleep(WAIT_MS);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(warnings).hasSize(1);
        assertThat(editor(robot).getMarkdown()).isEqualTo("Text B mehr");

        confirmAnswer = false;
        select(robot, "Alpha");
        assertThat(questions).hasSize(1);
        assertThat(editor(robot).getMarkdown()).isEqualTo("Text B mehr");
        assertThat(title(robot).getText()).isEqualTo("Beta");
        assertThat(selectedTitle(robot))
                .isEqualTo("Beta");

        confirmAnswer = true;
        select(robot, "Alpha");
        assertThat(editor(robot).getMarkdown()).isEqualTo("Text A");
    }
}
