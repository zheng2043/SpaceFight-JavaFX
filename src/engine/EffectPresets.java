package engine;

import engine.EffectSystem.ActiveEffect;
import engine.EffectSystem.EffectType;
import model.GameEntity;

/**
 * One place that answers "which effect, which frames, where, why". Game code never picks
 * frame numbers itself, it calls one of these.
 *
 * Frame numbers come from looking at every sheet (JSON has the totals). Weapon sheets
 * all point RIGHT, so anything flying up gets rotated by -90 degrees.
 */
public final class EffectPresets {

    private static final double UP = -Math.PI / 2.0;

    /** Static helper, no instances. */
    private EffectPresets() {
    }

    /**
     * small-explosion (163 frames, 12x14): enemy / meteor / player explosion.
     * Frames 0-45 have the fireball and first smoke, the rest is just fading smoke.
     * Pivot is at the base of the blast. Scale: grunt 0.7, elite 1.1, boss 2.0.
     */
    public static void explosion(EffectSystem fx, double x, double y, double scale) {
        fx.spawnRange(EffectType.SMALL_EXPLOSION, x, y, scale, scale, 0, 45, false, 0.03, null);
    }

    /** hit-spark: sparks where a bullet hits an enemy (kept from the old version). */
    public static void hitSpark(EffectSystem fx, double x, double y, double scale) {
        fx.spawn(EffectType.HIT_SPARK, x, y, scale, scale);
    }

    /**
     * muzzle-smg (30 frames, 5x6): flash at each gun of the Standard Fighter.
     * Frames 0-11, rotated to point up. Glued to the gun, so it moves with the ship
     * (bullets already flying don't).
     */
    public static void muzzleSmg(EffectSystem fx, GameEntity owner, double offsetX, double offsetY) {
        ActiveEffect e = fx.spawnRange(EffectType.MUZZLE_SMG, owner.getX() + offsetX, owner.getY() + offsetY,
                0.5, 0.5, 0, 11, false, 0.022, null);
        e.rotationRad = UP;
        attach(e, owner, offsetX, offsetY, 12);
    }

    /**
     * cannonball (115 frames, 9x13): blast + smoke at each cannon of the Artillery ship, frames 0-30.
     * The flash (first 8 frames) follows the cannon, the smoke stays behind.
     */
    public static void cannonFire(EffectSystem fx, GameEntity owner, double offsetX, double offsetY) {
        ActiveEffect e = fx.spawnRange(EffectType.CANNONBALL, owner.getX() + offsetX, owner.getY() + offsetY,
                0.32, 0.32, 0, 30, false, 0.026, null);
        e.rotationRad = UP;
        attach(e, owner, offsetX, offsetY, 8);
    }

    /** Keeps a short effect glued to a gun on a moving entity. */
    private static void attach(ActiveEffect effect, GameEntity owner, double offsetX, double offsetY, int untilFrame) {
        effect.follow(() -> owner.getX() + offsetX, () -> owner.getY() + offsetY, untilFrame);
    }

    /**
     * homing-missile (115 frames, 9x13): the sheet is a scripted launch + arc + impact,
     * so we only use the impact: frames 37-72 when a mini missile hits something.
     */
    public static void miniImpact(EffectSystem fx, double x, double y) {
        fx.spawnRange(EffectType.HOMING_MISSILE, x, y, 0.4, 0.4, 37, 72, false, 0.03, null);
    }

    /**
     * arcane-missiles (54 frames, 6x9): cast effect of the Missile Swarm skill,
     * streaks fanning out of the ship. Frames 0-24, rotated up.
     */
    public static void missileSwarmCast(EffectSystem fx, double x, double y) {
        ActiveEffect e = fx.spawnRange(EffectType.ARCANE_MISSILES, x, y, 0.7, 0.7, 0, 24, false, 0.03, null);
        e.rotationRad = UP;
    }

    /**
     * parry (31 frames, 5x7): bullet bounces off something it can't hurt (laser ships,
     * boss that's still arriving, invulnerable player). Frames 0-20.
     */
    public static void parry(EffectSystem fx, double x, double y, double scale) {
        fx.spawnRange(EffectType.PARRY, x, y, scale, scale, 0, 20, false, 0.025, null);
    }

    /**
     * coin-drop (91 frames, 8x12): coins burst out of a dead elite/boss. Frames 0-45;
     * the score is paid when the animation ends.
     */
    public static void coinBurst(EffectSystem fx, double x, double y, double scale, Runnable onDone) {
        fx.spawnRange(EffectType.COIN_DROP, x, y, scale, scale, 0, 45, false, 0.03, e -> onDone.run());
    }

    /**
     * countdown (94 frames, 10x10): "3" 0-19, "2" 20-39, "1" 40-56, "GO!" 57-84.
     * Numbers (frames 0-60) are stretched over the given seconds, then the rest of "GO!"
     * plays at normal speed while the game is already running.
     */
    public static void countdown(EffectSystem fx, double x, double y, double scale, double seconds) {
        fx.spawnRange(EffectType.COUNTDOWN, x, y, scale, scale, 0, 60, false, seconds / 61.0, done ->
                fx.spawnRange(EffectType.COUNTDOWN, x, y, scale, scale, 61, 84, false, 0.033, null));
    }

    /**
     * smite (85 frames, 9x10, electric palette): the Laser Interceptor's bolt, drawn by LaserShot.
     * Frames 17-27 are the lightning line + impact flash, impact point is (111, 145).
     * (The fat "falling head" frames 15-16 are skipped.)
     */
    public static final int SMITE_BOLT_FIRST_FRAME = 17;
    public static final int SMITE_BOLT_LAST_FRAME = 27;

    /**
     * muzzle-smg flash at an enemy gun shooting toward angleRad (sheet points right, so
     * rotation = shooting direction). Follows the enemy while it plays.
     */
    public static void muzzleFlash(EffectSystem fx, GameEntity owner, double offsetX, double offsetY,
                                   double angleRad, double scale) {
        ActiveEffect e = fx.spawnRange(EffectType.MUZZLE_SMG, owner.getX() + offsetX, owner.getY() + offsetY,
                scale, scale, 0, 11, false, 0.022, null);
        e.rotationRad = angleRad;
        attach(e, owner, offsetX, offsetY, 12);
    }

    /** Energy flash at the Laser Interceptor's emitter: the star part of parry.png (frames 0-2). */
    public static void laserMuzzle(EffectSystem fx, GameEntity owner, double offsetX, double offsetY) {
        ActiveEffect e = fx.spawnRange(EffectType.PARRY, owner.getX() + offsetX, owner.getY() + offsetY,
                0.4, 0.4, 0, 2, false, 0.03, null);
        attach(e, owner, offsetX, offsetY, 3);
    }
}
