package de.florianzeidler.workaholic.ui;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.domain.Note;
import de.florianzeidler.workaholic.storage.NoteRepository;
import de.florianzeidler.workaholic.storage.WordLists;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Instant;
import javafx.scene.Scene;
import javafx.scene.control.ListView;
import javafx.scene.input.KeyCode;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

/** The completion in the main window: own words from the notes, also after saving, and the shipped list. */
@ExtendWith(ApplicationExtension.class)
class WordCompletionWindowUiIT {

    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");

    @Start
    void start(Stage stage) throws IOException {
        WordLists.german().join();
        NoteRepository repo = new NoteRepository(Files.createTempDirectory("workaholic-words"));
        repo.save(Note.create(T0).withContent("Alpha", "Hirschkäfer Hirschkäfer", T0));
        stage.setScene(new Scene(new MainWindow(repo, UserPrompts.dialogs()), 800, 500));
        stage.show();
    }

    @SuppressWarnings("unchecked")
    private ListView<String> list(FxRobot robot) {
        return (ListView<String>) robot.lookup("#wordSuggestions").tryQuery().orElse(null);
    }

    @Test
    void ownWordsFromLoadingAndFromSavingAndShippedList(FxRobot robot) {
        MarkdownEditor editor = robot.lookup("#text").queryAs(MarkdownEditor.class);
        robot.clickOn(editor).press(KeyCode.CONTROL).press(KeyCode.END).release(KeyCode.END).release(KeyCode.CONTROL);
        robot.write("\nhirsch");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(list(robot).getItems()).first().isEqualTo("Hirschkäfer");

        robot.press(KeyCode.ESCAPE).release(KeyCode.ESCAPE);
        robot.write(" Wasserfall Wasserfall ");
        robot.sleep(1600);
        WaitForAsyncUtils.waitForFxEvents();
        robot.write("wasserf");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(list(robot).getItems()).contains("Wasserfall");

        robot.press(KeyCode.ESCAPE).release(KeyCode.ESCAPE);
        robot.write(" Schreibti");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(list(robot).getItems()).contains("Schreibtisch");
    }
}
