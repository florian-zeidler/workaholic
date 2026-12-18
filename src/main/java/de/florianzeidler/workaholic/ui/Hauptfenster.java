package de.florianzeidler.workaholic.ui;

import de.florianzeidler.workaholic.domain.Notiz;
import de.florianzeidler.workaholic.storage.NotizRepository;
import java.time.Instant;
import java.util.Comparator;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Links die Notizliste, rechts Titel und Text der gewählten Notiz. */
public final class Hauptfenster extends BorderPane {

    private final NotizRepository repository;
    private final ObservableList<Notiz> notizen = FXCollections.observableArrayList();
    private final ListView<Notiz> liste = new ListView<>(notizen);
    private final TextField titel = new TextField();
    private final TextArea text = new TextArea();
    private Notiz aktuell;
    private boolean fuellt;

    public Hauptfenster(NotizRepository repository) {
        this.repository = repository;

        liste.setId("liste");
        liste.setPrefWidth(240);
        liste.setCellFactory(v -> new ListCell<>() {
            @Override
            protected void updateItem(Notiz n, boolean leer) {
                super.updateItem(n, leer);
                setText(leer || n == null ? null : n.titel().isBlank() ? "(ohne Titel)" : n.titel());
            }
        });
        liste.getSelectionModel().selectedItemProperty().addListener((o, alt, neu) -> {
            if (!fuellt && neu != null) {
                anzeigen(neu);
            }
        });

        titel.setId("titel");
        titel.setPromptText("Titel");
        text.setId("text");
        text.setPromptText("Text (Markdown)");
        VBox.setVgrow(text, Priority.ALWAYS);

        Button neu = new Button("Neue Notiz");
        neu.setId("neueNotiz");
        neu.setOnAction(e -> neueNotiz());
        Button speichern = new Button("Speichern");
        speichern.setId("speichern");
        speichern.setOnAction(e -> speichern());

        VBox links = new VBox(8, neu, liste);
        links.setPadding(new Insets(8));
        VBox.setVgrow(liste, Priority.ALWAYS);
        VBox rechts = new VBox(8, titel, text, new HBox(8, speichern));
        rechts.setPadding(new Insets(8));
        setLeft(links);
        setCenter(rechts);

        notizen.setAll(repository.laden());
        if (notizen.isEmpty()) {
            sperren(true);
        } else {
            liste.getSelectionModel().selectFirst();
        }
    }

    private void sperren(boolean ja) {
        titel.setDisable(ja);
        text.setDisable(ja);
    }

    private void anzeigen(Notiz n) {
        aktuell = n;
        sperren(false);
        titel.setText(n.titel());
        text.setText(n.inhalt());
    }

    private void neueNotiz() {
        Notiz n = Notiz.neu(Instant.now());
        // Erst beim Speichern wird eine Datei angelegt.
        fuellt = true;
        notizen.add(0, n);
        liste.getSelectionModel().select(n);
        fuellt = false;
        anzeigen(n);
        titel.requestFocus();
    }

    private void speichern() {
        if (aktuell == null) {
            return;
        }
        Notiz n = aktuell.mitInhalt(titel.getText(), text.getText(), Instant.now());
        repository.speichern(n);
        fuellt = true;
        int idx = notizen.indexOf(aktuell);
        if (idx >= 0) {
            notizen.remove(idx);
        }
        notizen.add(n);
        FXCollections.sort(notizen, Comparator.comparing(Notiz::geaendert).reversed());
        liste.getSelectionModel().select(n);
        fuellt = false;
        aktuell = n;
    }
}
