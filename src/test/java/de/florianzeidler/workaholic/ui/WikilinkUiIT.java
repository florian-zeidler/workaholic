package de.florianzeidler.workaholic.ui;

import static org.assertj.core.api.Assertions.assertThat;

import de.florianzeidler.workaholic.domain.Notiz;
import de.florianzeidler.workaholic.storage.NotizRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import javafx.scene.Scene;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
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

    private Path daten;
    private final List<String> fragen = new ArrayList<>();
    private final List<String> warnungen = new ArrayList<>();

    private void anlegen(NotizRepository repo, String titel, String inhalt, Instant zeit) {
        repo.speichern(Notiz.neu(zeit).mitInhalt(titel, inhalt, zeit));
    }

    @Start
    void start(Stage stage) throws IOException {
        daten = Files.createTempDirectory("workaholic-ui");
        NotizRepository repo = new NotizRepository(daten);
        anlegen(repo, "Ziel", "Zielinhalt", T0);
        anlegen(repo, "Start", "Erste Zeile\nGehe zu [[Ziel|dorthin]] oder [[Neues Thema]].", T1);
        Rueckfragen ja = new Rueckfragen() {
            @Override
            public boolean bestaetigen(String frage) {
                fragen.add(frage);
                return true;
            }

            @Override
            public void warnen(String text) {
                warnungen.add(text);
            }
        };
        stage.setScene(new Scene(new Hauptfenster(repo, ja), 800, 500));
        stage.show();
    }

    private static String titel(FxRobot robot) {
        return robot.lookup("#titel").queryAs(TextField.class).getText();
    }

    @Test
    void linkImEditorOeffnetZielnotiz(FxRobot robot) {
        assertThat(titel(robot)).isEqualTo("Start");
        robot.clickOn("dorthin");
        assertThat(titel(robot)).isEqualTo("Ziel");
        assertThat(robot.lookup("#text").queryAs(MarkdownEditor.class).getMarkdown()).isEqualTo("Zielinhalt");
    }

    @Test
    void linkOhneZielLegtNeueNotizAnUndOeffnetSie(FxRobot robot) {
        robot.clickOn(".wikilink-fehlt");
        assertThat(titel(robot)).isEqualTo("Neues Thema");
        assertThat(daten.resolve("notizen").resolve("neues-thema.md")).isRegularFile();
        assertThat(robot.lookup("#liste").queryListView().getItems()).hasSize(3);
    }

    @Test
    void umbenennenPasstLinkNachBestaetigungAn(FxRobot robot) throws IOException {
        ListView<Notiz> liste = robot.lookup("#liste").queryListView();
        Notiz ziel = liste.getItems().stream().filter(n -> n.titel().equals("Ziel")).findFirst().orElseThrow();
        robot.interact(() -> liste.getSelectionModel().select(ziel));
        robot.interact(() -> robot.lookup("#titel").queryAs(TextField.class).setText("Umbenannt"));
        robot.clickOn("#speichern");

        assertThat(fragen).containsExactly("1 Links in 1 Notizen anpassen?");
        String start = Files.readString(daten.resolve("notizen").resolve("start.md"));
        assertThat(start).endsWith("Erste Zeile\nGehe zu [[Umbenannt|dorthin]] oder [[Neues Thema]].");

        robot.interact(() -> liste.getSelectionModel().select(liste.getItems().stream()
                .filter(n -> n.titel().equals("Start")).findFirst().orElseThrow()));
        robot.clickOn("dorthin");
        assertThat(titel(robot)).isEqualTo("Umbenannt");
    }

    @Test
    void doppelterTitelWarnt(FxRobot robot) {
        robot.interact(() -> robot.lookup("#titel").queryAs(TextField.class).setText("Ziel"));
        robot.clickOn("#speichern");
        assertThat(warnungen).hasSize(1);
    }

    private void waehlen(FxRobot robot, String titel) {
        ListView<Notiz> liste = robot.lookup("#liste").queryListView();
        robot.interact(() -> liste.getSelectionModel().select(liste.getItems().stream()
                .filter(n -> n.titel().equals(titel)).findFirst().orElseThrow()));
    }

    @Test
    void rueckverweiseZeigenVerweisendeNotizUndKlickOeffnetSie(FxRobot robot) {
        waehlen(robot, "Ziel");
        assertThat(robot.lookup("#rueckverweiseTitel").queryLabeled().getText()).isEqualTo("Rückverweise (1)");
        assertThat(robot.lookup("#rueckverweise").queryListView().getItems()).hasSize(1);
        robot.clickOn("Gehe zu [[Ziel|dorthin]] oder [[Neues Thema]].");
        assertThat(titel(robot)).isEqualTo("Start");
    }

    @Test
    void linkEntfernenUndSpeichernLaesstEintragVerschwinden(FxRobot robot) {
        waehlen(robot, "Start");
        robot.interact(() -> robot.lookup("#text").queryAs(MarkdownEditor.class).setMarkdown("ohne Links"));
        robot.clickOn("#speichern");
        waehlen(robot, "Ziel");
        assertThat(robot.lookup("#rueckverweiseTitel").queryLabeled().getText()).isEqualTo("Rückverweise (0)");
        assertThat(robot.lookup("#rueckverweise").queryListView().getItems()).isEmpty();
    }
}
