package engine;

import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import javafx.scene.media.AudioClip;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.util.Duration;

/**
 * Everything you can hear: background music and short sound effects.
 *
 * Music: one "current" track at a time. Switching tracks cross-fades, and every track fades
 * in at the start and out at the end so the loop never cuts hard.
 * SFX are tiny wavs played with AudioClip (low latency, overlapping is fine).
 *
 * If a file is missing or the media backend is broken we just stay silent
 * (one console warning). Audio should never crash the game.
 */
public class AudioManager {

    /** Background tracks. Each is looked up by a few file names, first one found wins. */
    public enum Track {
        MENU("menu.mp3", "\u5f00\u5934mainmenu\u4e3b\u9898\u66f2.mp3"),
        STAGE_1("stage1.mp3", "\u539f\u59cb\u6e38\u620f\u97f3\u4e50\u4e3b\u9898\u66f2.mp3"),
        STAGE_2_3("stage2.mp3", "\u5e7b\u7075\u6e38\u620f\u4e3b\u9898\u66f2.mp3"),
        BOSS("boss.mp3", "boss\u6218\u6597\u4e3b\u9898\u66f22.mp3");

        final String[] candidates;

        /** Remembers the file names to try. */
        Track(String... candidates) {
            this.candidates = candidates;
        }
    }

    /** Sound effects, one wav each in assets/sfx. */
    public enum Sfx {
        SHOOT_STANDARD("shoot_standard.wav", 0.55),
        SHOOT_LASER("shoot_laser.wav", 0.55),
        SHOOT_ARTILLERY("shoot_artillery.wav", 0.8),
        EXPLOSION_SMALL("explosion_small.wav", 0.7),
        EXPLOSION_BIG("explosion_big.wav", 0.95);

        final String file;
        final double baseVolume;

        /** Remembers the wav name and a base volume. */
        Sfx(String file, double baseVolume) {
            this.file = file;
            this.baseVolume = baseVolume;
        }
    }

    private static final double FADE_IN_SECONDS = 2.5;
    private static final double FADE_OUT_SECONDS = 3.0;      // fade at the end of a track, before it loops
    private static final double SWITCH_FADE_SECONDS = 1.2;   // how long the old track takes to die away when another starts
    private static final double MIN_SFX_GAP = 0.035;         // so the same sound can't stack into a buzz

    /** One playing track plus how loud it should be right now. */
    private static final class Voice {
        final Track track;
        final MediaPlayer player;
        double release = 1.0;       // 1 = normal, goes to 0 while the track is being replaced
        boolean dying = false;

        /** Pairs a track with its player. */
        Voice(Track track, MediaPlayer player) {
            this.track = track;
            this.player = player;
        }
    }

    private final GameSettings settings;
    private final Map<Track, Media> mediaCache = new EnumMap<>(Track.class);
    private final Map<Sfx, AudioClip> clips = new EnumMap<>(Sfx.class);
    private final Map<Sfx, Double> lastPlayed = new EnumMap<>(Sfx.class);
    private final List<Voice> voices = new ArrayList<>();
    private Voice current;
    private Track wanted;            // what the game asked for last (null = silence)
    private double duck = 1.0;       // quick volume dip, e.g. while paused
    private double duckTarget = 1.0;
    private double clock = 0.0;
    private boolean warned = false;

    /** Loads the sfx right away; music is loaded when it's first asked for. */
    public AudioManager(GameSettings settings) {
        this.settings = settings;
        for (Sfx sfx : Sfx.values()) {
            URL url = find("sfx/" + sfx.file);
            if (url != null) {
                try {
                    clips.put(sfx, new AudioClip(url.toExternalForm()));
                } catch (RuntimeException e) {
                    warnOnce("sound effects", e);
                }
            }
        }
    }

    // ---------------------------------------------------------------- music

    /** Ask for a track (null = silence). Asking for what's already playing does nothing. */
    public void playMusic(Track track) {
        if (track == wanted) {
            return;
        }
        wanted = track;
        if (current != null) {
            current.dying = true;
            current = null;
        }
        if (track != null) {
            current = startVoice(track);
            if (current != null) {
                voices.add(current);
            }
        }
    }

    /** Quiet the music a bit (pause menu) or bring it back. */
    public void setDucked(boolean ducked) {
        duckTarget = ducked ? 0.35 : 1.0;
    }

    /** Creates the MediaPlayer for a track. Returns null if the file isn't there. */
    private Voice startVoice(Track track) {
        try {
            Media media = mediaCache.get(track);
            if (media == null) {
                URL url = null;
                for (String name : track.candidates) {
                    url = find("music/" + name);
                    if (url == null) {
                        url = find(name);
                    }
                    if (url != null) {
                        break;
                    }
                }
                if (url == null) {
                    return null;
                }
                media = new Media(url.toExternalForm());
                mediaCache.put(track, media);
            }
            MediaPlayer player = new MediaPlayer(media);
            player.setVolume(0.0);
            // loops forever; the fade out/in hides the seam
            player.setCycleCount(MediaPlayer.INDEFINITE);
            player.setOnError(() -> warnOnce("music", player.getError()));
            player.play();
            return new Voice(track, player);
        } catch (RuntimeException e) {
            warnOnce("music", e);
            return null;
        }
    }

    /** Call every frame: moves the fades along and sets the real volumes. */
    public void update(double dt) {
        clock += dt;
        duck += (duckTarget - duck) * Math.min(1.0, dt * 6.0);

        Iterator<Voice> it = voices.iterator();
        while (it.hasNext()) {
            Voice v = it.next();
            if (v.dying) {
                v.release -= dt / SWITCH_FADE_SECONDS;
                if (v.release <= 0.0) {
                    v.player.stop();
                    v.player.dispose();
                    it.remove();
                    continue;
                }
            }
            v.player.setVolume(musicVolume() * envelope(v) * Math.max(0.0, v.release) * duck);
        }
    }

    /** Fade in at the start of the track, fade out at the end. */
    private double envelope(Voice v) {
        double played = v.player.getCurrentTime().toSeconds();
        double gain = Math.min(1.0, played / FADE_IN_SECONDS);
        Duration total = v.player.getTotalDuration();
        if (total != null && !total.isUnknown() && !total.isIndefinite()) {
            double left = total.toSeconds() - played;
            gain = Math.min(gain, Math.max(0.0, left / FADE_OUT_SECONDS));
        }
        return smooth(gain);
    }

    /** Smoothstep, so fades don't have sharp corners. */
    private static double smooth(double t) {
        t = Math.max(0.0, Math.min(1.0, t));
        return t * t * (3.0 - 2.0 * t);
    }

    /** master * bgm, or 0 when muted. */
    private double musicVolume() {
        return settings.isMuted() ? 0.0 : settings.getMasterVolume() * settings.getBgmVolume();
    }

    // ------------------------------------------------------------------ sfx

    /** Plays a sound effect with the current volume settings. */
    public void playSfx(Sfx sfx) {
        AudioClip clip = clips.get(sfx);
        if (clip == null || settings.isMuted()) {
            return;
        }
        Double last = lastPlayed.get(sfx);
        if (last != null && clock - last < MIN_SFX_GAP) {
            return;
        }
        lastPlayed.put(sfx, clock);
        double volume = settings.getMasterVolume() * settings.getSfxVolume() * sfx.baseVolume;
        try {
            clip.play(Math.max(0.0, Math.min(1.0, volume)));
        } catch (RuntimeException e) {
            warnOnce("sound effects", e);
        }
    }

    // -------------------------------------------------------------- helpers

    /** Looks in assets/<name> on the classpath, then in a plain "assets" folder next to the project. */
    private static URL find(String name) {
        URL url = AudioManager.class.getResource("/assets/" + name);
        if (url == null) {
            url = AudioManager.class.getResource("/" + name);
        }
        if (url == null) {
            File f = new File("assets/" + name);
            if (f.exists()) {
                try {
                    url = f.toURI().toURL();
                } catch (java.net.MalformedURLException ignored) {
                    // can't really happen for a File, compiler just wants it handled
                }
            }
        }
        return url;
    }

    /** Prints one warning and then shuts up. */
    private void warnOnce(String what, Object problem) {
        if (!warned) {
            warned = true;
            System.out.println("[AudioManager] Could not play " + what + ", staying silent: " + problem);
        }
    }
}
