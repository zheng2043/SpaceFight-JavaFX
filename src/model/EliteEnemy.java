package model;

import engine.Balance;
import engine.BattleContext;
import engine.Difficulty;
import engine.SkinLibrary.Skin;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * Eye-catching elite ship. Strafes and shoots for 12-18 s, then rams the player 2^stage times
 * (capped), and finally dashes away.
 */
public class EliteEnemy extends Enemy {

    @Override
    public boolean isElite() {
        return true;
    }


    /** Where the elite is in its routine. */
    private enum State { ENTERING, SHOOTING, TRACKING, LOCKING, DIVING, RETURNING, LEAVING }

    private static final double HOVER_Y = 110.0;
    private static final double TRACK_SPEED = 380.0;
    private static final double ALIGN_TOLERANCE = 24.0;
    private static final double STRAFE_CENTER = Balance.WORLD_WIDTH * 0.5;
    private static final double STRAFE_AMPLITUDE = 300.0;

    private State state = State.ENTERING;
    private final double lifetime;
    private final int totalRams;
    private int ramsDone = 0;

    private double age = 0.0;
    private double strafePhase = 0.0;      // where on the left-right swing the elite is (so it never jumps)
    private double shotTimer = 1.0;
    private double stateTimer = 0.0;

    /** Comes in from the top at x. */
    public EliteEnemy(BattleContext ctx, double x) {
        super(ctx, x, -70, 66, 52, Difficulty.eliteHp(ctx.level()), Balance.ELITE_RAM_DAMAGE, Balance.ELITE_SCORE);
        this.lifetime = Balance.ELITE_MIN_LIFETIME
                + ctx.random().nextDouble() * (Balance.ELITE_MAX_LIFETIME - Balance.ELITE_MIN_LIFETIME);
        this.totalRams = Difficulty.eliteRamCount(ctx.level());
    }

    @Override
    public boolean diesOnContact() {
        return false;
    }

    @Override
    public boolean usesCoinReward() {
        return true;
    }

    @Override
    protected void updateBehavior(double dt) {
        switch (state) {
            case ENTERING -> enter(dt);
            case SHOOTING -> shootAndStrafe(dt);
            case TRACKING -> trackPlayer(dt);
            case LOCKING -> lockOn(dt);
            case DIVING -> dive(dt);
            case RETURNING -> returnToTop(dt);
            case LEAVING -> leave(dt);
        }
    }

    /** Flies in from above. */
    private void enter(double dt) {
        setY(getY() + 200 * dt);
        if (getY() >= HOVER_Y) {
            setY(HOVER_Y);
            // start the swing exactly where the elite is now (it used to jump to the middle)
            double ratio = (getX() - STRAFE_CENTER) / STRAFE_AMPLITUDE;
            strafePhase = Math.asin(Math.max(-0.95, Math.min(0.95, ratio)));
            state = State.SHOOTING;
        }
    }

    /** Phase 1: swing left and right, firing bullet spreads. */
    private void shootAndStrafe(double dt) {
        age += dt;
        setX(STRAFE_CENTER + STRAFE_AMPLITUDE * Math.sin(strafePhase + age * 0.8));

        shotTimer -= dt;
        if (shotTimer <= 0) {
            shotTimer = 0.9;
            PlayerShip target = ctx.nearestPlayer(getX(), getY());
            double center = target == null ? Math.PI / 2 : Math.atan2(target.getY() - getY(), target.getX() - getX());
            for (int i = -1; i <= 1; i++) {
                shootAngle(center + i * 0.22, 300, Balance.ELITE_BULLET_DAMAGE, Color.web("#ffd24d"));
            }
            flashMuzzles(Skin.ENEMY_ELITE, center, 0.45, 0, 1, 2);
        }
        if (age >= lifetime) {
            nextAfterShooting();
        }
    }

    /** Goes to the rams, or leaves if it has none left. */
    private void nextAfterShooting() {
        if (totalRams > 0) {
            beginTracking();
        } else {
            state = State.LEAVING;
        }
    }

    /** Starts the next ram. */
    private void beginTracking() {
        state = State.TRACKING;
        stateTimer = 0.0;
    }

    /** Ram step 1: slide above the player and hold that line for 3 s. */
    private void trackPlayer(double dt) {
        PlayerShip target = ctx.nearestPlayer(getX(), getY());
        if (target == null) {
            return;
        }
        double dx = target.getX() - getX();
        double step = TRACK_SPEED * dt;
        setX(getX() + Math.max(-step, Math.min(step, dx)));
        if (Math.abs(dx) < ALIGN_TOLERANCE) {
            stateTimer += dt;
        }
        if (stateTimer >= Balance.ELITE_FOLLOW_SECONDS) {
            state = State.LOCKING;
            stateTimer = 0.0;
        }
    }

    /** Ram step 2: tiny pause (about 3 frames) before the dive. */
    private void lockOn(double dt) {
        stateTimer += dt;
        if (stateTimer >= Balance.ELITE_LOCK_SECONDS) {
            state = State.DIVING;
        }
    }

    /** Dives straight down at high speed. */
    private void dive(double dt) {
        setY(getY() + Balance.ELITE_DIVE_SPEED * dt);
        if (getY() >= worldHeight() - 30) {
            state = State.RETURNING;
        }
    }

    /** Goes back up after a ram. */
    private void returnToTop(double dt) {
        setY(getY() - 480 * dt);
        if (getY() <= HOVER_Y) {
            setY(HOVER_Y);
            ramsDone++;
            if (ramsDone >= totalRams) {
                state = State.LEAVING;
            } else {
                beginTracking();
            }
        }
    }

    /** Final dash: shoots off the top of the screen. */
    private void leave(double dt) {
        setY(getY() - 720 * dt);
        if (getY() < -80) {
            setActive(false);
        }
    }

    /** Loot: a health pack, a mana star and always one shield with random defense. */
    @Override
    public void onKilled() {
        ctx.spawnPickup(PickupItem.heart(ctx, getX() - 36, getY()));
        ctx.spawnPickup(PickupItem.manaStar(ctx, getX() + 36, getY()));
        ctx.spawnPickup(PickupItem.shield(ctx, getX(), getY() - 10));
    }

    @Override
    protected void drawBody(GraphicsContext gc) {
        if (drawSkin(gc, Skin.ENEMY_ELITE)) {
            drawHealthBar(gc, 34, -48);
            return;
        }
        Color hull = flashTint(Color.web("#e0455f"));
        fillBeveled(gc,
                new double[]{0, 18, 29, 20, 8, 0, -8, -20, -29, -18},
                new double[]{23, 10, -2, -18, -23, -14, -23, -18, -2, 10}, hull);

        // gold armor stripes so it's easy to spot
        gc.setFill(flashTint(Color.web("#ffd24d")));
        gc.fillRect(-20, -6, 40, 5);
        gc.fillRect(-4, -18, 8, 20);

        boolean warning = state == State.TRACKING && stateTimer > Balance.ELITE_FOLLOW_SECONDS * 0.6;
        gc.setFill(warning ? Color.web("#ff2d2d") : Color.web("#2a1020"));
        gc.fillRect(-9, 4, 18, 7);

        drawHealthBar(gc, 28, -34);
    }
}
