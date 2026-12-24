package ui;

import javafx.fxml.FXML;
import javafx.scene.control.Button;

/**
 * Controls load_slots.fxml (the screen after CONTINUE). Shows the three save slots,
 * empty ones are greyed out. It only reports which slot was clicked.
 */
public class LoadSlotsController {

    /** What the screen reports back. */
    public interface Listener {
        void onSlotChosen(int slotIndex);
        void onBack();
    }

    @FXML private Button slot0Btn;
    @FXML private Button slot1Btn;
    @FXML private Button slot2Btn;

    private Listener listener;

    /** Who gets told about the clicks. */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /** Fills the buttons. A null text means the slot is empty. */
    public void open(String[] summaries) {
        Button[] buttons = {slot0Btn, slot1Btn, slot2Btn};
        for (int i = 0; i < buttons.length; i++) {
            boolean empty = i >= summaries.length || summaries[i] == null;
            buttons[i].setText("SLOT " + (i + 1) + "   " + (empty ? "- EMPTY -" : summaries[i]));
            buttons[i].setDisable(empty);
        }
    }

    /** Slot 1 button. */
    @FXML
    private void onSlot0() {
        choose(0);
    }

    /** Slot 2 button. */
    @FXML
    private void onSlot1() {
        choose(1);
    }

    /** Slot 3 button. */
    @FXML
    private void onSlot2() {
        choose(2);
    }

    /** Back button. */
    @FXML
    private void onBack() {
        if (listener != null) {
            listener.onBack();
        }
    }

    /** Tells the listener which slot was picked. */
    private void choose(int index) {
        if (listener != null) {
            listener.onSlotChosen(index);
        }
    }
}
