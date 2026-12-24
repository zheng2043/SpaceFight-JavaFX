package model;

import engine.Balance;
import engine.BattleContext;
import engine.EffectPresets;
import engine.EffectSystem.EffectType;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * Artillery ship's heavy shell. When it hits an enemy it has a 1 in 3 chance to split into five
 * homing minis (a shell that misses everything just flies away).
 */
public class CannonShell extends Projectile {

    /** Flies straight up from the cannon. */
    public CannonShell(BattleContext ctx, PlayerShip owner, double x, double y, double damage) {
        super(ctx, Faction.PLAYER, owner, x, y, 12, 24, damage);
        setVy(-Balance.CANNON_SPEED);
    }

    /** Only splits when it hits an enemy, and only 1 time in 3. Otherwise it's just used up. */
    @Override
    public void onImpact(double hitX, double hitY) {
        if (ctx.random().nextDouble() >= Balance.CANNON_SPLIT_CHANCE) {
            return;
        }
        double base = ctx.random().nextDouble() * Math.PI * 2.0;
        double step = Math.PI * 2.0 / Balance.CANNON_SPLIT_COUNT;
        split(hitX, hitY, base, step);
    }

    /** Spawns the five mini missiles in a fan. */
    private void split(double x, double y, double firstAngle, double angleStep) {
        EffectPresets.explosion(ctx.effects(), x, y, 0.45);
        double miniDamage = getDamage();   // same damage as the shell (no cut)
        for (int i = 0; i < Balance.CANNON_SPLIT_COUNT; i++) {
            ctx.spawnProjectile(new HomingMissile(
                    ctx, getOwner(), x, y, firstAngle + i * angleStep, miniDamage));
        }
    }

    @Override
    protected void drawBody(GraphicsContext gc) {
        // rocket.png points right: rotate to the flight direction (straight up = -90 degrees)
        int frame = ctx.effects().frameAt(EffectType.ROCKET, ctx.clock());
        double rotation = Math.atan2(getVy(), getVx());
        if (ctx.effects().drawFrame(gc, EffectType.ROCKET, frame, 0, 0, 0.5, 0.5, rotation, 1.0)) {
            return;
        }
        gc.setFill(Color.web("#ff8a3d", 0.35));
        gc.fillOval(-9, -12, 18, 30);
        gc.setFill(Color.web("#ffb347"));
        gc.fillRoundRect(-5, -12, 10, 24, 6, 6);
        gc.setFill(Color.WHITE);
        gc.fillRect(-2, -10, 4, 6);
    }
}
