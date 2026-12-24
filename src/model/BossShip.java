package model;

import engine.Balance;
import engine.BattleContext;
import engine.Difficulty;
import engine.EffectSystem.EffectType;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.paint.Color;

/**
 * Base class of every stage boss. Handles the entrance (slides in, can't be hurt), then loops
 * through its attack patterns. A concrete boss only says how many patterns it has, how long
 * they are and what they shoot. The bosses live in StageBosses.
 */
public abstract class BossShip extends Enemy {

    /** Sliding in, or fighting. */
    private enum State { ENTERING, FIGHTING, RESTING }

    private static final ColorAdjust HIT_BRIGHTEN = new ColorAdjust(0.0, -0.3, 0.75, 0.0);
    private static final double ENTER_SPEED = 65.0;

    protected final int level;
    private final double fightY;
    private State state = State.ENTERING;
    private int patternIndex = 0;
    private double patternTimer = 0.0;

    /** Starts above the screen; fightY is where it stops to fight. */
    protected BossShip(BattleContext ctx, int level, double width, double height, double fightY) {
        super(ctx, Balance.WORLD_WIDTH * 0.5, -(height * 0.5 + 80), width, height,
                Difficulty.bossHp(level), 20.0, Balance.BOSS_SCORE);
        this.level = level;
        this.fightY = fightY;
    }

    // -------------------------------------------------- hooks for the subclasses

    /** How many attacks this boss has (they loop). */
    protected abstract int patternCount();

    /** From stage 4 on (second lap) bosses get combo attacks: two skills at the same time. */
    protected boolean isVeteran() {
        return level >= 4;
    }

    /** How long one attack lasts (seconds). */
    protected abstract double patternDuration(int pattern);

    /** Called once when an attack starts (reset timers, pick directions, summon helpers...). */
    protected abstract void onPatternStart(int pattern);

    /** Called every frame during an attack. patternTime = seconds since it started. */
    protected abstract void runPattern(int pattern, double patternTime, double dt);

    // ------------------------------------------------------------ flags

    @Override
    public boolean isBoss() {
        return true;
    }

    @Override
    public boolean diesOnContact() {
        return false;
    }

    @Override
    public boolean usesCoinReward() {
        return true;
    }

    /** Can't be hurt while it's still sliding in. */
    @Override
    public boolean isDamageable() {
        return state != State.ENTERING;
    }

    /** True once the entrance is over and the real fight is on. */
    public boolean isFightStarted() {
        return state != State.ENTERING;
    }

    /** Health from 0 to 1 (the HUD bar uses it). */
    public double getHpRatio() {
        return Math.max(0.0, getHp() / getMaxHp());
    }

    /** Second half of the fight: faster and meaner. */
    protected boolean isEnraged() {
        return getHpRatio() < 0.5;
    }

    /**
     * Timer multiplier (smaller = faster): under half health everything is 30% faster,
     * and every full round of the three bosses adds 12% (max +80%) on top.
     */
    protected double enrage() {
        return (isEnraged() ? 0.7 : 1.0) / attackSpeed();
    }

    /** 1.0 in the first round of bosses, then +12% attack speed per round, max 1.8. */
    protected double attackSpeed() {
        return Math.min(1.8, 1.0 + 0.12 * ((level - 1) / 3));
    }

    /** How long the boss catches its breath between two attacks (player's time to shoot it). */
    protected double restSeconds() {
        return 1.6 / attackSpeed();
    }

    /** Called every frame of the breather. Default: nothing. Bosses use it for gentle single shots. */
    protected void runRest(double restTime, double dt) {
    }

    // ----------------------------------------------------------- behavior

    @Override
    protected void updateBehavior(double dt) {
        if (state == State.ENTERING) {
            setY(getY() + ENTER_SPEED * dt);
            if (getY() >= fightY) {
                setY(fightY);
                state = State.FIGHTING;
                onPatternStart(patternIndex);
            }
            return;
        }

        patternTimer += dt;
        if (state == State.RESTING) {
            runRest(patternTimer, dt);
            if (patternTimer >= restSeconds()) {
                state = State.FIGHTING;
                patternIndex = (patternIndex + 1) % patternCount();
                patternTimer = 0.0;
                onPatternStart(patternIndex);
            }
            return;
        }
        runPattern(patternIndex, patternTimer, dt);
        if (patternTimer >= patternDuration(patternIndex)) {
            state = State.RESTING;       // short breather before the next attack
            patternTimer = 0.0;
        }
    }

    // ---------------------------------------------------------- drawing

    /** Draws an animated sheet at the body center, brighter while the boss is being hit. */
    protected void drawSheet(GraphicsContext gc, EffectType sheet, double scale, Color fallback) {
        if (isFlashing()) {
            gc.setEffect(HIT_BRIGHTEN);
        }
        boolean drawn = ctx.effects().drawLooping(gc, sheet, ctx.clock(), 0, 0, scale, scale, 1.0);
        gc.setEffect(null);
        if (!drawn) {
            gc.setFill(flashTint(fallback));
            gc.fillOval(-getWidth() / 2, -getHeight() / 2, getWidth(), getHeight());
        }
    }
}
