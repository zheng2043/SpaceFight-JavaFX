package model;

import engine.Balance;
import engine.BattleContext;
import engine.EffectPresets;
import engine.EffectSystem;
import engine.EffectSystem.EffectType;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * One bolt of the Laser Interceptor: a thin piercing line from the nose to the top bar.
 * Same width as a bullet, lives a split second and hits each enemy it crosses once.
 * Drawn with the smite lightning sprite.
 */
public class LaserShot extends Projectile {

    private double life = Balance.LASER_SHOT_SECONDS;

    /** muzzleY = where the bolt starts (the nose). */
    public LaserShot(BattleContext ctx, PlayerShip owner, double x, double muzzleY, double damage) {
        // hit box = the whole column from the muzzle to the top limit
        super(ctx, Faction.PLAYER, owner, x,
                (muzzleY + Balance.LASER_TOP_LIMIT) * 0.5, Balance.LASER_SHOT_WIDTH,
                Math.max(20.0, muzzleY - Balance.LASER_TOP_LIMIT), damage);
    }

    @Override
    public boolean isPiercing() {
        return true;
    }

    @Override
    public void update(double dt) {
        life -= dt;
        if (life <= 0) {
            setActive(false);
        }
    }

    /**
     * smite.png is a strike from above (thin bolt, flash at the impact point at sheet pos 111,145).
     * Here it's flipped so the bolt starts at the ship and the flash is at the top. The bolt part
     * is tiled to the beam length, the flash keeps its shape (a bit smaller so it doesn't cover the screen).
     */
    @Override
    protected void drawBody(GraphicsContext gc) {
        EffectSystem fx = ctx.effects();
        double length = getHeight();
        double progress = 1.0 - Math.max(0.0, life) / Balance.LASER_SHOT_SECONDS;

        if (!fx.hasSprite(EffectType.SMITE_ELECTRIC)) {
            gc.setFill(Color.WHITE);
            gc.fillRect(-getWidth() * 0.25, -length * 0.5, getWidth() * 0.5, length);
            return;
        }
        int frames = EffectPresets.SMITE_BOLT_LAST_FRAME - EffectPresets.SMITE_BOLT_FIRST_FRAME + 1;
        int frame = EffectPresets.SMITE_BOLT_FIRST_FRAME + Math.min(frames - 1, (int) (progress * frames));

        double flashScale = 0.35;
        double boltWidth = 22.0;                      // lightning strip, a bit wider than the hit box so it reads well
        double tile = 55.0;                           // plain bolt part of the sheet (rows 5-60), repeated not stretched

        gc.translate(0, -length * 0.5);               // top end = impact point
        gc.rotate(180.0);                             // sheet's "up" now points down to the ship
        double impactTop = (80 - 145) * flashScale;   // where the flash starts (sprite-local y)
        for (int pass = 0; pass < 2; pass++) {        // drawn twice: the sprite line is made of fine dots, this makes it brighter
            for (double y = impactTop; y > -length; y -= tile) {
                double h = Math.min(tile, y + length);
                fx.drawFrameSlice(gc, EffectType.SMITE_ELECTRIC, frame, 96, 60 - h, 32, h,
                        -boltWidth * 0.5, y - h, boltWidth, h, 1.0);
            }
        }
        fx.drawFrameSlice(gc, EffectType.SMITE_ELECTRIC, frame, 0, 80, 224, 96,
                -111 * flashScale, impactTop, 224 * flashScale, 96 * flashScale, 1.0);
    }
}
