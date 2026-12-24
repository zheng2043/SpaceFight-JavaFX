package application;

import javafx.application.Application;
import javafx.stage.Stage;

/** Entry point. Everything real happens in AppController. */
public class Main extends Application {

    @Override
    public void start(Stage primaryStage) throws Exception {
        new AppController(primaryStage);
    }

    /** Just launches JavaFX. */
    public static void main(String[] args) {
        launch(args);
    }
}
