package engine;

import java.util.Properties;

import model.ShipType;

/** Long-term progress: which ships are unlocked. Lives in profile.properties. */
public class PlayerProfile {

    private static final String FILE = "profile.properties";

    private boolean laserUnlocked;
    private boolean artilleryUnlocked;

    /** Reads the profile file. */
    public static PlayerProfile load() {
        Properties p = GameStorage.loadFile(FILE);
        PlayerProfile profile = new PlayerProfile();
        profile.laserUnlocked = Boolean.parseBoolean(p.getProperty("laser", "false"));
        profile.artilleryUnlocked = Boolean.parseBoolean(p.getProperty("artillery", "false"));
        return profile;
    }

    /** Writes the profile file. */
    public void save() {
        Properties p = new Properties();
        p.setProperty("laser", String.valueOf(laserUnlocked));
        p.setProperty("artillery", String.valueOf(artilleryUnlocked));
        GameStorage.saveFile(FILE, p);
    }

    /** Laser ship available? (debug flag unlocks all) */
    public boolean isLaserUnlocked() {
        return Balance.DEBUG_UNLOCK_ALL_SHIPS || laserUnlocked;
    }

    /** Artillery ship available? */
    public boolean isArtilleryUnlocked() {
        return Balance.DEBUG_UNLOCK_ALL_SHIPS || artilleryUnlocked;
    }

    /**
     * Unlock rules: clearing stage 3 with any ship unlocks the Laser Interceptor,
     * clearing stage 3 with the Laser Interceptor unlocks the Artillery Gunship.
     * clearedLevel = the stage that was just cleared.
     */
    public void onStageCleared(int clearedLevel, ShipType usedShip) {
        if (clearedLevel < 3) {
            return;
        }
        boolean changed = false;
        if (!laserUnlocked) {
            laserUnlocked = true;
            changed = true;
        }
        if (usedShip == ShipType.LASER && !artilleryUnlocked) {
            artilleryUnlocked = true;
            changed = true;
        }
        if (changed) {
            save();
        }
    }
}
