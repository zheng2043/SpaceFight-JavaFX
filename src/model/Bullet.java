package model;

import engine.BattleContext;
import engine.EffectSystem.EffectType;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/** A plain straight bullet. The standard fighter and most enemies use it. */
public class Bullet extends Projectile {

    /** Default hit box of an enemy bullet (was 10, a bit smaller now so there are more gaps). */
    public static final double DEFAULT_ENEMY_SIZE = 8.0;

    private final Color color;
    private final double size;

    public Bullet(
            BattleContext ctx,
            Faction faction,
            PlayerShip owner,
            double x,
            double y,
            double vx,
            double vy,
            double damage,
            Color color
    ) {
        this(ctx, faction, owner, x, y, vx, vy, damage, color, DEFAULT_ENEMY_SIZE);
    }

    /** Same, but the size of an enemy bullet (hit box in px) can be chosen. Player bullets ignore it. */
    public Bullet(
            BattleContext ctx,
            Faction faction,
            PlayerShip owner,
            double x,
            double y,
            double vx,
            double vy,
            double damage,
            Color color,
            double size
    ) {
        super(ctx, faction, owner, x, y,
                faction == Faction.PLAYER ? 6 : size,
                faction == Faction.PLAYER ? 20 : size,
                damage);
        setVx(vx);
        setVy(vy);
        this.color = color;
        this.size = size;
    }

    @Override
    protected void drawBody(GraphicsContext gc) {
        if (getFaction() == Faction.PLAYER) {
            // bullet-tracer.png points RIGHT, head on the right end, so
            // rotation = flight direction (an upward bullet is rotated -90 degrees)
            double rotation = Math.atan2(getVy(), getVx());
            int frame = ctx.effects().frameAt(EffectType.BULLET_TRACER, ctx.clock());
            if (ctx.effects().drawFrame(gc, EffectType.BULLET_TRACER, frame, 0, 0, 0.55, 0.55, rotation, 1.0)) {
                return;
            }
            // fallback: short glowing tracer
            gc.setFill(color.deriveColor(0, 1, 1, 0.35));
            gc.fillRect(-3, -10, 6, 30);
            gc.setFill(color);
            gc.fillRect(-2, -10, 4, 20);
            return;
        }
        // enemy bullet: round glowing orb
        double k = size / 10.0;      // everything below was drawn for a size 10 bullet
        gc.setFill(color.deriveColor(0, 1, 1, 0.35));
        gc.fillOval(-9 * k, -9 * k, 18 * k, 18 * k);
        gc.setFill(color);
        gc.fillOval(-5 * k, -5 * k, 10 * k, 10 * k);
        gc.setFill(Color.WHITE);
        gc.fillOval(-2 * k, -2 * k, 4 * k, 4 * k);
    }
}
