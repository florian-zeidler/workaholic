package de.florianzeidler.workaholic.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

@ExtendWith(ApplicationExtension.class)
class MarkdownEditorUiIT {

    private MarkdownEditor editor;
    private final List<String> clickedLinks = new ArrayList<>();

    @Start
    void start(Stage stage) {
        editor = new MarkdownEditor();
        editor.setId("editor");
        editor.setLinkHandler(clickedLinks::add);
        stage.setScene(new Scene(editor, 600, 400));
        stage.show();
    }

    private void load(FxRobot robot, String text) {
        robot.interact(() -> editor.setMarkdown(text));
        WaitForAsyncUtils.waitForFxEvents();
    }

    private void caretAt(FxRobot robot, int line, int column) {
        robot.interact(() -> {
            editor.requestFocus();
            editor.moveTo(line, column);
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    @Test
    void headingIsRawOnlyInCaretLine(FxRobot robot) {
        load(robot, "# Titel\nText");
        assertThat(editor.displayText(0)).isEqualTo("# Titel");
        caretAt(robot, 1, 2);
        assertThat(editor.displayText(0)).isEqualTo("Titel");
        assertThat(editor.displayText(1)).isEqualTo("Text");
        caretAt(robot, 0, 0);
        assertThat(editor.displayText(0)).isEqualTo("# Titel");
    }

    @Test
    void arrowKeysMakeLineRawAndKeepPosition(FxRobot robot) {
        load(robot, "x\n**fett** a");
        robot.clickOn(editor);
        caretAt(robot, 0, 1);
        robot.press(KeyCode.DOWN).release(KeyCode.DOWN);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.displayText(1)).isEqualTo("**fett** a");
        assertThat(editor.isRaw(0)).isFalse();
    }

    @Test
    void selectionAcrossLinesMakesAllRaw(FxRobot robot) {
        load(robot, "# a\n**b**\n_c_\nd");
        robot.interact(() -> editor.selectRange(editor.position(1, 0).toOffset(), editor.position(2, 2).toOffset()));
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.displayText(1)).isEqualTo("**b**");
        assertThat(editor.displayText(2)).isEqualTo("_c_");
        assertThat(editor.displayText(0)).isEqualTo("a");
        assertThat(editor.displayText(3)).isEqualTo("d");
    }

    @Test
    void codeBlockIsFullyRawWhileCaretIsInside(FxRobot robot) {
        load(robot, "x\n```\n# a\n**b**\n```\ny");
        caretAt(robot, 3, 1);
        for (int i = 1; i <= 4; i++) {
            assertThat(editor.isRaw(i)).isTrue();
        }
        assertThat(editor.displayText(1)).isEqualTo("```");
        assertThat(editor.displayText(3)).isEqualTo("**b**");
        caretAt(robot, 5, 0);
        assertThat(editor.displayText(1)).isEmpty();
        assertThat(editor.displayText(2)).isEqualTo("# a");
        assertThat(editor.displayText(3)).isEqualTo("**b**");
        assertThat(editor.getMarkdown()).isEqualTo("x\n```\n# a\n**b**\n```\ny");
    }

    @Test
    void clickOnWikilinkOpensTargetAndKeepsLineFormatted(FxRobot robot) {
        load(robot, "Anfang\nGehe zu [[Ziel|dorthin]] jetzt");
        assertThat(editor.displayText(1)).isEqualTo("Gehe zu dorthin jetzt");
        robot.clickOn("dorthin");
        assertThat(clickedLinks).containsExactly("Ziel");
        assertThat(editor.isRaw(1)).isFalse();
    }

    @Test
    void clickBesideLinkMakesLineRaw(FxRobot robot) {
        load(robot, "Anfang\nGehe zu [[Ziel|dorthin]] jetzt");
        robot.clickOn("Gehe zu ");
        assertThat(clickedLinks).isEmpty();
        assertThat(editor.displayText(1)).isEqualTo("Gehe zu [[Ziel|dorthin]] jetzt");
    }

    @Test
    void clickOnCheckboxToggles(FxRobot robot) {
        load(robot, "Anfang\n- [ ] Aufgabe");
        assertThat(editor.displayText(1)).isEqualTo("☐ Aufgabe");
        robot.clickOn("☐ ");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.getMarkdown()).isEqualTo("Anfang\n- [x] Aufgabe");
        assertThat(editor.displayText(1)).isEqualTo("☑ Aufgabe");
        robot.sleep(600); // otherwise the second click counts as a double click
        robot.clickOn("☑ ");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.getMarkdown()).isEqualTo("Anfang\n- [ ] Aufgabe");
    }

    @Test
    void typingChangesOnlyTheModelText(FxRobot robot) {
        load(robot, "# a\nb");
        caretAt(robot, 0, 0);
        caretAt(robot, 0, 3);
        robot.write("xy");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.getMarkdown()).isEqualTo("# axy\nb");
    }

    @Test
    void newlineAndBackspaceWithFormattedNeighborLine(FxRobot robot) {
        load(robot, "**a**\n**b**\n**c**");
        caretAt(robot, 1, 0);
        robot.press(KeyCode.HOME).release(KeyCode.HOME);
        WaitForAsyncUtils.waitForFxEvents();
        // Backspace at the start of a line joins with the (formatted) previous line
        robot.press(KeyCode.BACK_SPACE).release(KeyCode.BACK_SPACE);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.getMarkdown()).isEqualTo("**a****b**\n**c**");
        // Delete at the end of a line joins with the formatted next line
        caretAt(robot, 0, 0);
        robot.press(KeyCode.END).release(KeyCode.END);
        WaitForAsyncUtils.waitForFxEvents();
        robot.press(KeyCode.DELETE).release(KeyCode.DELETE);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.getMarkdown()).isEqualTo("**a****b****c**");
    }

    @Test
    void enterSplitsTheLine(FxRobot robot) {
        load(robot, "ab");
        caretAt(robot, 0, 1);
        robot.press(KeyCode.ENTER).release(KeyCode.ENTER);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.getMarkdown()).isEqualTo("a\nb");
    }

    @Test
    void undoRestoresTheText(FxRobot robot) {
        load(robot, "# a\nb");
        caretAt(robot, 1, 1);
        robot.write("zz");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.getMarkdown()).isEqualTo("# a\nbzz");
        boolean mac = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("mac");
        KeyCode modifier = mac ? KeyCode.COMMAND : KeyCode.CONTROL;
        robot.press(modifier, KeyCode.Z).release(KeyCode.Z, modifier);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.getMarkdown()).isEqualTo("# a\nb");
    }

    @Test
    void twoThousandLinesStayFluent(FxRobot robot) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 2000; i++) {
            sb.append(i % 5 == 0 ? "# Überschrift " : "Zeile **fett** und [[Link " + i + "]] ").append(i).append('\n');
        }
        long t0 = System.nanoTime();
        load(robot, sb.toString());
        long load = (System.nanoTime() - t0) / 1_000_000;
        caretAt(robot, 1000, 0);
        long[] fx = new long[50];
        long[] total = new long[50];
        long[] empty = new long[50];
        for (int i = 0; i < 50; i++) {
            long t = System.nanoTime();
            robot.interact(() -> { });
            WaitForAsyncUtils.waitForFxEvents();
            empty[i] = (System.nanoTime() - t) / 1_000_000;
        }
        for (int i = 0; i < 50; i++) {
            long t = System.nanoTime();
            int k = i;
            robot.interact(() -> {
                long t1 = System.nanoTime();
                editor.insertText(editor.getCaretPosition(), "x");
                editor.reconcile();
                fx[k] = (System.nanoTime() - t1) / 1_000_000;
            });
            WaitForAsyncUtils.waitForFxEvents();
            total[i] = (System.nanoTime() - t) / 1_000_000;
        }
        java.util.Arrays.sort(fx);
        java.util.Arrays.sort(total);
        java.util.Arrays.sort(empty);
        System.out.println("Laden 2000 Zeilen: " + load + " ms; pro Taste (Median): Modell+Anzeige " + fx[25]
                + " ms, mit Layout/Puls " + total[25] + " ms, Leerlauf-Grundwert " + empty[25] + " ms");
        assertThat(fx[25]).as("Median pro Taste (Modell und Stil) in ms").isLessThan(20);
        assertThat(total[25] - empty[25]).as("Median pro Taste inkl. Layout, ohne Grundwert, in ms").isLessThan(50);
        assertThat(editor.getMarkdown().lines().skip(1000).findFirst().orElseThrow()).contains("x");
    }
}
