module SpaceFX {
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.graphics;
    requires javafx.media;

    // FXML needs reflection access to the controllers
    opens application to javafx.fxml, javafx.graphics;
    exports application;
    opens ui to javafx.fxml;

    opens model to javafx.graphics;
    exports model;

    opens engine to javafx.graphics;
    exports engine;
}
