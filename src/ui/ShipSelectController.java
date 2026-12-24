package ui;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import model.ShipType;

import java.io.File;
import java.io.InputStream;
import java.util.function.BiConsumer;

/** Controls ship_select.fxml: browse the three ships and start the mission. */
public class ShipSelectController {

    @FXML
    private Button laserBtn;
    @FXML
    private Button artilleryBtn;
    @FXML
    private Button standardBtn;

    @FXML
    private Label titleLabel;
    @FXML
    private Label shipTagLabel;
    @FXML
    private ImageView shipImageView;
    @FXML
    private Label previewFallbackLabel;
    @FXML
    private Label shipNameLabel;

    @FXML
    private Label hpValueLabel;
    @FXML
    private Label atkValueLabel;
    @FXML
    private Label speedTierLabel;
    @FXML
    private Label rateTierLabel;
    @FXML
    private Label humorDescLabel;

    @FXML
    private Button startBtn;
    @FXML
    private Button backBtn;

    private ShipType selectedType = ShipType.STANDARD;
    private boolean laserUnlocked = true;
    private boolean artilleryUnlocked = true;

    // co-op: first pick player 1's ship (step 0), then player 2's (step 1)
    private boolean coop = false;
    private int step = 0;
    private ShipType firstPick = ShipType.STANDARD;

    private BiConsumer<ShipType, ShipType> onStartCallback;
    private Runnable onBackCallback;

    /** Called by FXMLLoader. */
    @FXML
    public void initialize() {
        refreshUi();
    }

    /** Single player = one pick. Co-op = two picks (P1 first, then P2). Starts over from P1. */
    public void setCoop(boolean coop) {
        this.coop = coop;
        this.step = 0;
        this.selectedType = ShipType.STANDARD;
        refreshUi();
    }

    /** Start / back actions. The start action gets (P1 ship, P2 ship), P2 is null in single player. */
    public void setCallbacks(BiConsumer<ShipType, ShipType> onStart, Runnable onBack) {
        this.onStartCallback = onStart;
        this.onBackCallback = onBack;
    }

    /** Which ships are unlocked. */
    public void setUnlockStates(boolean laserUnlocked, boolean artilleryUnlocked) {
        this.laserUnlocked = laserUnlocked;
        this.artilleryUnlocked = artilleryUnlocked;
        refreshUi();
    }

    /** Currently selected ship. */
    public ShipType getSelectedType() {
        return selectedType;
    }

    /** Laser tab. */
    @FXML
    private void onSelectLaser() {
        if (!laserUnlocked) {
            showLockHint("LOCKED: clear Stage 3 (defeat the 3rd boss) with any ship to unlock the Laser Interceptor.");
            return;
        }
        selectedType = ShipType.LASER;
        refreshUi();
    }

    /** Artillery tab. */
    @FXML
    private void onSelectArtillery() {
        if (!artilleryUnlocked) {
            showLockHint("LOCKED: clear Stage 3 (defeat the 3rd boss) while flying the Laser Interceptor to unlock the Artillery Gunship.");
            return;
        }
        selectedType = ShipType.ARTILLERY;
        refreshUi();
    }

    /** Standard tab. */
    @FXML
    private void onSelectStandard() {
        selectedType = ShipType.STANDARD;
        refreshUi();
    }

    /** Start button. */
    @FXML
    private void onStartMission() {
        if (coop && step == 0) {
            // P1 is done, now P2 picks
            firstPick = selectedType;
            step = 1;
            refreshUi();
            return;
        }
        if (onStartCallback != null) {
            onStartCallback.accept(coop ? firstPick : selectedType, coop ? selectedType : null);
        }
    }

    /** Back button. */
    @FXML
    private void onBackToMenu() {
        if (coop && step == 1) {
            // back to player 1's pick instead of leaving
            step = 0;
            selectedType = firstPick;
            refreshUi();
            return;
        }
        if (onBackCallback != null) {
            onBackCallback.run();
        }
    }

    /** Shows why a ship is locked in the description box. Next selection brings the normal text back. */
    private void showLockHint(String text) {
        if (humorDescLabel != null) {
            humorDescLabel.setText(text);
        }
    }

    /** Redraws text, picture and tab styles for the selection. */
    private void refreshUi() {
        if (titleLabel != null) {
            titleLabel.setText(!coop ? "SELECT YOUR FIGHTER" : step == 0 ? "PLAYER 1: SELECT YOUR FIGHTER" : "PLAYER 2: SELECT YOUR FIGHTER");
        }
        if (startBtn != null) {
            startBtn.setText(coop && step == 0 ? "NEXT: PLAYER 2 >" : "START MISSION");
        }
        if (backBtn != null) {
            backBtn.setText(coop && step == 1 ? "< BACK TO P1" : "BACK TO MENU");
        }
        applyTabStyle(laserBtn, ShipType.LASER, laserUnlocked);
        applyTabStyle(artilleryBtn, ShipType.ARTILLERY, artilleryUnlocked);
        applyTabStyle(standardBtn, ShipType.STANDARD, true);

        if (laserBtn != null) {
            laserBtn.setText(laserUnlocked ? "LASER INTERCEPTOR" : "LASER [LOCKED]");
            laserBtn.setDisable(false); // stays clickable so it can show the unlock hint
        }
        if (artilleryBtn != null) {
            artilleryBtn.setText(artilleryUnlocked ? "ARTILLERY GUNSHIP" : "ARTILLERY [LOCKED]");
            artilleryBtn.setDisable(false);
        }
        if (standardBtn != null) {
            standardBtn.setText("STANDARD FIGHTER");
        }

        if (shipNameLabel != null) {
            shipNameLabel.setText(switch (selectedType) {
                case STANDARD -> "STANDARD FIGHTER";
                case LASER -> "LASER INTERCEPTOR";
                case ARTILLERY -> "ARTILLERY GUNSHIP";
            });
        }
        if (shipTagLabel != null) {
            shipTagLabel.setText(switch (selectedType) {
                case STANDARD -> "[ BAY 01 // CLASSIC HULL ]";
                case LASER -> "[ BAY 02 // BEAM PROTOTYPE ]";
                case ARTILLERY -> "[ BAY 03 // HEAVY ORDNANCE ]";
            });
        }

        // ship picture if there is one, otherwise the pixel hangar text
        Image shipImg = loadShipImage(selectedType);
        if (shipImageView != null) {
            shipImageView.setImage(shipImg);
            shipImageView.setVisible(shipImg != null);
            shipImageView.setManaged(shipImg != null);
        }
        if (previewFallbackLabel != null) {
            previewFallbackLabel.setVisible(shipImg == null);
            previewFallbackLabel.setManaged(shipImg == null);
            previewFallbackLabel.setText(switch (selectedType) {
                case STANDARD -> ">> [ ■ ] STANDARD PIXEL FRAME <<";
                case LASER -> ">> [ ◆ ] LASER PRISM FRAME <<";
                case ARTILLERY -> ">> [ ▣ ] ARTILLERY TITAN FRAME <<";
            });
        }

        if (hpValueLabel != null) {
            hpValueLabel.setText(String.format("%.0f", selectedType.maxHp));
        }
        if (atkValueLabel != null) {
            atkValueLabel.setText(String.format("%.0f", selectedType.baseAtk));
        }

        // speed shown as a tier (normal / medium-fast / fast), not a number
        String speedTier = switch (selectedType) {
            case STANDARD -> "NORMAL";
            case LASER -> "MEDIUM-FAST";
            case ARTILLERY -> "FAST";
        };
        if (speedTierLabel != null) {
            speedTierLabel.setText(speedTier);
        }

        String rateTier = switch (selectedType) {
            case STANDARD -> "MEDIUM";
            case LASER -> "FAST (CAN'T MOVE)";
            case ARTILLERY -> "MEDIUM (10-BURST)";
        };
        if (rateTierLabel != null) {
            rateTierLabel.setText(rateTier);
        }

        String humorDesc = switch (selectedType) {
            case STANDARD -> "Just a very normal space fighter. Nothing special here—no flashy tricks, just point it straight and hope your aim is better than the enemy's.";
            case LASER -> "Keeps firing piercing lightning bolts a bit faster than a normal ship, but it freezes in place while it shoots. Slices straight through whole lines of enemies.";
            case ARTILLERY -> "Blasts heavy shells that, one time in three, split into 5 homing missiles after hitting a target, each as strong as the shell. Great for chaos, just don't overheat it like a cheap toaster.";
        };
        if (humorDescLabel != null) {
            humorDescLabel.setText(humorDesc);
        }
    }

    /** Ship picture or null. */
    private Image loadShipImage(ShipType type) {
        String[] candidates = switch (type) {
            case STANDARD -> new String[]{"ship-standard.png", "player-standard.png"};
            case LASER -> new String[]{"ship-laser.png", "player-laser.png"};
            case ARTILLERY -> new String[]{"ship-artillery.png", "player-artillery.png"};
        };
        for (String name : candidates) {
            InputStream is = getClass().getResourceAsStream("/assets/" + name);
            if (is != null) {
                return new Image(is);
            }
            is = getClass().getResourceAsStream("/" + name);
            if (is != null) {
                return new Image(is);
            }
            File f = new File("assets/" + name);
            if (f.exists()) {
                return new Image(f.toURI().toString());
            }
        }
        return null;
    }

    /** Tab look: selected / locked / normal. */
    private void applyTabStyle(Button btn, ShipType type, boolean unlocked) {
        if (btn == null) {
            return;
        }
        boolean selected = (type == selectedType);
        if (!unlocked) {
            btn.setStyle("-fx-background-color: #101626; -fx-border-color: #2B3654; -fx-border-width: 1.5; -fx-text-fill: #677699; -fx-font-family: 'Courier New', monospace; -fx-font-size: 13px; -fx-font-weight: bold;");
        } else if (selected) {
            btn.setStyle("-fx-background-color: #2563EB; -fx-border-color: #93C5FD; -fx-border-width: 2.5; -fx-text-fill: #FFFFFF; -fx-font-family: 'Courier New', monospace; -fx-font-size: 13px; -fx-font-weight: bold; -fx-effect: dropshadow(gaussian, rgba(59, 130, 246, 0.65), 10, 0.3, 0, 0);");
        } else {
            btn.setStyle("-fx-background-color: #13223F; -fx-border-color: #3B5998; -fx-border-width: 1.5; -fx-text-fill: #BFDBFE; -fx-font-family: 'Courier New', monospace; -fx-font-size: 13px; -fx-font-weight: bold;");
        }
    }
}