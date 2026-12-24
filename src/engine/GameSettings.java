package engine;

import java.util.Properties;

/** Options the player can change. Written to settings.properties when save() is called. */
public class GameSettings {

    private static final String FILE = "settings.properties";

    private double masterVolume = 0.8;
    private double bgmVolume = 0.7;
    private double sfxVolume = 0.8;
    private boolean muted = false;
    private double particleIntensity = 1.0;   // 0 = almost no decoration, 1 = everything
    private boolean screenShakeEnabled = true;
    private boolean fullscreen = false;

    /** Reads the file (defaults if it's not there). */
    public static GameSettings load() {
        Properties p = GameStorage.loadFile(FILE);
        GameSettings s = new GameSettings();
        s.masterVolume = readDouble(p, "master", s.masterVolume);
        s.bgmVolume = readDouble(p, "bgm", s.bgmVolume);
        s.sfxVolume = readDouble(p, "sfx", s.sfxVolume);
        s.muted = Boolean.parseBoolean(p.getProperty("muted", "false"));
        s.particleIntensity = readDouble(p, "particles", s.particleIntensity);
        s.screenShakeEnabled = Boolean.parseBoolean(p.getProperty("shake", "true"));
        s.fullscreen = Boolean.parseBoolean(p.getProperty("fullscreen", "false"));
        return s;
    }

    /** Writes everything back to the file. */
    public void save() {
        Properties p = new Properties();
        p.setProperty("master", String.valueOf(masterVolume));
        p.setProperty("bgm", String.valueOf(bgmVolume));
        p.setProperty("sfx", String.valueOf(sfxVolume));
        p.setProperty("muted", String.valueOf(muted));
        p.setProperty("particles", String.valueOf(particleIntensity));
        p.setProperty("shake", String.valueOf(screenShakeEnabled));
        p.setProperty("fullscreen", String.valueOf(fullscreen));
        GameStorage.saveFile(FILE, p);
    }

    /** Parses a number, falls back if it's broken. */
    private static double readDouble(Properties p, String key, double fallback) {
        try {
            return Double.parseDouble(p.getProperty(key, String.valueOf(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public double getMasterVolume() { return masterVolume; }
    public void setMasterVolume(double v) { masterVolume = clamp01(v); }

    public double getBgmVolume() { return bgmVolume; }
    public void setBgmVolume(double v) { bgmVolume = clamp01(v); }

    public double getSfxVolume() { return sfxVolume; }
    public void setSfxVolume(double v) { sfxVolume = clamp01(v); }

    public boolean isMuted() { return muted; }
    public void setMuted(boolean muted) { this.muted = muted; }

    public double getParticleIntensity() { return particleIntensity; }
    public void setParticleIntensity(double v) { particleIntensity = clamp01(v); }

    public boolean isScreenShakeEnabled() { return screenShakeEnabled; }
    public void setScreenShakeEnabled(boolean enabled) { screenShakeEnabled = enabled; }

    public boolean isFullscreen() { return fullscreen; }
    public void setFullscreen(boolean fullscreen) { this.fullscreen = fullscreen; }

    /** Keeps a value between 0 and 1. */
    private static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }
}
