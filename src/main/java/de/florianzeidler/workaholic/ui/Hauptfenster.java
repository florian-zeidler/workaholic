package de.florianzeidler.workaholic.ui;

import de.florianzeidler.workaholic.domain.Aufloesung;
import de.florianzeidler.workaholic.domain.Notiz;
import de.florianzeidler.workaholic.domain.Umbenennung;
import de.florianzeidler.workaholic.storage.NotizRepository;
import java.time.Instant;
import java.util.Comparator;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Links die Notizliste, rechts Titel und Text der gewählten Notiz (Editor mit Live-Vorschau). */
public final class Hauptfenster extends BorderPane {

    private final NotizRepository repository;
    private final ObservableList<Notiz> notizen = FXCollections.observableArrayList();
    private final ListView<Notiz> liste = new ListView<>(notizen);
    private final TextField titel = new TextField();
    private final MarkdownEditor text = new MarkdownEditor();
    private final Label hinweis = new Label();
    private final Rueckfragen rueckfragen;
    private Notiz aktuell;
    private boolean fuellt;

    public Hauptfenster(NotizRepository repository) {
        this(repository, Rueckfragen.dialoge());
    }

    public Hauptfenster(NotizRepository repository, Rueckfragen rueckfragen) {
        this.repository = repository;
        this.rueckfragen = rueckfragen;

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
        text.setLinkHandler(this::linkOeffnen);
        text.setAufloeser(t -> Aufloesung.aufloesen(notizen, t));
        VBox.setVgrow(text, Priority.ALWAYS);

        Button neu = new Button("Neue Notiz");
        neu.setId("neueNotiz");
        neu.setOnAction(e -> neueNotiz());
        Button speichern = new Button("Speichern");
        speichern.setId("speichern");
        speichern.setOnAction(e -> {
            speichern();
            text.neuStilen();
        });

        VBox links = new VBox(8, neu, liste);
        links.setPadding(new Insets(8));
        VBox.setVgrow(liste, Priority.ALWAYS);
        hinweis.setId("hinweis");
        hinweis.setWrapText(true);
        VBox rechts = new VBox(8, titel, text, hinweis, new HBox(8, speichern));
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

    private boolean geaendert() {
        return aktuell != null
                && (!aktuell.titel().equals(titel.getText()) || !aktuell.inhalt().equals(text.getMarkdown()));
    }

    private void linkOeffnen(String linkTitel) {
        if (geaendert() && !speichern()) {
            return;
        }
        Aufloesung a = Aufloesung.aufloesen(notizen, linkTitel);
        if (a.fehlt()) {
            Notiz n = Notiz.neu(Instant.now()).mitInhalt(linkTitel.strip(), "", Instant.now());
            repository.speichern(n);
            fuellt = true;
            notizen.add(0, n);
            liste.getSelectionModel().select(n);
            fuellt = false;
            anzeigen(n);
            hinweis.setText("Neue Notiz „" + n.titel() + "“ angelegt.");
            return;
        }
        fuellt = true;
        liste.getSelectionModel().select(a.ziel());
        fuellt = false;
        anzeigen(a.ziel());
        hinweis.setText(a.mehrdeutig() ? hinweisMehrdeutig(linkTitel.strip(), a.treffer()) : "");
    }

    private void anzeigen(Notiz n) {
        aktuell = n;
        sperren(false);
        titel.setText(n.titel());
        text.setMarkdown(n.inhalt());
        hinweis.setText("");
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

    /** Speichert die aktuelle Notiz; false, wenn nichts gespeichert wurde. */
    private boolean speichern() {
        if (aktuell == null) {
            return false;
        }
        Instant jetzt = Instant.now();
        String neuerTitel = titel.getText();
        if (Aufloesung.titelVergeben(notizen, aktuell, neuerTitel)) {
            rueckfragen.warnen("Es gibt bereits eine Notiz mit dem Titel „" + neuerTitel.strip()
                    + "“. Links auf diesen Titel führen zur zuletzt geänderten.");
        }
        if (repository.gespeichert(aktuell.id())) {
            Umbenennung plan = Umbenennung.planen(notizen, aktuell, neuerTitel, jetzt);
            if (plan.links() > 0 && rueckfragen.bestaetigen(
                    plan.links() + " Links in " + plan.geaenderte().size() + " Notizen anpassen?")) {
                fuellt = true;
                for (Notiz g : plan.geaenderte()) {
                    repository.speichern(g);
                    notizen.set(notizen.indexOf(notizen.stream()
                            .filter(x -> x.id().equals(g.id())).findFirst().orElseThrow()), g);
                }
                fuellt = false;
            }
        }
        Notiz n = aktuell.mitInhalt(neuerTitel, text.getMarkdown(), jetzt);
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
        return true;
    }

    static String hinweisMehrdeutig(String titel, int treffer) {
        return treffer + " Notizen heißen „" + titel + "“ – geöffnet wird die zuletzt geänderte.";
    }
}
