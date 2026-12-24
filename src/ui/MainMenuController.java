package ui;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;

import java.util.Optional;

/** Controls main_menu.fxml. Doesn't know the game, just reports button clicks to a listener. */
public class MainMenuController {

    /** What the menu reports. */
    public interface MenuActionListener {
        void onContinueGame();
        void onStartSinglePlayer();
        void onStartLocalMultiplayer();
        void onOpenSettings();
        void onOpenLeaderboard();
        void onOpenRules();
        void onExitGame();
    }

    @FXML private Label titleLabel;
    @FXML private Label subtitleLabel;
    @FXML private Label statusHintLabel;

    @FXML private Button continueButton;
    @FXML private Button singlePlayerButton;
    @FXML private Button multiplayerButton;
    @FXML private Button settingsButton;
    @FXML private Button leaderboardButton;
    @FXML private Button exitButton;

    private MenuActionListener listener;
    private boolean hasSaveData = false;
    private boolean hasUnsavedProgress = false;

    /** Called by FXMLLoader. */
    @FXML
    public void initialize() {
        setHasSaveData(false);
    }

    /** Who gets told about the clicks. */
    public void setActionListener(MenuActionListener listener) {
        this.listener = listener;
    }

    /** Greys out Continue when there's no save. */
    public void setHasSaveData(boolean hasSave) {
        this.hasSaveData = hasSave;
        continueButton.setDisable(!hasSave);
        if (!hasSave) {
            continueButton.setStyle(
                    "-fx-background-color: rgba(27,30,48,0.75); -fx-text-fill: #666d88; " +
                    "-fx-font-family: 'Consolas', 'Courier New', monospace; -fx-font-size: 15px; -fx-font-weight: bold; " +
                    "-fx-background-radius: 2; -fx-border-color: #363c5c; -fx-border-width: 2; -fx-border-radius: 2; -fx-opacity: 0.7;"
            );
            statusHintLabel.setText("NO SAVE FOUND | LOCAL CO-OP: P1 [WASD + SPACE] | P2 [ARROWS + ENTER]");
        } else {
            continueButton.setStyle(
                    "-fx-background-color: rgba(40,53,107,0.88); -fx-text-fill: #ffffff; " +
                    "-fx-font-family: 'Consolas', 'Courier New', monospace; -fx-font-size: 15px; -fx-font-weight: bold; " +
                    "-fx-background-radius: 2; -fx-border-color: #6b82ff; -fx-border-width: 2; -fx-border-radius: 2; -fx-cursor: hand;"
            );
            statusHintLabel.setText("SAVE DATA READY | LOCAL CO-OP: P1 [WASD + SPACE] | P2 [ARROWS + ENTER]");
        }
    }

    /** Remembers if a run is going (for the warning). */
    public void setHasUnsavedProgress(boolean hasUnsaved) {
        this.hasUnsavedProgress = hasUnsaved;
    }

    /** Continue button. */
    @FXML
    private void onContinueClicked() {
        if (!hasSaveData) {
            return;
        }
        if (listener != null) {
            listener.onContinueGame();
        } else {
            showInfo("Continue", "Loading saved progress and resuming the game.");
        }
    }

    /** Single player button. */
    @FXML
    private void onSinglePlayerClicked() {
        if (listener != null) {
            listener.onStartSinglePlayer();
        } else {
            showInfo("Single Player", "Opening ship selection screen.");
        }
    }

    /** Local co-op button. */
    @FXML
    private void onMultiplayerClicked() {
        if (listener != null) {
            listener.onStartLocalMultiplayer();
        } else {
            showInfo("Multiplayer (Local Co-op)",
                    "Local 2-player mode (No friendly fire):\n" +
                    "P1: WASD to move + Space to fire\n" +
                    "P2: Arrow Keys to move + Enter to fire\n" +
                    "(LAN multiplayer planned for a later stage)");
        }
    }

    /** Settings button. */
    @FXML
    private void onSettingsClicked() {
        if (listener != null) {
            listener.onOpenSettings();
        } else {
            showInfo("Settings", "Adjust master/BGM/SFX volume, mute, particles, screen shake, and controls.");
        }
    }

    /** Leaderboard button. */
    @FXML
    private void onLeaderboardClicked() {
        if (listener != null) {
            listener.onOpenLeaderboard();
        } else {
            showInfo("Leaderboard", "Viewing high score records.");
        }
    }

    /** Rules button. */
    @FXML
    private void onRulesClicked() {
        if (listener != null) {
            listener.onOpenRules();
        }
    }

    /** Exit button. */
    @FXML
    private void onExitClicked() {
        if (hasUnsavedProgress) {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Confirm Exit");
            confirm.setHeaderText("Unsaved Progress Detected");
            confirm.setContentText("Are you sure you want to exit SpaceFX? Unsaved progress may be lost.");
            Optional<ButtonType> result = confirm.showAndWait();
            if (result.isEmpty() || result.get() != ButtonType.OK) {
                return;
            }
        }

        if (listener != null) {
            listener.onExitGame();
        } else {
            Platform.exit();
        }
    }

    /** Small info popup. */
    private void showInfo(String title, String content) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}