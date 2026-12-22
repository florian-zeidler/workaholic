package de.florianzeidler.workaholic.ui;

import de.florianzeidler.workaholic.storage.NoteRepository;
import java.nio.file.Path;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class Main extends Application {

    @Override
    public void start(Stage stage) {
        Path data = NoteRepository.defaultDataFolder();
        stage.setTitle("workaholic");
        stage.setScene(new Scene(new MainWindow(new NoteRepository(data)), 900, 600));
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
