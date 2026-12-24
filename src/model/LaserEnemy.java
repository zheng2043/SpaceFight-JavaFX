package model;

import engine.Balance;
import engine.BattleContext;
import engine.Difficulty;
import engine.SkinLibrary.Skin;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * Indestructible laser turret ship. Flies in, slides along the screen edge a bit (the whole squad
 * slides the same time), stops, shows a red aim line, fires one beam and leaves the way it came.
 * Ships from the top slide left/right, ships from the sides slide up/down.
 */
public class LaserEnemy extends Enemy {

    /** Where the ship is in its routine. */
    private enum State { ENTERING, SLIDING, AIMING, LEAVING }

    /** Which way it slides. */
    public enum Axis { HORIZONTAL, VERTICAL }

    private final double stationX;
    private final double stationY;
    private final double exitDirX;
    private final double exitDirY;
    private final double aimAngle;
    private final double warningSeconds;

    // sliding
    private final Axis slideAxis;
    private final int slideDirection;       // +1 or -1
    private final double slideSeconds;      // same for the whole squad
    private final double maxTravel;         // how far the squad can slide before it would leave the screen
    private double slideTimer = 0.0;
    private double travelled = 0.0;

    private State state = State.ENTERING;
    private BeamHazard beam;

    /**
     * startX/startY = where it enters (outside the screen), stationX/stationY = where it stops,
     * aimAngle = beam direction in radians (PI/2 = straight down)
     */
    public LaserEnemy(
            BattleContext ctx,
            double startX,
            double startY,
            double stationX,
            double stationY,
            double aimAngle,
            double warningSeconds,
            Axis slideAxis,
            int slideDirection,
            double slideSeconds,
            double maxTravel
    ) {
        super(ctx, startX, startY, 40, 40, 1, Balance.LASER_ENEMY_DAMAGE, 0);
        this.stationX = stationX;
        this.stationY = stationY;
        this.aimAngle = aimAngle;
        this.warningSeconds = warningSeconds;
        this.slideAxis = slideAxis;
        this.slideDirection = slideDirection;
        this.slideSeconds = slideSeconds;
        this.maxTravel = maxTravel;

        double dx = startX - stationX;
        double dy = startY - stationY;
        double len = Math.max(1.0, Math.hypot(dx, dy));
        this.exitDirX = dx / len;
        this.exitDirY = dy / len;
    }

    @Override
    public boolean isDamageable() {
        return false;
    }

    @Override
    public boolean isCollidable() {
        return false;
    }

    @Override
    protected void updateBehavior(double dt) {
        switch (state) {
            case ENTERING -> flyToStation(dt);
            case SLIDING -> slide(dt);
            case AIMING -> {
                if (beam != null && beam.isDone()) {
                    state = State.LEAVING;
                }
            }
            case LEAVING -> flyAway(dt);
        }
    }

    /** Flies from the edge to its parking spot. */
    private void flyToStation(double dt) {
        double dx = stationX - getX();
        double dy = stationY - getY();
        double dist = Math.hypot(dx, dy);
        double step = Balance.LASER_ENEMY_ENTRY_SPEED * dt;
        if (dist <= step) {
            setX(stationX);
            setY(stationY);
            state = State.SLIDING;
        } else {
            setX(getX() + dx / dist * step);
            setY(getY() + dy / dist * step);
        }
    }

    /** Moves along the edge. At the end it waits so the whole squad aims at the same moment. */
    private void slide(double dt) {
        slideTimer += dt;
        double step = Math.min(Balance.LASER_ENEMY_SLIDE_SPEED * dt, Math.max(0.0, maxTravel - travelled));
        travelled += step;
        if (slideAxis == Axis.HORIZONTAL) {
            setX(getX() + slideDirection * step);
        } else {
            setY(getY() + slideDirection * step);
        }
        if (slideTimer >= slideSeconds) {
            startAiming();
        }
    }

    /** Starts the red aim line (and the beam timer). */
    private void startAiming() {
        // Beam starts at the cannon tip, which points along the aim direction
        double tip = ctx.skins().has(Skin.ENEMY_LASER) ? Skin.ENEMY_LASER.muzzleOffsets()[0][1] : 0.0;
        double beamX = getX() + Math.cos(aimAngle) * tip;
        double beamY = getY() + Math.sin(aimAngle) * tip;
        beam = new BeamHazard(ctx, beamX, beamY, aimAngle, 0.0, Balance.LASER_BEAM_WIDTH,
                Balance.LASER_ENEMY_DAMAGE * Difficulty.enemyDamageScale(ctx.level()),
                warningSeconds, Balance.LASER_FIRE_SECONDS);
        ctx.spawnBeam(beam);
        state = State.AIMING;
    }

    /** Leaves the screen after firing. */
    private void flyAway(double dt) {
        setX(getX() + exitDirX * Balance.LASER_ENEMY_ENTRY_SPEED * dt);
        setY(getY() + exitDirY * Balance.LASER_ENEMY_ENTRY_SPEED * dt);
        if (getX() < -60 || getX() > worldWidth() + 60 || getY() < -60 || getY() > worldHeight() + 60) {
            setActive(false);
        }
    }

    @Override
    protected void drawBody(GraphicsContext gc) {
        gc.rotate(Math.toDegrees(aimAngle) - 90.0); // cannon points along the beam
        if (drawSkin(gc, Skin.ENEMY_LASER)) {
            return;
        }
        Color hull = flashTint(Color.web("#9b6bff"));
        fillBeveled(gc,
                new double[]{0, 14, 18, 8, -8, -18, -14},
                new double[]{18, 6, -10, -16, -16, -10, 6}, hull);

        boolean charging = state == State.AIMING;
        double glow = charging ? 0.5 + 0.5 * Math.sin(ctx.clock() * 18.0) : 0.3;
        gc.setFill(Color.web("#ff3b4f", 0.35 + 0.65 * glow));
        gc.fillOval(-6, 2, 12, 12);
        gc.setFill(Color.WHITE);
        gc.fillOval(-2, 6, 4, 4);
    }
}
