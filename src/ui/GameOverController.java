package ui;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import model.GameRecords.GameResult;

/** Controls the result screen (game_over_overlay.fxml). */
public class GameOverController {

    /** What the buttons report back. */
    public interface Listener {
        void onRetry(String pilotName);

        void onMainMenu(String pilotName);
    }

    @FXML private Label titleLabel;
    @FXML private Label scoreValueLabel;
    @FXML private Label levelValueLabel;
    @FXML private Label killsValueLabel;
    @FXML private Label timeValueLabel;
    @FXML private Label shipLabel;
    @FXML private Label recordLabel;
    @FXML private TextField nameField;

    private Listener listener;

    /** Who gets told about the button clicks. */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /** Fills the screen with the final numbers of the run. */
    public void show(GameResult result, boolean newHighScore) {
        titleLabel.setText("MISSION FAILED");
        scoreValueLabel.setText(String.valueOf(result.score()));
        levelValueLabel.setText(String.valueOf(result.level()));
        killsValueLabel.setText(String.valueOf(result.kills()));
        int total = (int) result.playSeconds();
        timeValueLabel.setText(String.format("%02d:%02d", total / 60, total % 60));
        shipLabel.setText((result.shipType().displayName + (result.partnerShip() != null ? " + " + result.partnerShip().displayName : "")).toUpperCase() + (result.coop() ? " (CO-OP)" : ""));
        recordLabel.setText(newHighScore ? "NEW HIGH SCORE!" : "");
    }

    /** Name typed in for the leaderboard. */
    public String getPilotName() {
        String text = nameField.getText() == null ? "" : nameField.getText().trim();
        return text.isEmpty() ? "PILOT" : text;
    }

    @FXML private void onRetry() { listener.onRetry(getPilotName()); }
    @FXML private void onMainMenu() { listener.onMainMenu(getPilotName()); }
}
