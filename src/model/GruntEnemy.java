package model;

import engine.Balance;
import engine.BattleContext;
import engine.Difficulty;
import engine.SkinLibrary.Skin;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * The basic ship. Falls alone (and starts shooting later in the game) or is one link of an
 * S-shaped snake formation (those never shoot).
 */
public class GruntEnemy extends Enemy {

    /** Alone, or part of a snake. */
    public enum Formation { SOLO, SNAKE }

    private static final double SNAKE_AMPLITUDE = 120.0;

    private final Formation formation;
    private final double baseX;
    private final double fallSpeed;       // snake link: speed of the whole formation
    private final double snakeFrequency;  // radians/sec, keeps the S the same length at any speed
    private double age = 0.0;

    // solo shooting
    private int shotsLeft;
    private double shotTimer;

    /** Private, use solo() or snakeLink(). */
    private GruntEnemy(BattleContext ctx, Formation formation, double x, double fallSpeed, int shots) {
        super(ctx, x, -30, 38, 34, Balance.GRUNT_HP * Difficulty.enemyHpScale(ctx.level()), Balance.GRUNT_DAMAGE,
                formation == Formation.SNAKE ? Balance.SNAKE_SCORE : Balance.GRUNT_SCORE);
        this.formation = formation;
        this.baseX = x;
        this.fallSpeed = fallSpeed;
        this.snakeFrequency = 2.0 * Math.PI * fallSpeed / Balance.SNAKE_WAVELENGTH;
        this.shotsLeft = shots;
        this.shotTimer = 0.7 + ctx.random().nextDouble() * 0.9;
    }

    /** A lone grunt. Shoots or not depending on the score. */
    public static GruntEnemy solo(BattleContext ctx, double x) {
        boolean shooter = ctx.random().nextDouble() < Difficulty.gruntShootChance(ctx.score());
        int shots = shooter ? 1 + ctx.random().nextInt(2) : 0;
        return new GruntEnemy(ctx, Formation.SOLO, x, Difficulty.gruntFallSpeed(ctx.score()), shots);
    }

    /** One link of a snake. All links follow the same path, spawned one after another. */
    public static GruntEnemy snakeLink(BattleContext ctx, double pathCenterX, double speed) {
        return new GruntEnemy(ctx, Formation.SNAKE, pathCenterX, speed, 0);
    }

    /** Solo or snake? */
    public Formation getFormation() {
        return formation;
    }

    @Override
    protected void updateBehavior(double dt) {
        age += dt;
        if (formation == Formation.SNAKE) {
            setX(baseX + SNAKE_AMPLITUDE * Math.sin(age * snakeFrequency));
            setY(-24 + fallSpeed * age);
        } else {
            setY(getY() + fallSpeed * dt);
            updateShooting(dt);
        }
        despawnBelow(worldHeight() + 40);
    }

    /** Counts down and fires the solo grunt's shots. */
    private void updateShooting(double dt) {
        if (shotsLeft <= 0 || getY() < 30) {
            return;
        }
        shotTimer -= dt;
        if (shotTimer <= 0) {
            shootAngle(Math.PI / 2.0, Balance.GRUNT_BULLET_SPEED, Balance.GRUNT_DAMAGE, Color.web("#ff7a8a"));
            flashMuzzles(Skin.ENEMY_SHOOTER, Math.PI / 2.0, 0.4, 0, 1);
            shotsLeft--;
            shotTimer = 1.0;
        }
    }

    /** Rare loot: health pack (1.7%) or mana star (2.2%) right where it died. */
    @Override
    public void onKilled() {
        double roll = ctx.random().nextDouble();
        if (roll < Balance.GRUNT_HEART_DROP_CHANCE) {
            ctx.spawnPickup(PickupItem.heart(ctx, getX(), getY()));
        } else if (roll < Balance.GRUNT_HEART_DROP_CHANCE + Balance.GRUNT_MANA_DROP_CHANCE) {
            ctx.spawnPickup(PickupItem.manaStar(ctx, getX(), getY()));
        }
    }

    @Override
    protected void drawBody(GraphicsContext gc) {
        if (drawSkin(gc, Skin.ENEMY_SHOOTER)) {
            return;
        }
        Color base = formation == Formation.SNAKE ? Color.web("#ffb347") : Color.web("#ff5d73");
        Color body = flashTint(base);
        fillBeveled(gc,
                new double[]{0, 16, 10, 0, -10, -16},
                new double[]{17, -8, -16, -9, -16, -8}, body);
        gc.setFill(flashTint(Color.web("#2a1020")));
        gc.fillRect(-8, -6, 16, 6);
        gc.setFill(Color.web("#ffe066"));
        gc.fillRect(-6, -5, 4, 4);
        gc.fillRect(2, -5, 4, 4);
    }
}
