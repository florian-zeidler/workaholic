package de.florianzeidler.workaholic.ui;

import de.florianzeidler.workaholic.domain.WordCompletion;
import de.florianzeidler.workaholic.domain.WordSuggester;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyEvent;

/**
 * Completion of the word being typed in a text input. The list opens only after a letter was typed,
 * not when the caret moves or text is pasted, loaded or undone. It closes when the word ends, the caret
 * leaves it, the input loses focus or nothing matches.
 */
final class WordCompletionPopup {

    /** What the popup needs from the text input. */
    interface Target {
        /** The unfinished word at the caret, if suggestions may be shown there. */
        Optional<WordCompletion.Typing> typing();

        /** Position of the word in the whole text, to tell words apart that start at the same column. */
        int position(WordCompletion.Typing typing);

        /** Replaces the typed word by the chosen one. */
        void accept(WordCompletion.Typing typing, String word);

        /** Screen position below the caret. */
        Optional<Point2D> anchor();
    }

    /** Id of the list node. */
    static final String LIST_ID = "wordSuggestions";

    private final WordSuggester suggester;
    private final Target target;
    private final Node owner;
    private final SuggestionPopup<String> popup;
    private boolean scheduled;
    private boolean typed;
    private int dismissed = -1;

    WordCompletionPopup(Node owner, WordSuggester suggester, Target target) {
        this.owner = owner;
        this.suggester = suggester;
        this.target = target;
        this.popup = new SuggestionPopup<>(owner, LIST_ID, w -> w, false, this::accept, this::dismiss);
        owner.addEventFilter(KeyEvent.KEY_TYPED, e -> {
            String c = e.getCharacter();
            if (!c.isEmpty() && !e.isShortcutDown() && !e.isControlDown() && !e.isMetaDown()
                    && Character.isLetter(c.codePointAt(0))) {
                typed = true;
                schedule();
            }
        });
    }

    /** Gives a text field the completion: one call. */
    static WordCompletionPopup install(TextField field, WordSuggester suggester) {
        WordCompletionPopup[] self = new WordCompletionPopup[1];
        self[0] = new WordCompletionPopup(field, suggester, new Target() {
            @Override
            public Optional<WordCompletion.Typing> typing() {
                if (field.getSelection().getLength() != 0) {
                    return Optional.empty();
                }
                return WordCompletion.typing(field.getText(), field.getCaretPosition());
            }

            @Override
            public int position(WordCompletion.Typing t) {
                return t.start();
            }

            @Override
            public void accept(WordCompletion.Typing t, String word) {
                field.replaceText(t.start(), field.getCaretPosition(), word);
            }

            @Override
            public Optional<Point2D> anchor() {
                return Optional.of(field.localToScreen(0, field.getHeight()));
            }
        });
        field.caretPositionProperty().addListener((o, a, b) -> self[0].schedule());
        return self[0];
    }

    /** Re-checks the word at the caret later, after the current event; call after every change of text or caret. */
    void schedule() {
        if (!scheduled) {
            scheduled = true;
            Platform.runLater(this::refresh);
        }
    }

    /** Closes the list. */
    void hide() {
        popup.hide();
    }

    boolean isShowing() {
        return popup.isShowing();
    }

    private void refresh() {
        scheduled = false;
        boolean wasTyped = typed;
        typed = false;
        if (owner.getScene() == null || owner.getScene().getWindow() == null) {
            return;
        }
        Optional<WordCompletion.Typing> typing = target.typing();
        if (typing.isEmpty()) {
            dismissed = -1;
            popup.hide();
            return;
        }
        if (target.position(typing.get()) == dismissed) {
            popup.hide();
            return;
        }
        dismissed = -1;
        if (!wasTyped && !popup.isShowing()) {
            return;
        }
        List<String> words = suggester.suggest(typing.get().prefix());
        Optional<Point2D> anchor = target.anchor();
        if (words.isEmpty() || anchor.isEmpty()) {
            popup.hide();
            return;
        }
        popup.show(words, anchor.get().getX(), anchor.get().getY());
    }

    private void dismiss() {
        target.typing().ifPresent(t -> dismissed = target.position(t));
    }

    private void accept(String word) {
        target.typing().ifPresent(t -> target.accept(t, word));
    }
}
