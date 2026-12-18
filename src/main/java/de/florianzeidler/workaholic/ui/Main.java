package de.florianzeidler.workaholic.ui;

import de.florianzeidler.workaholic.storage.NotizRepository;
import java.nio.file.Path;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class Main extends Application {

    @Override
    public void start(Stage stage) {
        Path daten = NotizRepository.standardDatenordner();
        stage.setTitle("workaholic");
        stage.setScene(new Scene(new Hauptfenster(new NotizRepository(daten)), 900, 600));
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
