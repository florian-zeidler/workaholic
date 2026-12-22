package de.florianzeidler.workaholic.ui;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.domain.Note;
import java.time.Instant;
import java.util.List;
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

@ExtendWith(ApplicationExtension.class)
class LinkSuggestionUiIT {

    private MarkdownEditor editor;

    private static Note note(String title, String time) {
        Instant t = Instant.parse(time);
        return Note.create(t).withContent(title, "", t);
    }

    @Start
    void start(Stage stage) {
        editor = new MarkdownEditor();
        editor.setId("editor");
        List<Note> notes = List.of(note("Alpha", "2026-01-01T00:00:00Z"),
                note("Beta", "2026-01-02T00:00:00Z"), note("Albatros", "2026-01-03T00:00:00Z"));
        editor.setSuggestionSource(() -> notes);
        stage.setScene(new Scene(editor, 600, 400));
        stage.show();
    }

    private void load(FxRobot robot, String text) {
        robot.interact(() -> {
            editor.setMarkdown(text);
            editor.requestFocus();
            editor.moveTo(editor.getLength());
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    private void type(FxRobot robot, String text) {
        robot.write(text);
        WaitForAsyncUtils.waitForFxEvents();
    }

    private void key(FxRobot robot, KeyCode code) {
        robot.press(code).release(code);
        WaitForAsyncUtils.waitForFxEvents();
    }

    @SuppressWarnings("unchecked")
    private ListView<Object> list(FxRobot robot) {
        return (ListView<Object>) robot.lookup("#linkSuggestions").tryQuery().orElse(null);
    }

    private boolean listVisible(FxRobot robot) {
        ListView<Object> l = list(robot);
        return l != null && l.getScene() != null && l.getScene().getWindow().isShowing();
    }

    @Test
    void bracketsOpenListAndLettersFilter(FxRobot robot) {
        load(robot, "");
        robot.clickOn(editor);
        type(robot, "[[");
        assertThat(listVisible(robot)).isTrue();
        assertThat(list(robot).getItems()).hasSize(3);
        type(robot, "al");
        assertThat(list(robot).getItems()).hasSize(2);
    }

    @Test
    void arrowDownAndEnterInsertLink(FxRobot robot) {
        load(robot, "Text ");
        robot.clickOn(editor);
        robot.interact(() -> editor.moveTo(editor.getLength()));
        type(robot, "[[al");
        key(robot, KeyCode.DOWN);
        key(robot, KeyCode.ENTER);
        assertThat(editor.getMarkdown()).isEqualTo("Text [[Alpha]]");
        assertThat(editor.getCaretPosition()).isEqualTo("Text [[Alpha]]".length());
        assertThat(listVisible(robot)).isFalse();
        type(robot, "!");
        assertThat(editor.getMarkdown()).isEqualTo("Text [[Alpha]]!");
    }

    @Test
    void tabAcceptsAndExistingBracketsAreNotDoubled(FxRobot robot) {
        load(robot, "[[]]");
        robot.clickOn(editor);
        robot.interact(() -> editor.moveTo(0, 2));
        type(robot, "be");
        key(robot, KeyCode.TAB);
        assertThat(editor.getMarkdown()).isEqualTo("[[Beta]]");
    }

    @Test
    void escapeClosesListAndKeepsText(FxRobot robot) {
        load(robot, "");
        robot.clickOn(editor);
        type(robot, "[[al");
        key(robot, KeyCode.ESCAPE);
        assertThat(listVisible(robot)).isFalse();
        assertThat(editor.getMarkdown()).isEqualTo("[[al");
        type(robot, "b");
        assertThat(listVisible(robot)).isFalse();
    }

    @Test
    void noMatchOffersNewNoteAndWritesOnlyLink(FxRobot robot) {
        load(robot, "");
        robot.clickOn(editor);
        type(robot, "[[Zebra");
        assertThat(list(robot).getItems()).hasSize(1);
        key(robot, KeyCode.ENTER);
        assertThat(editor.getMarkdown()).isEqualTo("[[Zebra]]");
    }

    @Test
    void barClosesList(FxRobot robot) {
        load(robot, "");
        robot.clickOn(editor);
        type(robot, "[[al");
        assertThat(listVisible(robot)).isTrue();
        type(robot, "|");
        assertThat(listVisible(robot)).isFalse();
    }

    @Test
    void noListInCodeBlock(FxRobot robot) {
        load(robot, "```\n");
        robot.clickOn(editor);
        robot.interact(() -> editor.moveTo(editor.getLength()));
        type(robot, "[[al");
        assertThat(listVisible(robot)).isFalse();
    }

    @Test
    void noListInInlineCode(FxRobot robot) {
        load(robot, "`");
        robot.clickOn(editor);
        robot.interact(() -> editor.moveTo(editor.getLength()));
        type(robot, "[[al`");
        robot.interact(() -> editor.moveTo(0, 5));
        type(robot, "x");
        assertThat(listVisible(robot)).isFalse();
    }
}
