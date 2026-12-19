package de.florianzeidler.workaholic.ui;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;

/** Fragen und Warnungen an den Benutzer; in Tests ersetzbar. */
public interface Rueckfragen {

    boolean bestaetigen(String frage);

    void warnen(String text);

    /** Echte Dialoge. */
    static Rueckfragen dialoge() {
        return new Rueckfragen() {
            @Override
            public boolean bestaetigen(String frage) {
                Alert a = new Alert(Alert.AlertType.CONFIRMATION, frage, ButtonType.YES, ButtonType.NO);
                return a.showAndWait().filter(b -> b == ButtonType.YES).isPresent();
            }

            @Override
            public void warnen(String text) {
                new Alert(Alert.AlertType.WARNING, text, ButtonType.OK).showAndWait();
            }
        };
    }
}
