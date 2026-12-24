package ui;

import java.util.List;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import model.PlayerShip;
import model.Skill;
import model.Skill.SkillSlot;

/**
 * Controls skill_pick_overlay.fxml.
 * Step 1: click one of three skill cards.
 * Step 2 (only if all slots are full and the skill is new): click the slot to replace, then CONFIRM.
 * The confirm bar stops accidental clicks.
 */
public class SkillPickController {

    /** Gets the final decision. replaceSlot is -1 if nothing has to be replaced. */
    @FunctionalInterface
    public interface PickHandler {
        void onPicked(Skill skill, int replaceSlot);   // skill is null when the player skipped
    }

    private static final String SLOT_SELECTED_STYLE = "-fx-border-color: #ffd479; -fx-border-width: 3;";

    @FXML private Label titleLabel;
    @FXML private Label subtitleLabel;
    @FXML private Region cardsBox;
    @FXML private Button card0;
    @FXML private Button card1;
    @FXML private Button card2;
    @FXML private Button skipBtn;

    @FXML private Region replacePanel;
    @FXML private Label replaceTitle;
    @FXML private Region confirmBox;
    @FXML private Label confirmLabel;
    @FXML private Button slotBtn0;
    @FXML private Button slotBtn1;
    @FXML private Button slotBtn2;

    private Button[] cards;
    private Button[] slotButtons;

    private PlayerShip player;
    private List<Skill> offers;
    private PickHandler handler;
    private Skill pendingSkill;      // new skill waiting for a slot
    private int selectedSlot = -1;   // slot clicked, waiting for CONFIRM

    /** Called by FXMLLoader. */
    @FXML
    public void initialize() {
        cards = new Button[]{card0, card1, card2};
        slotButtons = new Button[]{slotBtn0, slotBtn1, slotBtn2};
    }

    /** Opens the picker with three offers for this player. */
    public void show(PlayerShip player, List<Skill> offers, boolean coop, PickHandler handler) {
        this.player = player;
        this.offers = offers;
        this.handler = handler;

        titleLabel.setText(coop ? "PLAYER " + (player.getPlayerIndex() + 1) + " - CHOOSE A SKILL" : "CHOOSE A SKILL");
        subtitleLabel.setText("Boss defeated! HP, ATK, speed and fire rate went up.");

        for (int i = 0; i < cards.length; i++) {
            boolean used = i < offers.size();
            cards[i].setVisible(used);
            cards[i].setManaged(used);
            if (used) {
                cards[i].setText(describeCard(offers.get(i)));
            }
        }
        showCardMode();
    }

    // card step

    /** Text on a skill card. */
    private String describeCard(Skill skill) {
        int owned = player.getSkillLevel(skill);
        String status;
        if (owned > 0) {
            status = "UPGRADE  Lv" + owned + " -> Lv" + (owned + 1);
        } else if (player.needsReplacement(skill)) {
            status = "NEW SKILL (replaces a slot)";
        } else {
            status = "NEW SKILL";
        }
        return skill.getDisplayName().toUpperCase() + "\n[" + skill.getCategory() + "]  " + shortCost(skill)
                + "\n\n" + skill.getDescription() + "\n\n" + status;
    }

    /** Mana cost text, or passive. */
    private String shortCost(Skill skill) {
        return skill.isPassive() ? "Passive" : "Mana cost: " + skill.getManaCost();
    }

    /** Card clicked: take it, or go to replace mode. */
    private void pickCard(int index) {
        if (index >= offers.size()) {
            return;
        }
        Skill skill = offers.get(index);
        if (player.needsReplacement(skill)) {
            showReplaceMode(skill);
        } else {
            handler.onPicked(skill, -1);
        }
    }

    // replace step

    /** Shows the three cards. */
    private void showCardMode() {
        pendingSkill = null;
        selectedSlot = -1;
        setShown(cardsBox, true);
        setShown(skipBtn, true);
        setShown(replacePanel, false);
    }

    /** Shows the slots to replace. */
    private void showReplaceMode(Skill newSkill) {
        pendingSkill = newSkill;
        selectedSlot = -1;
        replaceTitle.setText("ALL SLOTS ARE FULL - click the skill you want to REPLACE with "
                + newSkill.getDisplayName().toUpperCase());
        for (int i = 0; i < slotButtons.length; i++) {
            SkillSlot slot = player.getSkillSlot(i);
            slotButtons[i].setText("[" + (i + 1) + "] " + slot.getSkill().getDisplayName().toUpperCase()
                    + "  Lv" + slot.getLevel() + "\n" + shortCost(slot.getSkill()));
            slotButtons[i].setStyle("");
        }
        setShown(confirmBox, false);
        setShown(cardsBox, false);
        setShown(skipBtn, false);
        setShown(replacePanel, true);
    }

    /** First click only selects the slot and shows the confirm bar. Nothing is replaced yet. */
    private void selectSlot(int index) {
        selectedSlot = index;
        for (int i = 0; i < slotButtons.length; i++) {
            slotButtons[i].setStyle(i == index ? SLOT_SELECTED_STYLE : "");
        }
        SkillSlot old = player.getSkillSlot(index);
        confirmLabel.setText("Replace " + old.getSkill().getDisplayName() + " Lv" + old.getLevel()
                + " with " + pendingSkill.getDisplayName() + "?  The old skill is lost.");
        setShown(confirmBox, true);
    }

    /** Show/hide a node (also takes its space). */
    private void setShown(Region node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }

    @FXML private void onPick0() { pickCard(0); }
    @FXML private void onPick1() { pickCard(1); }
    @FXML private void onPick2() { pickCard(2); }

    @FXML private void onSlot0() { selectSlot(0); }
    @FXML private void onSlot1() { selectSlot(1); }
    @FXML private void onSlot2() { selectSlot(2); }

    /** Skip: take no skill (null means "nothing chosen"). */
    @FXML
    private void onSkip() {
        handler.onPicked(null, -1);
    }

    /** Confirm replace. */
    @FXML
    private void onConfirm() {
        if (pendingSkill != null && selectedSlot >= 0) {
            handler.onPicked(pendingSkill, selectedSlot);
        }
    }

    /** Cancel the replace. */
    @FXML
    private void onCancelConfirm() {
        selectedSlot = -1;
        for (Button b : slotButtons) {
            b.setStyle("");
        }
        setShown(confirmBox, false);
    }

    /** Back to the cards. */
    @FXML
    private void onBackToCards() {
        showCardMode();
    }
}
