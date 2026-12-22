package de.florianzeidler.workaholic.ui;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;

/** Fragen und Warnungen an den Benutzer; in Tests ersetzbar. */
public interface UserPrompts {

    boolean confirm(String question);

    void warn(String text);

    /** Echte Dialoge. */
    static UserPrompts dialogs() {
        return new UserPrompts() {
            @Override
            public boolean confirm(String question) {
                Alert a = new Alert(Alert.AlertType.CONFIRMATION, question, ButtonType.YES, ButtonType.NO);
                return a.showAndWait().filter(b -> b == ButtonType.YES).isPresent();
            }

            @Override
            public void warn(String text) {
                new Alert(Alert.AlertType.WARNING, text, ButtonType.OK).showAndWait();
            }
        };
    }
}
