package de.florianzeidler.workaholic.ui;

import de.florianzeidler.workaholic.domain.LinkResolution;
import de.florianzeidler.workaholic.domain.LinkIndex;
import de.florianzeidler.workaholic.domain.Note;
import de.florianzeidler.workaholic.domain.Backlink;
import de.florianzeidler.workaholic.domain.RenamePlan;
import de.florianzeidler.workaholic.storage.NoteRepository;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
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
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/** Links die Notizliste, rechts Titel und Text der gewählten Notiz (Editor mit Live-Vorschau). */
public final class MainWindow extends BorderPane {

    private final NoteRepository repository;
    private final ObservableList<Note> notes = FXCollections.observableArrayList();
    private final ListView<Note> noteList = new ListView<>(notes);
    private final TextField title = new TextField();
    private final MarkdownEditor text = new MarkdownEditor();
    private final LinkIndex linkIndex = new LinkIndex();
    private final Label backlinksTitle = new Label("Rückverweise (0)");
    private final ListView<Backlink> backlinks = new ListView<>();
    private final Label hint = new Label();
    private final UserPrompts prompts;
    private Note current;
    private boolean filling;

    public MainWindow(NoteRepository repository) {
        this(repository, UserPrompts.dialogs());
    }

    public MainWindow(NoteRepository repository, UserPrompts prompts) {
        this.repository = repository;
        this.prompts = prompts;

        noteList.setId("noteList");
        noteList.setPrefWidth(240);
        noteList.setCellFactory(v -> new ListCell<>() {
            @Override
            protected void updateItem(Note n, boolean empty) {
                super.updateItem(n, empty);
                setText(empty || n == null ? null : n.title().isBlank() ? "(ohne Titel)" : n.title());
            }
        });
        noteList.getSelectionModel().selectedItemProperty().addListener((o, old, newButton) -> {
            if (!filling && newButton != null) {
                showNote(newButton);
            }
        });

        title.setId("title");
        title.setPromptText("Titel");
        text.setId("text");
        text.setLinkHandler(this::openLink);
        text.setResolver(t -> LinkResolution.resolve(notes, t));
        VBox.setVgrow(text, Priority.ALWAYS);

        Button newButton = new Button("Neue Notiz");
        newButton.setId("newNote");
        newButton.setOnAction(e -> newNote());
        Button save = new Button("Speichern");
        save.setId("save");
        save.setOnAction(e -> {
            save();
            text.restyle();
        });

        VBox left = new VBox(8, newButton, noteList);
        left.setPadding(new Insets(8));
        VBox.setVgrow(noteList, Priority.ALWAYS);
        hint.setId("hint");
        hint.setWrapText(true);
        backlinksTitle.setId("backlinksTitle");
        backlinks.setId("backlinks");
        backlinks.setPrefHeight(120);
        backlinks.setCellFactory(v -> new BacklinkCell());
        VBox right = new VBox(8, title, text, backlinksTitle, backlinks, hint,
                new HBox(8, save));
        right.setPadding(new Insets(8));
        setLeft(left);
        setCenter(right);

        notes.setAll(repository.load());
        notes.forEach(linkIndex::update);
        if (notes.isEmpty()) {
            lock(true);
        } else {
            noteList.getSelectionModel().selectFirst();
        }
    }

    private void lock(boolean locked) {
        title.setDisable(locked);
        text.setDisable(locked);
    }

    private boolean hasUnsavedChanges() {
        return current != null
                && (!current.title().equals(title.getText()) || !current.content().equals(text.getMarkdown()));
    }

    private void openLink(String linkTitle) {
        if (hasUnsavedChanges() && !save()) {
            return;
        }
        LinkResolution a = LinkResolution.resolve(notes, linkTitle);
        if (a.missing()) {
            Note n = Note.create(Instant.now()).withContent(linkTitle.strip(), "", Instant.now());
            repository.save(n);
            linkIndex.update(n);
            filling = true;
            notes.add(0, n);
            noteList.getSelectionModel().select(n);
            filling = false;
            showNote(n);
            hint.setText("Neue Notiz „" + n.title() + "“ angelegt.");
            return;
        }
        filling = true;
        noteList.getSelectionModel().select(a.target());
        filling = false;
        showNote(a.target());
        hint.setText(a.ambiguous() ? ambiguousHint(linkTitle.strip(), a.hitCount()) : "");
    }

    private void showNote(Note n) {
        current = n;
        lock(false);
        title.setText(n.title());
        text.setMarkdown(n.content());
        hint.setText("");
        refreshBacklinks();
    }

    private void refreshBacklinks() {
        List<Backlink> r = current == null ? List.of() : linkIndex.backlinks(current);
        backlinks.getItems().setAll(r);
        backlinksTitle.setText("Rückverweise (" + r.size() + ")");
    }

    /** Öffnet eine Notiz aus den Rückverweisen; ungespeicherte Änderungen werden vorher gespeichert. */
    private void openNote(Note target) {
        if (hasUnsavedChanges() && !save()) {
            return;
        }
        Note currentNote = notes.stream().filter(x -> x.id().equals(target.id())).findFirst().orElse(target);
        filling = true;
        noteList.getSelectionModel().select(currentNote);
        filling = false;
        showNote(currentNote);
    }

    private final class BacklinkCell extends ListCell<Backlink> {
        BacklinkCell() {
            setOnMouseClicked(e -> {
                if (getItem() != null) {
                    openNote(getItem().source());
                }
            });
        }

        @Override
        protected void updateItem(Backlink r, boolean empty) {
            super.updateItem(r, empty);
            if (empty || r == null) {
                setGraphic(null);
                return;
            }
            String t = r.source().title();
            Label heading = new Label(t.isBlank() ? "(ohne Titel)" : t);
            heading.setFont(Font.font(null, FontWeight.BOLD, -1));
            VBox box = new VBox(2, heading);
            r.lines().forEach(z -> box.getChildren().add(new Label(z)));
            setGraphic(box);
        }
    }

    private void newNote() {
        Note n = Note.create(Instant.now());
        // Erst beim Speichern wird eine Datei angelegt.
        filling = true;
        notes.add(0, n);
        noteList.getSelectionModel().select(n);
        filling = false;
        showNote(n);
        title.requestFocus();
    }

    /** Speichert die aktuelle Notiz; false, wenn nichts gespeichert wurde. */
    private boolean save() {
        if (current == null) {
            return false;
        }
        Instant now = Instant.now();
        String newTitle = title.getText();
        if (LinkResolution.titleTaken(notes, current, newTitle)) {
            prompts.warn("Es gibt bereits eine Notiz mit dem Titel „" + newTitle.strip()
                    + "“. Links auf diesen Titel führen zur zuletzt geänderten.");
        }
        if (repository.saved(current.id())) {
            RenamePlan plan = RenamePlan.plan(notes, current, newTitle, now);
            if (plan.links() > 0 && prompts.confirm(
                    plan.links() + " Links in " + plan.changed().size() + " Notizen anpassen?")) {
                filling = true;
                for (Note g : plan.changed()) {
                    repository.save(g);
                    linkIndex.update(g);
                    notes.set(notes.indexOf(notes.stream()
                            .filter(x -> x.id().equals(g.id())).findFirst().orElseThrow()), g);
                }
                filling = false;
            }
        }
        Note n = current.withContent(newTitle, text.getMarkdown(), now);
        repository.save(n);
        linkIndex.update(n);
        filling = true;
        int index = notes.indexOf(current);
        if (index >= 0) {
            notes.remove(index);
        }
        notes.add(n);
        FXCollections.sort(notes, Comparator.comparing(Note::modified).reversed());
        noteList.getSelectionModel().select(n);
        filling = false;
        current = n;
        refreshBacklinks();
        return true;
    }

    static String ambiguousHint(String title, int hitCount) {
        return hitCount + " Notizen heißen „" + title + "“ – geöffnet wird die zuletzt geänderte.";
    }
}
