package de.florianzeidler.workaholic.ui;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.stage.Popup;

/**
 * List of suggestions in a popup below a text input, with keyboard and mouse handling. The input keeps
 * the focus; the popup takes over Up, Down, Tab, Escape and, depending on the setting, Enter while it is open.
 *
 * <p>Enter either always accepts the selected entry ({@code enterAccepts}) or only after the user chose
 * with the arrow keys; otherwise it closes the list and works as without a list.
 */
final class SuggestionPopup<T> {

    private static final int ROW_HEIGHT = 24;
    private static final int WIDTH = 280;

    private final Node owner;
    private final ListView<T> list = new ListView<>();
    private final Popup popup = new Popup();
    private final boolean enterAccepts;
    private final Consumer<T> onAccept;
    private final Runnable onEscape;
    private boolean arrowChosen;
    private boolean swallowKey;

    /**
     * @param owner the text input the list belongs to
     * @param id id of the list node (for tests)
     * @param text display text of an entry
     * @param enterAccepts whether Enter accepts the selected entry without an arrow choice
     * @param onAccept called after the list has been closed with the chosen entry
     * @param onEscape called when Escape closes the list
     */
    SuggestionPopup(Node owner, String id, Function<T, String> text, boolean enterAccepts,
            Consumer<T> onAccept, Runnable onEscape) {
        this.owner = owner;
        this.enterAccepts = enterAccepts;
        this.onAccept = onAccept;
        this.onEscape = onEscape;
        list.setId(id);
        list.setFocusTraversable(false);
        list.setCellFactory(v -> new ListCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : text.apply(item));
            }
        });
        list.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                e.consume();
                if (e.getTarget() instanceof Node n) {
                    for (Node p = n; p != null; p = p.getParent()) {
                        if (p instanceof ListCell<?> cell && !cell.isEmpty()) {
                            list.getSelectionModel().select(cell.getIndex());
                            break;
                        }
                    }
                }
                accept();
                owner.requestFocus();
            }
        });
        popup.getContent().add(list);
        popup.setAutoHide(false);
        // Escape is handled here, also if the popup has the key focus.
        popup.setHideOnEscape(false);
        owner.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (popup.isShowing()) {
                onKey(e);
            }
        });
        list.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (popup.isShowing()) {
                onKey(e);
            }
        });
        owner.addEventFilter(KeyEvent.KEY_TYPED, e -> {
            if (swallowKey) {
                e.consume();
            }
        });
        owner.addEventFilter(KeyEvent.KEY_RELEASED, e -> swallowKey = false);
        owner.focusedProperty().addListener((o, a, focused) -> {
            if (!focused) {
                Platform.runLater(() -> {
                    boolean movedOn = owner.getScene() == null || owner.getScene().getFocusOwner() != owner;
                    if (movedOn || (!owner.isFocused() && !popup.isFocused())) {
                        hide();
                    }
                });
            }
        });
        owner.disabledProperty().addListener((o, a, b) -> hide());
    }

    boolean isShowing() {
        return popup.isShowing();
    }

    /** Opens the list or updates it, first entry selected, below the screen position (x, y). */
    void show(List<T> items, double x, double y) {
        boolean opening = !popup.isShowing();
        list.getItems().setAll(items);
        list.getSelectionModel().selectFirst();
        if (opening) {
            arrowChosen = false;
        }
        list.setPrefHeight(items.size() * ROW_HEIGHT + 4);
        list.setPrefWidth(WIDTH);
        if (opening) {
            popup.show(owner, x, y);
        } else {
            popup.setAnchorX(x);
            popup.setAnchorY(y);
        }
    }

    void hide() {
        if (popup.isShowing()) {
            popup.hide();
        }
    }

    private void accept() {
        T item = list.getSelectionModel().getSelectedItem();
        hide();
        if (item != null) {
            onAccept.accept(item);
        }
    }

    /** Handles the keys of the open list. */
    private void onKey(KeyEvent e) {
        var model = list.getSelectionModel();
        int size = list.getItems().size();
        switch (e.getCode()) {
            case DOWN -> {
                arrowChosen = true;
                model.select(Math.min(size - 1, model.getSelectedIndex() + 1));
            }
            case UP -> {
                arrowChosen = true;
                model.select(Math.max(0, model.getSelectedIndex() - 1));
            }
            case TAB -> {
                swallowKey = true;
                accept();
            }
            case ENTER -> {
                if (enterAccepts || arrowChosen) {
                    swallowKey = true;
                    accept();
                } else {
                    hide();
                    return;
                }
            }
            case ESCAPE -> {
                onEscape.run();
                hide();
            }
            default -> {
                return;
            }
        }
        if (e.getCode() == KeyCode.DOWN || e.getCode() == KeyCode.UP) {
            list.scrollTo(model.getSelectedIndex());
        }
        e.consume();
    }
}
