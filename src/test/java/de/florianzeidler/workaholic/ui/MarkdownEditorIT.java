package de.florianzeidler.workaholic.ui;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.domain.Note;
import de.florianzeidler.workaholic.storage.NoteRepository;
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

    private static final String CONTENT = """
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
    Path data;

    private MarkdownEditor editor;
    private NoteRepository repo;

    @Start
    void start(Stage stage) {
        editor = new MarkdownEditor();
        stage.setScene(new Scene(editor, 600, 400));
        stage.show();
    }

    private Path store(String content) {
        Instant t = Instant.parse("2026-01-01T00:00:00Z");
        repo = new NoteRepository(data);
        repo.save(Note.create(t).withContent("Test", content, t));
        return data.resolve("notizen").resolve("test.md");
    }

    private Note load() {
        return new NoteRepository(data).load().get(0);
    }

    @Test
    void loadAndSaveWithoutChangeIsByteIdentical(FxRobot robot) throws IOException {
        Path file = store(CONTENT);
        byte[] before = Files.readAllBytes(file);
        Note n = load();
        repo = new NoteRepository(data); // wie die App: ein Repository für Laden und Speichern
        repo.load();

        robot.interact(() -> editor.setMarkdown(n.content()));
        WaitForAsyncUtils.waitForFxEvents();
        // Schreibmarke durch alle Zeilen wandern lassen: Anzeige wechselt, Inhalt nicht
        int lines = n.content().split("\n", -1).length;
        for (int i = 0; i < lines; i++) {
            int z = i;
            robot.interact(() -> editor.moveTo(z, 0));
            WaitForAsyncUtils.waitForFxEvents();
        }
        assertThat(editor.getMarkdown()).isEqualTo(n.content());

        repo.save(n.withContent(n.title(), editor.getMarkdown(), n.modified()));
        assertThat(Files.readAllBytes(file)).isEqualTo(before);
    }

    @Test
    void checkboxClickChangesExactlyOneCharacterInFile(FxRobot robot) throws IOException {
        Path file = store(CONTENT);
        String before = Files.readString(file);
        Note n = load();
        repo = new NoteRepository(data); // wie die App: ein Repository für Laden und Speichern
        repo.load();
        robot.interact(() -> editor.setMarkdown(n.content()));
        WaitForAsyncUtils.waitForFxEvents();
        robot.interact(() -> editor.moveTo(0, 0));
        WaitForAsyncUtils.waitForFxEvents();

        robot.clickOn("☐ ");
        repo.save(n.withContent(n.title(), editor.getMarkdown(), n.modified()));

        String after = Files.readString(file);
        assertThat(after).hasSameSizeAs(before);
        int differences = 0;
        for (int i = 0; i < before.length(); i++) {
            if (before.charAt(i) != after.charAt(i)) {
                differences++;
                assertThat(before.charAt(i)).isEqualTo(' ');
                assertThat(after.charAt(i)).isEqualTo('x');
            }
        }
        assertThat(differences).isEqualTo(1);
        assertThat(after).contains("- [x] offen");
    }

    @Test
    void editingInCaretLineChangesOnlyThatText(FxRobot robot) {
        robot.interact(() -> editor.setMarkdown(CONTENT));
        WaitForAsyncUtils.waitForFxEvents();
        robot.interact(() -> editor.insertText(2, "X"));
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.getMarkdown()).isEqualTo(CONTENT.substring(0, 2) + "X" + CONTENT.substring(2));
    }
}
