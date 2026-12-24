package model;

import engine.BattleContext;
import engine.EffectPresets;
import engine.EffectSystem.EffectType;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/** Small missile that curves toward the nearest enemy. Used by cannon splits and a skill. */
public class HomingMissile extends Projectile {

    private static final double SPEED = 380.0;
    private static final double TURN_RATE = 7.0;     // radians/sec
    private static final double LIFETIME = 3.5;
    private static final double RETARGET_INTERVAL = 0.12;

    private Enemy target;
    private double retargetTimer = 0.0;

    public HomingMissile(
            BattleContext ctx,
            PlayerShip owner,
            double x,
            double y,
            double angleRad,
            double damage
    ) {
        super(ctx, Faction.PLAYER, owner, x, y, 10, 10, damage);
        setVx(Math.cos(angleRad) * SPEED);
        setVy(Math.sin(angleRad) * SPEED);
    }

    @Override
    protected void steer(double dt) {
        if (getAge() > LIFETIME) {
            setActive(false);
            return;
        }
        retargetTimer -= dt;
        if (target == null || !target.isActive() || !target.isDamageable() || retargetTimer <= 0) {
            target = ctx.nearestTarget(getX(), getY());
            retargetTimer = RETARGET_INTERVAL;
        }
        if (target == null) {
            return;
        }

        double current = Math.atan2(getVy(), getVx());
        double desired = Math.atan2(target.getY() - getY(), target.getX() - getX());
        double diff = Math.atan2(Math.sin(desired - current), Math.cos(desired - current)); // wrap angle to -PI..PI so it turns the short way
        double turn = Math.max(-TURN_RATE * dt, Math.min(TURN_RATE * dt, diff));
        setVx(Math.cos(current + turn) * SPEED);
        setVy(Math.sin(current + turn) * SPEED);
    }

    @Override
    public void onImpact(double hitX, double hitY) {
        EffectPresets.miniImpact(ctx.effects(), hitX, hitY);
    }

    @Override
    protected void drawBody(GraphicsContext gc) {
        // the sprite sheets are scripted animations, not flying sprites,
        // so the body is a little rocket (points right = flight angle)
        double rotation = Math.atan2(getVy(), getVx());
        int frame = ctx.effects().frameAt(EffectType.ROCKET, ctx.clock());
        if (ctx.effects().drawFrame(gc, EffectType.ROCKET, frame, 0, 0, 0.28, 0.28, rotation, 1.0)) {
            return;
        }
        gc.setFill(Color.web("#ff7a33", 0.4));
        gc.fillOval(-7, -7, 14, 14);
        gc.setFill(Color.web("#ffb347"));
        gc.fillOval(-4, -4, 8, 8);
    }
}
