package de.florianzeidler.workaholic.ui;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.domain.Note;
import de.florianzeidler.workaholic.domain.WordList;
import de.florianzeidler.workaholic.domain.WordSuggester;
import java.time.Instant;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

@ExtendWith(ApplicationExtension.class)
class WordCompletionUiIT {

    private static final Instant T = Instant.parse("2026-01-01T00:00:00Z");

    private MarkdownEditor editor;
    private TextField title;
    private TextField other;
    private int actions;

    @Start
    void start(Stage stage) {
        WordSuggester suggester = new WordSuggester();
        suggester.setList(WordList.of(List.of("Hausaufgabe", "Haushalt", "Hausmeister", "Gartenarbeit")));
        suggester.own().update(Note.create(T).withContent("Zebrastreifen", "Zebrastreifen", T));
        editor = new MarkdownEditor();
        editor.setId("editor");
        editor.setSuggestionSource(() -> List.of(Note.create(T).withContent("Alpha", "", T)));
        editor.setWordSuggester(suggester);
        title = new TextField();
        title.setId("title");
        title.setOnAction(e -> actions++);
        WordCompletionPopup.install(title, suggester);
        other = new TextField();
        other.setId("other");
        stage.setScene(new Scene(new VBox(title, editor, other), 600, 400));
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

    private void focusTitle(FxRobot robot) {
        robot.interact(() -> {
            title.clear();
            title.requestFocus();
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    @SuppressWarnings("unchecked")
    private ListView<String> list(FxRobot robot) {
        return (ListView<String>) robot.lookup("#wordSuggestions").tryQuery().orElse(null);
    }

    private boolean visible(FxRobot robot) {
        ListView<String> l = list(robot);
        return l != null && l.getScene() != null && l.getScene().getWindow().isShowing();
    }

    // ---------------------------------------------------------------- editor

    @Test
    void editorShowsListAfterThreeLettersAndTabAccepts(FxRobot robot) {
        load(robot, "Das ");
        type(robot, "ha");
        assertThat(visible(robot)).isFalse();
        type(robot, "u");
        assertThat(visible(robot)).isTrue();
        assertThat(list(robot).getItems()).containsExactly("Hausaufgabe", "Haushalt", "Hausmeister");
        key(robot, KeyCode.TAB);
        assertThat(editor.getMarkdown()).isEqualTo("Das Hausaufgabe");
        assertThat(visible(robot)).isFalse();
    }

    @Test
    void editorOwnWordComesFirst(FxRobot robot) {
        load(robot, "");
        type(robot, "zebr");
        assertThat(list(robot).getItems()).containsExactly("Zebrastreifen");
        key(robot, KeyCode.TAB);
        assertThat(editor.getMarkdown()).isEqualTo("Zebrastreifen");
    }

    @Test
    void editorEnterWithoutChoiceInsertsNewLine(FxRobot robot) {
        load(robot, "");
        type(robot, "hau");
        assertThat(visible(robot)).isTrue();
        key(robot, KeyCode.ENTER);
        assertThat(editor.getMarkdown()).isEqualTo("hau\n");
        assertThat(visible(robot)).isFalse();
    }

    @Test
    void editorArrowAndEnterAccept(FxRobot robot) {
        load(robot, "");
        type(robot, "Hau");
        key(robot, KeyCode.DOWN);
        key(robot, KeyCode.ENTER);
        assertThat(editor.getMarkdown()).isEqualTo("Haushalt");
        assertThat(editor.getCaretPosition()).isEqualTo(8);
    }

    @Test
    void editorEscapeStaysForTheWord(FxRobot robot) {
        load(robot, "");
        type(robot, "hau");
        key(robot, KeyCode.ESCAPE);
        assertThat(visible(robot)).isFalse();
        assertThat(editor.getMarkdown()).isEqualTo("hau");
        type(robot, "s");
        assertThat(visible(robot)).isFalse();
        type(robot, " ga");
        assertThat(visible(robot)).isFalse();
        type(robot, "r");
        assertThat(visible(robot)).isTrue();
    }

    @Test
    void editorMouseClickAccepts(FxRobot robot) {
        load(robot, "");
        type(robot, "hau");
        Node cell = robot.lookup("#wordSuggestions .list-cell").queryAll().stream()
                .filter(n -> n instanceof javafx.scene.control.ListCell<?> c && "Haushalt".equals(c.getText()))
                .findFirst().orElseThrow();
        robot.clickOn(cell);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.getMarkdown()).isEqualTo("Haushalt");
        assertThat(visible(robot)).isFalse();
    }

    @Test
    void editorFocusLossClosesList(FxRobot robot) {
        load(robot, "");
        type(robot, "hau");
        assertThat(visible(robot)).isTrue();
        robot.interact(() -> other.requestFocus());
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(visible(robot)).isFalse();
    }

    @Test
    void editorUndoRestoresWhatWasTyped(FxRobot robot) {
        load(robot, "");
        type(robot, "Das hau");
        key(robot, KeyCode.TAB);
        assertThat(editor.getMarkdown()).isEqualTo("Das Hausaufgabe");
        boolean mac = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("mac");
        KeyCode modifier = mac ? KeyCode.COMMAND : KeyCode.CONTROL;
        robot.press(modifier, KeyCode.Z).release(KeyCode.Z, modifier);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.getMarkdown()).isEqualTo("Das hau");
    }

    @Test
    void editorLoadingMovingAndPastingDoNotOpenList(FxRobot robot) {
        load(robot, "Hausaufgabe hau");
        assertThat(visible(robot)).isFalse();
        robot.interact(() -> editor.moveTo(0, 3));
        robot.interact(() -> editor.moveTo(0, 15));
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(visible(robot)).isFalse();
        robot.interact(() -> editor.insertText(15, "s"));
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(visible(robot)).isFalse();
    }

    @Test
    void editorNoListInCodeBlockInlineCodeAndAddress(FxRobot robot) {
        load(robot, "```\n");
        type(robot, "hau");
        assertThat(visible(robot)).isFalse();
        load(robot, "");
        type(robot, "`hau");
        assertThat(visible(robot)).isTrue();
        type(robot, "`");
        load(robot, "Siehe https://beispiel.org/");
        type(robot, "hau");
        assertThat(visible(robot)).isFalse();
    }

    @Test
    void editorBracketsShowOnlyTitles(FxRobot robot) {
        load(robot, "");
        type(robot, "[[hau");
        assertThat(visible(robot)).isFalse();
        ListView<?> links = (ListView<?>) robot.lookup("#linkSuggestions").tryQuery().orElse(null);
        assertThat(links).isNotNull();
        assertThat(links.getScene().getWindow().isShowing()).isTrue();
    }

    // ---------------------------------------------------------------- title field

    @Test
    void titleTabAccepts(FxRobot robot) {
        focusTitle(robot);
        type(robot, "gart");
        assertThat(visible(robot)).isTrue();
        key(robot, KeyCode.TAB);
        assertThat(title.getText()).isEqualTo("Gartenarbeit");
        assertThat(title.isFocused()).isTrue();
        assertThat(visible(robot)).isFalse();
    }

    @Test
    void titleEnterWithoutChoiceCommits(FxRobot robot) {
        focusTitle(robot);
        type(robot, "hau");
        key(robot, KeyCode.ENTER);
        assertThat(title.getText()).isEqualTo("hau");
        assertThat(actions).isEqualTo(1);
        assertThat(visible(robot)).isFalse();
    }

    @Test
    void titleArrowAndEnterAcceptWithoutCommitting(FxRobot robot) {
        focusTitle(robot);
        type(robot, "hau");
        key(robot, KeyCode.DOWN);
        key(robot, KeyCode.ENTER);
        assertThat(title.getText()).isEqualTo("Haushalt");
        assertThat(actions).isZero();
        assertThat(title.isFocused()).isTrue();
    }

    @Test
    void titleEscapeStaysForTheWord(FxRobot robot) {
        focusTitle(robot);
        type(robot, "hau");
        key(robot, KeyCode.ESCAPE);
        assertThat(visible(robot)).isFalse();
        assertThat(title.getText()).isEqualTo("hau");
        type(robot, "s");
        assertThat(visible(robot)).isFalse();
    }

    @Test
    void titleMouseClickAccepts(FxRobot robot) {
        focusTitle(robot);
        type(robot, "hau");
        Node cell = robot.lookup("#wordSuggestions .list-cell").queryAll().stream()
                .filter(n -> n instanceof javafx.scene.control.ListCell<?> c && "Haushalt".equals(c.getText()))
                .findFirst().orElseThrow();
        robot.clickOn(cell);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(title.getText()).isEqualTo("Haushalt");
        assertThat(visible(robot)).isFalse();
    }

    @Test
    void titleFocusLossClosesListAndTabWithoutListMovesFocus(FxRobot robot) {
        focusTitle(robot);
        type(robot, "hau");
        robot.interact(() -> other.requestFocus());
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(visible(robot)).isFalse();

        focusTitle(robot);
        type(robot, "ha");
        assertThat(visible(robot)).isFalse();
        key(robot, KeyCode.TAB);
        assertThat(title.isFocused()).isFalse();
    }
}
