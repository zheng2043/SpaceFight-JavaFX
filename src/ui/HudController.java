package ui;

import engine.GameSession;
import javafx.animation.PauseTransition;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import model.BossShip;
import model.PlayerShip;
import model.Skill.SkillSlot;
import javafx.util.Duration;

/**
 * Controls the in-game HUD (hud_overlay.fxml). Only the numbers get refreshed, the layout is never rebuilt.
 */
public class HudController {

    private static final double NORMAL_BOTTOM_HEIGHT = 44.0;
    private static final double BOSS_BOTTOM_HEIGHT = 34.0;

    @FXML private HBox topBar;
    @FXML private HBox bottomBar;
    @FXML private HBox statsBox;
    @FXML private HBox bossBox;
    @FXML private StackPane hpBoxBottom;

    @FXML private ProgressBar hpBar;
    @FXML private Label hpLabel;
    @FXML private ProgressBar hpBarBottom;
    @FXML private Label hpLabelBottom;
    @FXML private ProgressBar bossBar;
    @FXML private Label bossHpLabel;

    @FXML private Label atkLabel;
    @FXML private Label defLabel;
    @FXML private Label scoreLabel;
    @FXML private Label levelLabel;
    @FXML private StackPane p2HpBox;
    @FXML private ProgressBar hpBarP2;
    @FXML private Label hpLabelP2;
    @FXML private StackPane p2ManaBox;
    @FXML private ProgressBar manaBarP2;
    @FXML private Label manaLabelP2;
    @FXML private StackPane skillSlot0;
    @FXML private StackPane skillSlot1;
    @FXML private StackPane skillSlot2;
    @FXML private StackPane p2Slot0;
    @FXML private StackPane p2Slot1;
    @FXML private StackPane p2Slot2;
    @FXML private Label p2SkillLabel0;
    @FXML private Label p2SkillLabel1;
    @FXML private Label p2SkillLabel2;

    @FXML private Label manaTitle;
    @FXML private StackPane manaBox;
    @FXML private ProgressBar manaBar;
    @FXML private Label manaLabel;
    @FXML private Label skillLabel0;
    @FXML private Label skillLabel1;
    @FXML private Label skillLabel2;

    private Label[] skillLabels;
    private Label[] p2SkillLabels;
    private StackPane[] p1Slots;
    private StackPane[] p2Slots;
    private boolean coopLayout = false;
    private static final String[] P2_KEYS = {",", ".", "/"};
    private static final String PLAYER_BAR_STYLE = "-fx-accent: #ff4d6d;";
    private static final String BOSS_BAR_STYLE = "-fx-accent: #c04bff;";
    private static final String P2_BAR_STYLE = "-fx-accent: #ffb347;";
    private static final String HIT_FLASH_STYLE = "-fx-accent: #ffffff;";
    private final PauseTransition playerFlashTimer = new PauseTransition(Duration.millis(140));
    private final PauseTransition p2FlashTimer = new PauseTransition(Duration.millis(140));
    private final PauseTransition bossFlashTimer = new PauseTransition(Duration.millis(90));
    private double displayedScore = 0.0;
    private boolean bossLayout = false;

    /** Called by FXMLLoader once the FXML is loaded. */
    @FXML
    public void initialize() {
        skillLabels = new Label[]{skillLabel0, skillLabel1, skillLabel2};
        p2SkillLabels = new Label[]{p2SkillLabel0, p2SkillLabel1, p2SkillLabel2};
        p1Slots = new StackPane[]{skillSlot0, skillSlot1, skillSlot2};
        p2Slots = new StackPane[]{p2Slot0, p2Slot1, p2Slot2};
    }

    /** Fresh run: score counter back to zero, normal layout. */
    public void reset(int startScore) {
        displayedScore = startScore;
        setBossLayout(false);
    }

    /**
     * Hit feedback on the HP bar: flashes white for a moment.
     * (health-bar-hit.png draws a whole bar by itself so it can't just be laid over the real one.)
     */
    public void playPlayerHit() {
        flash(hpBar, PLAYER_BAR_STYLE, playerFlashTimer);
        flash(hpBarBottom, PLAYER_BAR_STYLE, playerFlashTimer);
    }

    /** Same flash for player 2. */
    public void playP2Hit() {
        hpBarP2.setStyle(HIT_FLASH_STYLE);
        p2FlashTimer.setOnFinished(e -> hpBarP2.setStyle(P2_BAR_STYLE));
        p2FlashTimer.playFromStart();
    }

    /** Same flash for the boss bar. */
    public void playBossHit() {
        flash(bossBar, BOSS_BAR_STYLE, bossFlashTimer);
    }

    /** Turns a bar white for a short time, then back to normal. */
    private void flash(ProgressBar bar, String normalStyle, PauseTransition timer) {
        bar.setStyle(HIT_FLASH_STYLE);
        timer.setOnFinished(e -> {
            hpBar.setStyle(PLAYER_BAR_STYLE);
            hpBarBottom.setStyle(PLAYER_BAR_STYLE);
            bossBar.setStyle(BOSS_BAR_STYLE);
        });
        timer.playFromStart();
    }

    /** Copies the session's current numbers into the labels and bars. */
    public void update(GameSession session, double dt) {
        PlayerShip p1 = session.getPlayers().get(0);
        BossShip boss = session.getBoss();

        setBossLayout(boss != null);
        updatePlayerStats(p1);
        updateScore(session.getScore(), dt);
        levelLabel.setText("STAGE " + session.getLevel());
        setCoopLayout(session.isCoop());
        updateSkills(p1);
        if (session.isCoop()) {
            updatePlayerTwo(session.getPlayers().get(1));
        }

        if (boss != null) {
            bossBar.setProgress(boss.getHpRatio());
            bossHpLabel.setText(String.format("%.0f/%.0f", Math.max(0, boss.getHp()), boss.getMaxHp()));
        }
    }

    /** Shows ATK and DEF (no speed numbers anymore). */
    private void updatePlayerStats(PlayerShip p) {
        double ratio = Math.max(0.0, p.getHp() / p.getMaxHp());
        String hpText = String.format(coopLayout ? "P1 %.0f/%.0f" : "%.0f/%.0f", Math.max(0, p.getHp()), p.getMaxHp());
        hpBar.setProgress(ratio);
        hpBarBottom.setProgress(ratio);
        hpLabel.setText(hpText);
        hpLabelBottom.setText(hpText);

        atkLabel.setText(String.format("ATK %.0f", p.getAtk()));
        defLabel.setText("DEF " + p.getDefense());

        manaBar.setProgress(p.getMana() / (double) p.getMaxMana());
        manaLabel.setText(p.getMana() + "/" + p.getMaxMana());
    }

    /** Score counts up smoothly instead of jumping. */
    private void updateScore(int target, double dt) {
        if (displayedScore < target) {
            displayedScore = Math.min(target, displayedScore + Math.max(1.0, (target - displayedScore) * 8.0 * dt));
        } else {
            displayedScore = target;
        }
        scoreLabel.setText("SCORE " + (int) displayedScore);
    }

    /** Fills the skill slots with name/level/mana cost. */
    private void updateSkills(PlayerShip p) {
        for (int i = 0; i < skillLabels.length; i++) {
            SkillSlot slot = p.getSkillSlot(i);
            String key = "[" + (i + 1) + "] ";
            if (slot == null) {
                skillLabels[i].setText(key + "EMPTY");
                skillLabels[i].setStyle(skillStyle("#9aa7d8"));
            } else {
                String tail = slot.getSkill().isPassive() ? " (P)" : " (" + slot.getSkill().getManaCost() + ")";
                String name = coopLayout ? slot.getSkill().getDisplayName().split(" ")[0] : slot.getSkill().getDisplayName();
                skillLabels[i].setText(coopLayout ? key + name + " " + slot.getLevel() : key + name + " Lv" + slot.getLevel() + tail);
                boolean usable = slot.getSkill().isPassive() || p.getMana() >= slot.getSkill().getManaCost();
                skillLabels[i].setStyle(skillStyle(usable ? "#ffffff" : "#667099"));
            }
        }
    }

    /** CSS for a skill slot in the given color. */
    private String skillStyle(String color) {
        return "-fx-text-fill: " + color + "; -fx-font-family: 'Consolas', 'Courier New', monospace; "
                + "-fx-font-size: 11px; -fx-font-weight: bold;";
    }

    /** Player 2 gets their own HP bar, mana bar and skill slots. */
    private void updatePlayerTwo(PlayerShip p2) {
        hpBarP2.setProgress(Math.max(0.0, p2.getHp() / p2.getMaxHp()));
        hpLabelP2.setText(String.format("P2 %.0f/%.0f", Math.max(0, p2.getHp()), p2.getMaxHp()));
        manaBarP2.setProgress(p2.getMana() / (double) p2.getMaxMana());
        manaLabelP2.setText("P2 " + p2.getMana() + "/" + p2.getMaxMana());
        for (int i = 0; i < p2SkillLabels.length; i++) {
            SkillSlot slot = p2.getSkillSlot(i);
            String key = "[" + P2_KEYS[i] + "] ";
            if (slot == null) {
                p2SkillLabels[i].setText(key + "EMPTY");
            } else {
                String shortName = slot.getSkill().getDisplayName().split(" ")[0];
                p2SkillLabels[i].setText(key + shortName + " " + slot.getLevel());
            }
        }
    }

    /** In co-op the skill slots shrink so both players fit in the bottom bar. */
    private void setCoopLayout(boolean coop) {
        if (coop == coopLayout) {
            return;
        }
        coopLayout = coop;
        manaTitle.setText(coop ? "P1" : "MANA");
        manaTitle.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);   // never shrink to "..."
        manaBox.setPrefWidth(coop ? 100.0 : 130.0);
        bottomBar.setSpacing(coop ? 6.0 : 14.0);
        for (StackPane slot : p1Slots) {
            slot.setPrefWidth(coop ? 108.0 : 170.0);
        }
        for (StackPane slot : p2Slots) {
            slot.setVisible(coop);
            slot.setManaged(coop);
        }
        p2HpBox.setVisible(coop);
        p2HpBox.setManaged(coop);
        p2ManaBox.setVisible(coop);
        p2ManaBox.setManaged(coop);
    }

    /** Boss layout: boss bar on top, player HP goes to the bottom and everything there fades. */
    private void setBossLayout(boolean boss) {
        if (boss == bossLayout) {
            return;
        }
        bossLayout = boss;
        statsBox.setVisible(!boss);
        bossBox.setVisible(boss);
        hpBoxBottom.setVisible(boss);
        hpBoxBottom.setManaged(boss);
        bottomBar.setPrefHeight(boss ? BOSS_BOTTOM_HEIGHT : NORMAL_BOTTOM_HEIGHT);
        bottomBar.setOpacity(boss ? 0.5 : 1.0);
    }
}
