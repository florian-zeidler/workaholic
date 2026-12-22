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
    private final List<String> geklickteLinks = new ArrayList<>();

    @Start
    void start(Stage stage) {
        editor = new MarkdownEditor();
        editor.setId("editor");
        editor.setLinkHandler(geklickteLinks::add);
        stage.setScene(new Scene(editor, 600, 400));
        stage.show();
    }

    private void laden(FxRobot robot, String text) {
        robot.interact(() -> editor.setMarkdown(text));
        WaitForAsyncUtils.waitForFxEvents();
    }

    private void caretIn(FxRobot robot, int zeile, int spalte) {
        robot.interact(() -> {
            editor.requestFocus();
            editor.moveTo(zeile, spalte);
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    @Test
    void ueberschriftIstNurInDerCursorzeileRoh(FxRobot robot) {
        laden(robot, "# Titel\nText");
        assertThat(editor.anzeigeText(0)).isEqualTo("# Titel");
        caretIn(robot, 1, 2);
        assertThat(editor.anzeigeText(0)).isEqualTo("Titel");
        assertThat(editor.anzeigeText(1)).isEqualTo("Text");
        caretIn(robot, 0, 0);
        assertThat(editor.anzeigeText(0)).isEqualTo("# Titel");
    }

    @Test
    void pfeiltastenMachenDieZeileRohUndBehaltenDieStelle(FxRobot robot) {
        laden(robot, "x\n**fett** a");
        robot.clickOn(editor);
        caretIn(robot, 0, 1);
        robot.press(KeyCode.DOWN).release(KeyCode.DOWN);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.anzeigeText(1)).isEqualTo("**fett** a");
        assertThat(editor.istRoh(0)).isFalse();
    }

    @Test
    void auswahlUeberMehrereZeilenMachtAlleRoh(FxRobot robot) {
        laden(robot, "# a\n**b**\n_c_\nd");
        robot.interact(() -> editor.selectRange(editor.position(1, 0).toOffset(), editor.position(2, 2).toOffset()));
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.anzeigeText(1)).isEqualTo("**b**");
        assertThat(editor.anzeigeText(2)).isEqualTo("_c_");
        assertThat(editor.anzeigeText(0)).isEqualTo("a");
        assertThat(editor.anzeigeText(3)).isEqualTo("d");
    }

    @Test
    void codeBlockIstGanzRohSolangeDieSchreibmarkeDarinSteht(FxRobot robot) {
        laden(robot, "x\n```\n# a\n**b**\n```\ny");
        caretIn(robot, 3, 1);
        for (int i = 1; i <= 4; i++) {
            assertThat(editor.istRoh(i)).isTrue();
        }
        assertThat(editor.anzeigeText(1)).isEqualTo("```");
        assertThat(editor.anzeigeText(3)).isEqualTo("**b**");
        caretIn(robot, 5, 0);
        assertThat(editor.anzeigeText(1)).isEmpty();
        assertThat(editor.anzeigeText(2)).isEqualTo("# a");
        assertThat(editor.anzeigeText(3)).isEqualTo("**b**");
        assertThat(editor.getMarkdown()).isEqualTo("x\n```\n# a\n**b**\n```\ny");
    }

    @Test
    void klickAufWikilinkOeffnetZielUndLaesstDieZeileFormatiert(FxRobot robot) {
        laden(robot, "Anfang\nGehe zu [[Ziel|dorthin]] jetzt");
        assertThat(editor.anzeigeText(1)).isEqualTo("Gehe zu dorthin jetzt");
        robot.clickOn("dorthin");
        assertThat(geklickteLinks).containsExactly("Ziel");
        assertThat(editor.istRoh(1)).isFalse();
    }

    @Test
    void klickNebenDenLinkMachtDieZeileRoh(FxRobot robot) {
        laden(robot, "Anfang\nGehe zu [[Ziel|dorthin]] jetzt");
        robot.clickOn("Gehe zu ");
        assertThat(geklickteLinks).isEmpty();
        assertThat(editor.anzeigeText(1)).isEqualTo("Gehe zu [[Ziel|dorthin]] jetzt");
    }

    @Test
    void klickAufCheckboxSchaltetUm(FxRobot robot) {
        laden(robot, "Anfang\n- [ ] Aufgabe");
        assertThat(editor.anzeigeText(1)).isEqualTo("☐ Aufgabe");
        robot.clickOn("☐ ");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.getMarkdown()).isEqualTo("Anfang\n- [x] Aufgabe");
        assertThat(editor.anzeigeText(1)).isEqualTo("☑ Aufgabe");
        robot.sleep(600); // sonst zählt der zweite Klick als Doppelklick
        robot.clickOn("☑ ");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.getMarkdown()).isEqualTo("Anfang\n- [ ] Aufgabe");
    }

    @Test
    void tippenAendertNurDenModelltext(FxRobot robot) {
        laden(robot, "# a\nb");
        caretIn(robot, 0, 0);
        caretIn(robot, 0, 3);
        robot.write("xy");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.getMarkdown()).isEqualTo("# axy\nb");
    }

    @Test
    void zeilenumbruchUndRueckschrittMitFormatierterNachbarzeile(FxRobot robot) {
        laden(robot, "**a**\n**b**\n**c**");
        caretIn(robot, 1, 0);
        robot.press(KeyCode.HOME).release(KeyCode.HOME);
        WaitForAsyncUtils.waitForFxEvents();
        // Rückschritt am Zeilenanfang verbindet mit der (formatierten) Vorzeile
        robot.press(KeyCode.BACK_SPACE).release(KeyCode.BACK_SPACE);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.getMarkdown()).isEqualTo("**a****b**\n**c**");
        // Entf am Zeilenende verbindet mit der formatierten Folgezeile
        caretIn(robot, 0, 0);
        robot.press(KeyCode.END).release(KeyCode.END);
        WaitForAsyncUtils.waitForFxEvents();
        robot.press(KeyCode.DELETE).release(KeyCode.DELETE);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.getMarkdown()).isEqualTo("**a****b****c**");
    }

    @Test
    void enterTeiltDieZeile(FxRobot robot) {
        laden(robot, "ab");
        caretIn(robot, 0, 1);
        robot.press(KeyCode.ENTER).release(KeyCode.ENTER);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(editor.getMarkdown()).isEqualTo("a\nb");
    }

    @Test
    void rueckgaengigStelltDenTextWiederHer(FxRobot robot) {
        laden(robot, "# a\nb");
        caretIn(robot, 1, 1);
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
    void zweitausendZeilenBleibenFluessig(FxRobot robot) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 2000; i++) {
            sb.append(i % 5 == 0 ? "# Überschrift " : "Zeile **fett** und [[Link " + i + "]] ").append(i).append('\n');
        }
        long t0 = System.nanoTime();
        laden(robot, sb.toString());
        long laden = (System.nanoTime() - t0) / 1_000_000;
        caretIn(robot, 1000, 0);
        long[] fx = new long[50];
        long[] gesamt = new long[50];
        long[] leer = new long[50];
        for (int i = 0; i < 50; i++) {
            long t = System.nanoTime();
            robot.interact(() -> { });
            WaitForAsyncUtils.waitForFxEvents();
            leer[i] = (System.nanoTime() - t) / 1_000_000;
        }
        for (int i = 0; i < 50; i++) {
            long t = System.nanoTime();
            int k = i;
            robot.interact(() -> {
                long t1 = System.nanoTime();
                editor.insertText(editor.getCaretPosition(), "x");
                editor.abgleichen();
                fx[k] = (System.nanoTime() - t1) / 1_000_000;
            });
            WaitForAsyncUtils.waitForFxEvents();
            gesamt[i] = (System.nanoTime() - t) / 1_000_000;
        }
        java.util.Arrays.sort(fx);
        java.util.Arrays.sort(gesamt);
        java.util.Arrays.sort(leer);
        System.out.println("Laden 2000 Zeilen: " + laden + " ms; pro Taste (Median): Modell+Anzeige " + fx[25]
                + " ms, mit Layout/Puls " + gesamt[25] + " ms, Leerlauf-Grundwert " + leer[25] + " ms");
        assertThat(fx[25]).as("Median pro Taste (Modell und Stil) in ms").isLessThan(20);
        assertThat(gesamt[25] - leer[25]).as("Median pro Taste inkl. Layout, ohne Grundwert, in ms").isLessThan(50);
        assertThat(editor.getMarkdown().lines().skip(1000).findFirst().orElseThrow()).contains("x");
    }
}
