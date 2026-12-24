package model;

import engine.Balance;
import engine.BattleContext;
import engine.EffectSystem.EffectType;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * Stuff to collect: health packs and mana stars stay where the enemy died, shields drift down
 * slowly and vanish off screen.
 */
public class PickupItem extends GameEntity {

    /** What the pickup gives. */
    public enum Type { HEART, POWER_STAR, SHIELD }

    private final BattleContext ctx;
    private final Type type;
    private final double value;     // HP for hearts, mana for stars, defense for shields
    private double age = 0.0;

    /** Generic constructor, usually use the helpers below. */
    public PickupItem(BattleContext ctx, Type type, double x, double y, double value) {
        super(x, y, 28, 28, 1);
        this.ctx = ctx;
        this.type = type;
        this.value = value;
        if (type == Type.SHIELD) {
            setVy(Balance.SHIELD_FALL_SPEED);
        }
    }

    /** Health pack. */
    public static PickupItem heart(BattleContext ctx, double x, double y) {
        return new PickupItem(ctx, Type.HEART, x, y, Balance.HEART_HEAL);
    }

    /** Mana star. */
    public static PickupItem manaStar(BattleContext ctx, double x, double y) {
        return new PickupItem(ctx, Type.POWER_STAR, x, y, Balance.MANA_PACK_AMOUNT);
    }

    /** Shield with random defense 10-30. */
    public static PickupItem shield(BattleContext ctx, double x, double y) {
        int defense = Balance.SHIELD_MIN_DEFENSE
                + ctx.random().nextInt(Balance.SHIELD_MAX_DEFENSE - Balance.SHIELD_MIN_DEFENSE + 1);
        return new PickupItem(ctx, Type.SHIELD, x, y, defense);
    }

    @Override
    public void update(double dt) {
        age += dt;
        updateFeedback(dt);
        setY(getY() + getVy() * dt);

        boolean stationary = type != Type.SHIELD;
        if (stationary && age > Balance.PICKUP_LIFETIME_SECONDS) {
            setActive(false);
        }
        if (getY() > Balance.WORLD_HEIGHT + 30) {
            setActive(false);
        }
    }

    /** Gives the reward to the ship (hearts and stars arrive with a flying effect). */
    public void applyTo(PlayerShip player) {
        switch (type) {
            case HEART -> player.heal(value);
            case POWER_STAR -> player.restoreMana((int) value);
            case SHIELD -> player.addDefense((int) value);
        }
    }

    public Type getType() { return type; }
    public double getValue() { return value; }

    @Override
    protected void drawBody(GraphicsContext gc) {
        // blinks for the last 4 s if it just sits there
        boolean stationary = type != Type.SHIELD;
        double remaining = Balance.PICKUP_LIFETIME_SECONDS - age;
        if (stationary && remaining < 4.0 && ((int) (age * 8)) % 2 == 0) {
            gc.setGlobalAlpha(0.35);
        }

        EffectType sprite = switch (type) {
            case HEART -> EffectType.HEART_PICKUP;
            case POWER_STAR -> EffectType.POWER_STAR;
            case SHIELD -> EffectType.ARCANE_ORB;
        };
        double scale = switch (type) {
            case SHIELD -> 0.5;       // arcane-orb is about 70 px wide
            case POWER_STAR -> 0.65;
            case HEART -> 0.9;
        };
        if (ctx.effects().drawLooping(gc, sprite, ctx.clock(), 0, 0, scale, scale, 1.0)) {
            return;
        }

        // Simple shapes so pickups are readable even without sprites
        switch (type) {
            case HEART -> {
                gc.setFill(Color.web("#ff4d6d"));
                gc.fillRect(-9, -9, 18, 18);
                gc.setFill(Color.WHITE);
                gc.fillRect(-2, -6, 4, 12);
                gc.fillRect(-6, -2, 12, 4);
            }
            case POWER_STAR -> {
                gc.setFill(Color.web("#5cc8ff"));
                gc.fillPolygon(new double[]{0, 5, 12, 6, 8, 0, -8, -6, -12, -5},
                        new double[]{-12, -4, -3, 3, 11, 6, 11, 3, -3, -4}, 10);
            }
            case SHIELD -> {
                gc.setFill(Color.web("#4da3ff", 0.35));
                gc.fillOval(-13, -13, 26, 26);
                gc.setStroke(Color.web("#bfe3ff"));
                gc.setLineWidth(2);
                gc.strokeOval(-11, -11, 22, 22);
            }
        }
    }
}
