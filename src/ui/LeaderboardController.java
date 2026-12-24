package ui;

import java.util.List;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import model.GameRecords.LeaderboardEntry;

/** Controls leaderboard_view.fxml: one text row per record. */
public class LeaderboardController {

    @FXML private VBox rowsBox;
    @FXML private Label emptyLabel;

    private Runnable onClose;

    /** What to do when Back is clicked. */
    public void setOnClose(Runnable onClose) {
        this.onClose = onClose;
    }

    /** Builds the rows. */
    public void show(List<LeaderboardEntry> entries) {
        rowsBox.getChildren().clear();
        emptyLabel.setVisible(entries.isEmpty());
        emptyLabel.setManaged(entries.isEmpty());

        for (int i = 0; i < entries.size(); i++) {
            LeaderboardEntry e = entries.get(i);
            // one label per column, widths match the header in the fxml
            String style = "-fx-font-size: 14px;" + (i == 0 ? "-fx-text-fill: #ffd479;" : "");
            HBox row = new HBox(
                    cell("#" + (i + 1), 60, style),
                    cell(e.name(), 150, style),
                    cell(String.valueOf(e.score()), 100, style),
                    cell(String.valueOf(e.level()), 80, style),
                    cell(e.shipName(), 210, style));
            rowsBox.getChildren().add(row);
        }
    }

    /** Back button. */
    @FXML
    private void onClose() {
        onClose.run();
    }

    /** One table cell with a fixed width. */
    private Label cell(String text, double width, String style) {
        Label label = new Label(text);
        label.getStyleClass().add("sfx-value");
        label.setStyle(style);
        label.setMinWidth(width);
        label.setPrefWidth(width);
        return label;
    }
}
