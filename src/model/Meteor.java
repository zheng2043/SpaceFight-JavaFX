package model;

import engine.Balance;
import engine.BattleContext;
import engine.Difficulty;
import engine.EffectSystem.EffectType;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/** Falling fireball: one bullet breaks it, hurts a little, never drops loot. */
public class Meteor extends Enemy {

    private double age = 0.0;
    private final double fallSpeed;
    private final double drift;

    /** Spawns above the screen at x. */
    public Meteor(BattleContext ctx, double x) {
        super(ctx, x, -30, 32, 32, Balance.METEOR_HP, Balance.METEOR_DAMAGE, Balance.METEOR_SCORE);
        this.fallSpeed = Difficulty.meteorFallSpeed(ctx.score());
        this.drift = (ctx.random().nextDouble() - 0.5) * 50.0;
    }

    @Override
    protected void updateBehavior(double dt) {
        age += dt;
        setY(getY() + fallSpeed * dt);
        setX(getX() + drift * dt);
        despawnBelow(worldHeight() + 40);
    }

    @Override
    protected void drawBody(GraphicsContext gc) {
        // fireball.png points right with the flame tail on the left: rotate along the fall direction
        double rotation = Math.atan2(fallSpeed, drift);
        int frame = ctx.effects().frameAt(EffectType.FIREBALL, ctx.clock() + age);
        if (ctx.effects().drawFrame(gc, EffectType.FIREBALL, frame, 0, 0, 0.6, 0.6, rotation, 1.0)) {
            if (isFlashing()) {
                gc.setFill(Color.rgb(255, 255, 255, 0.6));
                gc.fillOval(-8, -8, 16, 16);
            }
            return;
        }

        // no png: tumbling rock
        int tumble = (int) (age * 8.0) % Balance.METEOR_TUMBLE_FRAMES;
        gc.rotate(tumble * (360.0 / Balance.METEOR_TUMBLE_FRAMES));
        Color base = flashTint(Color.web("#8a7a6a"));
        fillBeveled(gc,
                new double[]{-4, 8, 16, 12, 4, -8, -16, -14},
                new double[]{-16, -14, -2, 10, 16, 14, 4, -8}, base);
    }
}
