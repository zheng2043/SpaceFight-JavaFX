package engine;

import java.util.List;

import engine.EffectSystem.ActiveEffect;
import engine.EffectSystem.EffectType;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import model.BossShip;
import model.StageBosses;
import model.PlayerShip;

/**
 * The cutscene between normal waves and the boss fight. Order:
 * 1. CLEARING - no new enemies, wait for the sky to empty
 * 2. HOLE_ENTER - black hole opens, ships spiral in
 * 3. FADE_OUT - screen fades to black
 * 4. BLACKOUT - pad gets placed, ships hidden under it
 * 5. FADE_IN - picture comes back, teleport pad visible
 * 6. EMERGE - ship pops out of the pad bottom and springs up, pad + stars rush down
 * 7. ARRIVAL - stars calm down, boss slowly comes down, ship settles at the bottom
 */
public class BossTransition {

    /** Steps of the cutscene (see the class comment). */
    private enum Phase { IDLE, CLEARING, HOLE_ENTER, FADE_OUT, BLACKOUT, FADE_IN, EMERGE, ARRIVAL, DONE }

    private static final double CLEAR_TIMEOUT = 6.0;
    private static final double HOLE_ENTER_SECONDS = 2.0;
    private static final double FADE_SECONDS = 0.8;
    private static final double BLACKOUT_SECONDS = 0.4;
    private static final double EMERGE_SECONDS = 2.2;       // how long the pad and stars rush
    private static final double SPRING_SECONDS = 1.3;       // how long the ship's upward spring lasts
    private static final double MAX_STAR_RUSH = 12.0;

    // Cutscene layout (tweak here if the sprites look off-center)
    private static final double HOLE_CENTER_Y = 175.0;
    private static final double PAD_Y = Balance.WORLD_HEIGHT * 0.78;
    private static final double SPRING_APEX_Y = Balance.WORLD_HEIGHT * 0.40;
    private static final double FINAL_SHIP_Y = Balance.WORLD_HEIGHT - 110;

    private final GameWorld world;
    private final Starfield starfield;
    private final int level;

    private Phase phase = Phase.IDLE;
    private double timer = 0.0;
    private double fadeAlpha = 0.0;
    private double padSpeed = 0.0;

    private double[] startX = new double[0];
    private double[] startY = new double[0];

    private ActiveEffect blackHole;
    private ActiveEffect portal;
    private ActiveEffect pad;
    private BossShip boss;

    /** Needs the world (for ships/boss) and the starfield (to speed it up). */
    public BossTransition(GameWorld world, Starfield starfield, int level) {
        this.world = world;
        this.starfield = starfield;
        this.level = level;
    }

    /** Kicks the cutscene off. */
    public void start() {
        enter(Phase.CLEARING);
    }

    /** True once the boss has arrived and the fight can start. */
    public boolean isFinished() {
        return phase == Phase.DONE;
    }

    /** The boss once it exists, otherwise null. */
    public BossShip getBoss() {
        return boss;
    }

    /** Middle of the screen. */
    private double centerX() {
        return Balance.WORLD_WIDTH * 0.5;
    }

    /** Horizontal slot of a ship when several players share the screen. */
    private double slotX(int index, double spacing) {
        int count = world.getPlayers().size();
        return centerX() + (index - (count - 1) / 2.0) * spacing;
    }

    /** Runs whichever phase we're in. */
    public void update(double dt) {
        timer += dt;
        switch (phase) {
            case CLEARING -> updateClearing();
            case HOLE_ENTER -> updateHoleEnter();
            case FADE_OUT -> updateFadeOut();
            case BLACKOUT -> updateBlackout();
            case FADE_IN -> updateFadeIn();
            case EMERGE -> updateEmerge(dt);
            case ARRIVAL -> updateArrival(dt);
            default -> { }
        }
    }

    // ------------------------------------------------------------- phases

    /** Waits until leftover enemies are gone (or removes them after a timeout). */
    private void updateClearing() {
        if (world.getEnemyList().isEmpty() || timer > CLEAR_TIMEOUT) {
            world.clearHostiles();
            enter(Phase.HOLE_ENTER);
        }
    }

    /** Black hole opens, every ship spirals in, shrinking and fading. */
    private void updateHoleEnter() {
        double progress = Math.min(1.0, timer / HOLE_ENTER_SECONDS);
        double eased = progress * progress;                                  // speeds up like falling in
        double alpha = 1.0 - Math.max(0.0, (progress - 0.7) / 0.3);          // vanishes in the last 30%
        List<PlayerShip> players = world.getPlayers();
        for (int i = 0; i < players.size(); i++) {
            PlayerShip p = players.get(i);
            double targetX = slotX(i, 30);
            p.setX(startX[i] + (targetX - startX[i]) * eased);
            p.setY(startY[i] + (HOLE_CENTER_Y - startY[i]) * eased);
            p.setTransitionLook(alpha, 1.0 - 0.9 * eased, 720.0 * eased);
        }
        if (progress >= 1.0) {
            enter(Phase.FADE_OUT);
        }
    }

    /** Screen fades to black. */
    private void updateFadeOut() {
        fadeAlpha = Math.min(1.0, timer / FADE_SECONDS);
        if (timer >= FADE_SECONDS) {
            fadeAlpha = 1.0;
            enter(Phase.BLACKOUT);
        }
    }

    /** Black screen: swap the black hole for the teleport pad (see beginBlackout). */
    private void updateBlackout() {
        if (timer >= BLACKOUT_SECONDS) {
            enter(Phase.FADE_IN);
        }
    }

    /** Picture fades back in. Pad is visible, ship still hidden. */
    private void updateFadeIn() {
        fadeAlpha = Math.max(0.0, 1.0 - timer / FADE_SECONDS);
        if (timer >= FADE_SECONDS) {
            fadeAlpha = 0.0;
            enter(Phase.EMERGE);
        }
    }

    /** Ship pops out of the pad bottom and springs up, pad and stars rush down. */
    private void updateEmerge(double dt) {
        padSpeed += 1100.0 * dt;
        if (pad != null) {
            pad.y += padSpeed * dt;
        }
        starfield.setSpeedMultiplier(1.0 + (MAX_STAR_RUSH - 1.0) * Math.max(0.0, 1.0 - timer / EMERGE_SECONDS));

        double springProgress = Math.min(1.0, timer / SPRING_SECONDS);
        double rise = easeOutBack(springProgress);          // overshoots a little, like a spring
        double alpha = Math.min(1.0, timer / 0.25);          // fades in as it leaves the pad
        double fromY = PAD_Y + 30;
        for (PlayerShip p : world.getPlayers()) {
            p.setY(fromY + (SPRING_APEX_Y - fromY) * rise);
            p.setTransitionLook(alpha, 1.0, 0.0);
        }

        if (timer >= EMERGE_SECONDS) {
            if (pad != null) {
                pad.cancel();
                pad = null;
            }
            starfield.setSpeedMultiplier(1.0);
            boss = StageBosses.create(world, level);
            world.spawnEnemy(boss);
            enter(Phase.ARRIVAL);
        }
    }

    /** Ships glide down to the bottom while the boss slowly descends. */
    private void updateArrival(double dt) {
        List<PlayerShip> players = world.getPlayers();
        for (int i = 0; i < players.size(); i++) {
            PlayerShip p = players.get(i);
            double k = Math.min(1.0, dt * 3.0);
            p.setX(p.getX() + (slotX(i, 80) - p.getX()) * k);
            p.setY(p.getY() + (FINAL_SHIP_Y - p.getY()) * k);
        }
        if (boss != null && boss.isFightStarted()) {
            for (PlayerShip p : players) {
                p.setInputLocked(false);
                p.resetTransitionLook();
            }
            phase = Phase.DONE;
        }
    }

    // -------------------------------------------------------- phase entry

    /** Does the one-time setup of a phase, then switches to it. */
    private void enter(Phase next) {
        phase = next;
        timer = 0.0;

        switch (next) {
            case HOLE_ENTER -> beginHoleEnter();
            case BLACKOUT -> beginBlackout();
            default -> { }
        }
    }

    /** Spawns the black hole and starts pulling ships in. */
    private void beginHoleEnter() {
        List<PlayerShip> players = world.getPlayers();
        startX = new double[players.size()];
        startY = new double[players.size()];
        for (int i = 0; i < players.size(); i++) {
            PlayerShip p = players.get(i);
            startX[i] = p.getX();
            startY[i] = p.getY();
            p.setInputLocked(true);
            p.setVx(0);
            p.setVy(0);
        }
        blackHole = world.effects().spawn(EffectType.BLACK_HOLE, centerX(), HOLE_CENTER_Y + 15, 1.5, 1.6);
        portal = world.effects().spawn(EffectType.SPAWN_PORTAL, centerX(), HOLE_CENTER_Y + 55, 1.4, 1.4);
    }

    /** Swaps hole for pad while nobody can see it. */
    private void beginBlackout() {
        if (blackHole != null) {
            blackHole.cancel();
            blackHole = null;
        }
        if (portal != null) {
            portal.cancel();
            portal = null;
        }
        // ships wait invisible under the pad until they pop out
        List<PlayerShip> players = world.getPlayers();
        for (int i = 0; i < players.size(); i++) {
            PlayerShip p = players.get(i);
            p.setX(slotX(i, 70));
            p.setY(PAD_Y + 30);
            p.setTransitionLook(0.0, 1.0, 0.0);
        }
        pad = world.effects().spawn(EffectType.TELEPORTER_PAD, centerX(), PAD_Y, 1.6, 1.6);
        padSpeed = 0.0;
        starfield.setSpeedMultiplier(MAX_STAR_RUSH);
    }

    /** Ease-out with a little overshoot: 0 -> about 1.1 -> 1. */
    private static double easeOutBack(double t) {
        double c1 = 2.2;
        double c3 = c1 + 1.0;
        double x = t - 1.0;
        return 1.0 + c3 * x * x * x + c1 * x * x;
    }

    // ------------------------------------------------------------ overlay

    /** Draws the black fade, and a fallback black hole when the sprite is missing. */
    public void renderOverlay(GraphicsContext gc) {
        boolean holeVisible = phase == Phase.HOLE_ENTER || phase == Phase.FADE_OUT;
        if (holeVisible && !world.effects().hasSprite(EffectType.BLACK_HOLE)) {
            double pulse = 1.0 + 0.08 * Math.sin(timer * 10.0);
            double r = 70 * pulse;
            gc.setFill(Color.BLACK);
            gc.fillOval(centerX() - r, HOLE_CENTER_Y - r, r * 2, r * 2);
            gc.setStroke(Color.web("#7d3cff"));
            gc.setLineWidth(4);
            gc.strokeOval(centerX() - r, HOLE_CENTER_Y - r, r * 2, r * 2);
        }
        if (fadeAlpha > 0.0) {
            gc.setFill(Color.rgb(0, 0, 0, fadeAlpha));
            gc.fillRect(0, 0, Balance.WORLD_WIDTH, Balance.WORLD_HEIGHT);
        }
    }
}
