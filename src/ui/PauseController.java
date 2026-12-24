package ui;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;

/** Controls the pause menu (pause_overlay.fxml). Only reports what was clicked. */
public class PauseController {

    /** What the pause buttons report. */
    public interface Listener {
        void onResume();

        void onSaveToSlot(int slotIndex);

        void onOpenSettings();

        void onQuitToMenu();

        void onExitApp();
    }

    @FXML private Region mainPanel;
    @FXML private Region savePanel;
    @FXML private Region quitPanel;
    @FXML private Button saveBtn;
    @FXML private Button slot0Btn;
    @FXML private Button slot1Btn;
    @FXML private Button slot2Btn;
    @FXML private Label messageLabel;

    private Listener listener;

    /** Who gets told. */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /** Called every time the pause menu opens. */
    public void open(boolean canSave, String[] slotTexts, String hint) {
        showPanel(mainPanel);
        saveBtn.setDisable(!canSave);
        messageLabel.setText(canSave ? "" : hint);
        Button[] slots = {slot0Btn, slot1Btn, slot2Btn};
        for (int i = 0; i < slots.length; i++) {
            slots[i].setText("SLOT " + (i + 1) + "  -  " + slotTexts[i]);
        }
    }

    /** Short status text (saved, etc.). */
    public void showMessage(String text) {
        messageLabel.setText(text);
    }

    /** Back to the main pause buttons. */
    public void showMainPanel() {
        showPanel(mainPanel);
    }

    /** Shows one panel, hides the others. */
    private void showPanel(Region panel) {
        for (Region r : new Region[]{mainPanel, savePanel, quitPanel}) {
            boolean show = r == panel;
            r.setVisible(show);
            r.setManaged(show);
        }
    }

    @FXML private void onResume() { listener.onResume(); }
    @FXML private void onOpenSave() { showPanel(savePanel); }
    @FXML private void onOpenSettings() { listener.onOpenSettings(); }
    @FXML private void onOpenQuit() { showPanel(quitPanel); }
    @FXML private void onBackToPause() { showPanel(mainPanel); }
    @FXML private void onQuitToMenu() { listener.onQuitToMenu(); }
    @FXML private void onExitApp() { listener.onExitApp(); }

    @FXML private void onSaveSlot0() { listener.onSaveToSlot(0); }
    @FXML private void onSaveSlot1() { listener.onSaveToSlot(1); }
    @FXML private void onSaveSlot2() { listener.onSaveToSlot(2); }
}
