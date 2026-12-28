package de.florianzeidler.workaholic.ui;

import de.florianzeidler.workaholic.domain.LinkResolution;
import de.florianzeidler.workaholic.domain.LinkIndex;
import de.florianzeidler.workaholic.domain.Note;
import de.florianzeidler.workaholic.domain.Backlink;
import de.florianzeidler.workaholic.domain.RenamePlan;
import de.florianzeidler.workaholic.domain.WordSuggester;
import de.florianzeidler.workaholic.storage.WordLists;
import de.florianzeidler.workaholic.storage.NoteRepository;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Window;
import javafx.stage.WindowEvent;
import javafx.util.Duration;

/** Note list on the left, title and text of the selected note on the right (editor with live preview). */
public final class MainWindow extends BorderPane {

    /** Pause after the last keystroke before the text is saved. */
    static final Duration AUTOSAVE_DELAY = Duration.seconds(1);

    private final NoteRepository repository;
    private final ObservableList<Note> notes = FXCollections.observableArrayList();
    private final ListView<Note> noteList = new ListView<>(notes);
    private final TextField title = new TextField();
    private final MarkdownEditor text = new MarkdownEditor();
    private final LinkIndex linkIndex = new LinkIndex();
    private final WordSuggester wordSuggester = new WordSuggester();
    private final Label backlinksTitle = new Label(Messages.get("backlinks.title", 0));
    private final ListView<Backlink> backlinks = new ListView<>();
    private final Label hint = new Label();
    private final UserPrompts prompts;
    private final PauseTransition autoSave = new PauseTransition(AUTOSAVE_DELAY);
    private Note current;
    private boolean filling;
    private boolean saving;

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
                setText(empty || n == null ? null : n.title().isBlank() ? Messages.get("note.untitled") : n.title());
            }
        });
        noteList.getSelectionModel().selectedItemProperty().addListener((o, old, newButton) -> {
            if (!filling && newButton != null) {
                if (flush()) {
                    Note target = latest(newButton);
                    selectQuietly(target);
                    showNote(target);
                } else {
                    selectQuietly(current);
                }
            }
        });

        title.setId("title");
        title.setPromptText(Messages.get("note.title.prompt"));
        text.setId("text");
        text.setLinkHandler(this::openLink);
        text.setChangeListener(autoSave::playFromStart);
        autoSave.setOnFinished(e -> Platform.runLater(this::autoSaveText));
        title.setOnAction(e -> commitTitle());
        title.focusedProperty().addListener((o, was, focused) -> {
            if (!focused) {
                // Later: a click in the list must select its note before saving changes the entries.
                Platform.runLater(this::commitTitle);
            }
        });
        sceneProperty().addListener((o, a, scene) -> {
            if (scene != null) {
                scene.windowProperty().addListener((o2, w1, w) -> watchClose(w));
                watchClose(scene.getWindow());
            }
        });
        text.setSuggestionSource(() -> notes);
        text.setWordSuggester(wordSuggester);
        WordCompletionPopup.install(title, wordSuggester);
        // Loaded in the background; until then only the user's own words are suggested.
        WordLists.german().thenAccept(wordSuggester::setList);
        text.setResolver(t -> LinkResolution.resolve(notes, t));
        VBox.setVgrow(text, Priority.ALWAYS);

        Button newButton = new Button(Messages.get("note.new"));
        newButton.setId("newNote");
        newButton.setOnAction(e -> newNote());

        VBox left = new VBox(8, newButton, noteList);
        left.setPadding(new Insets(8));
        VBox.setVgrow(noteList, Priority.ALWAYS);
        hint.setId("hint");
        hint.setWrapText(true);
        backlinksTitle.setId("backlinksTitle");
        backlinks.setId("backlinks");
        backlinks.setPrefHeight(120);
        backlinks.setCellFactory(v -> new BacklinkCell());
        VBox right = new VBox(8, title, text, backlinksTitle, backlinks, hint);
        right.setPadding(new Insets(8));
        setLeft(left);
        setCenter(right);

        notes.setAll(repository.load());
        notes.forEach(this::index);
        if (notes.isEmpty()) {
            lock(true);
        } else {
            noteList.getSelectionModel().selectFirst();
        }
    }

    private void index(Note n) {
        linkIndex.update(n);
        wordSuggester.own().update(n);
    }

    private void lock(boolean locked) {
        title.setDisable(locked);
        text.setDisable(locked);
    }

    private void openLink(String linkTitle) {
        if (!flush()) {
            return;
        }
        LinkResolution a = LinkResolution.resolve(notes, linkTitle);
        if (a.missing()) {
            Note n = Note.create(Instant.now()).withContent(linkTitle.strip(), "", Instant.now());
            try {
                repository.save(n);
            } catch (UncheckedIOException e) {
                prompts.warn(Messages.get("save.failed", e.getMessage()));
                return;
            }
            index(n);
            filling = true;
            notes.add(0, n);
            noteList.getSelectionModel().select(n);
            filling = false;
            showNote(n);
            hint.setText(Messages.get("note.created", n.title()));
            return;
        }
        selectQuietly(a.target());
        showNote(a.target());
        hint.setText(a.ambiguous() ? ambiguousHint(linkTitle.strip(), a.hitCount()) : "");
    }

    private void showNote(Note n) {
        autoSave.stop();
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
        backlinksTitle.setText(Messages.get("backlinks.title", r.size()));
    }

    /** Opens a note from the backlinks; unsaved changes are saved first. */
    private void openNote(Note target) {
        if (!flush()) {
            return;
        }
        Note currentNote = latest(target);
        selectQuietly(currentNote);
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
            Label heading = new Label(t.isBlank() ? Messages.get("note.untitled") : t);
            heading.setFont(Font.font(null, FontWeight.BOLD, -1));
            VBox box = new VBox(2, heading);
            r.lines().forEach(z -> box.getChildren().add(new Label(z)));
            setGraphic(box);
        }
    }

    private void newNote() {
        if (!flush()) {
            return;
        }
        Note n = Note.create(Instant.now());
        // A file is only created on save.
        filling = true;
        notes.add(0, n);
        filling = false;
        selectQuietly(n);
        showNote(n);
        title.requestFocus();
    }

    /** The version of the note currently in the list (a rename may have replaced it). */
    private Note latest(Note n) {
        return notes.stream().filter(x -> x.id().equals(n.id())).findFirst().orElse(n);
    }

    private void selectQuietly(Note n) {
        filling = true;
        try {
            noteList.getSelectionModel().select(n);
        } finally {
            filling = false;
        }
    }

    /** Saves the text after the pause; the title is only taken over when the title field is left. */
    private void autoSaveText() {
        if (saving || current == null) {
            return;
        }
        String error = trySave(false);
        if (error != null) {
            prompts.warn(Messages.get("save.failed", error));
        }
    }

    private void commitTitle() {
        // A dialog shown while saving takes the focus from the title field: do not start over.
        if (filling || saving || current == null) {
            return;
        }
        autoSave.stop();
        String error = trySave(true);
        if (error != null) {
            prompts.warn(Messages.get("save.failed", error));
            return;
        }
        text.restyle();
    }

    /**
     * Saves pending changes before the note is left. False if saving failed and the user did not
     * agree to discard the changes.
     */
    private boolean flush() {
        autoSave.stop();
        if (current == null) {
            return true;
        }
        String error = trySave(true);
        if (error != null) {
            return prompts.confirm(Messages.get("save.failed.discard", error));
        }
        if (!repository.saved(current.id()) && current.title().isBlank() && current.content().isBlank()) {
            // Empty new note: no file, no list entry.
            filling = true;
            notes.remove(current);
            filling = false;
        }
        sortNotes();
        return true;
    }

    /**
     * Most recently modified first. Only when a note is left: while the user is writing or moving the
     * mouse to the list, the entries must stay where they are.
     */
    private void sortNotes() {
        filling = true;
        try {
            FXCollections.sort(notes, Comparator.comparing(Note::modified).reversed());
        } finally {
            filling = false;
        }
    }

    private void watchClose(Window window) {
        if (window != null) {
            window.addEventFilter(WindowEvent.WINDOW_CLOSE_REQUEST, e -> {
                if (!flush()) {
                    e.consume();
                }
            });
        }
    }

    /**
     * Writes the current note if title or text differ from the stored version. Without
     * {@code withTitle} the title stays as stored. Returns an error text, or null on success.
     * The editor, caret and focus are not touched.
     */
    private String trySave(boolean withTitle) {
        Instant now = Instant.now();
        String newTitle = withTitle ? title.getText() : current.title();
        String newContent = text.getMarkdown();
        boolean titleChanged = !newTitle.equals(current.title());
        if (!titleChanged && newContent.equals(current.content())) {
            return null;
        }
        saving = true;
        try {
            if (titleChanged) {
                if (LinkResolution.titleTaken(notes, current, newTitle)) {
                    prompts.warn(Messages.get("note.titleTaken", newTitle.strip()));
                }
                if (repository.saved(current.id())) {
                    renameLinks(RenamePlan.plan(notes, current, newTitle, now));
                }
            }
            Note n = current.withContent(newTitle, newContent, now);
            repository.save(n);
            index(n);
            filling = true;
            try {
                int index = notes.indexOf(current);
                if (index >= 0) {
                    notes.set(index, n);
                } else {
                    notes.add(n);
                }
                noteList.getSelectionModel().select(n);
            } finally {
                filling = false;
            }
            current = n;
            refreshBacklinks();
            return null;
        } catch (UncheckedIOException e) {
            return e.getMessage();
        } finally {
            saving = false;
        }
    }

    private void renameLinks(RenamePlan plan) {
        if (plan.links() > 0 && prompts.confirm(
                Messages.get("rename.confirm", plan.links(), plan.changed().size()))) {
            filling = true;
            try {
                for (Note g : plan.changed()) {
                    repository.save(g);
                    index(g);
                    notes.set(notes.indexOf(notes.stream()
                            .filter(x -> x.id().equals(g.id())).findFirst().orElseThrow()), g);
                }
            } finally {
                filling = false;
            }
        }
    }

    static String ambiguousHint(String title, int hitCount) {
        return Messages.get("link.ambiguous", hitCount, title);
    }
}
