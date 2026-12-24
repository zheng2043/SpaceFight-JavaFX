package model;

import engine.Balance;
import engine.BattleContext;
import engine.Difficulty;
import engine.EffectPresets;
import engine.SkinLibrary;
import engine.SkinLibrary.Skin;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * Base class of every hostile unit: grunts, lasers, elites, meteors, critters, bosses.
 * Subclasses only describe how they move/shoot and how they look.
 */
public abstract class Enemy extends GameEntity {

    protected final BattleContext ctx;
    private final double contactDamage;
    private final int scoreValue;
    private double contactCooldown = 0.0;

    protected Enemy(
            BattleContext ctx,
            double x,
            double y,
            double width,
            double height,
            double hp,
            double contactDamage,
            int scoreValue
    ) {
        super(x, y, width, height, hp);
        this.ctx = ctx;
        this.contactDamage = contactDamage * Difficulty.enemyDamageScale(ctx.level());
        this.scoreValue = scoreValue;
    }

    @Override
    public final void update(double dt) {
        contactCooldown = Math.max(0.0, contactCooldown - dt);
        updateFeedback(dt);
        updateBehavior(dt);
    }

    /** Movement, shooting, state machine of the actual enemy. */
    protected abstract void updateBehavior(double dt);

    /** Applies damage + hit feedback. True if this hit killed it. */
    public boolean takeHit(double damage) {
        if (!isActive() || !isDamageable()) {
            return false;
        }
        setHp(getHp() - damage);
        triggerHitFeedback(false);
        return !isActive();
    }

    /** Called once when a player kills it: drop loot here. */
    public void onKilled() {
    }

    /** Laser ships can't be hurt by bullets. */
    public boolean isDamageable() {
        return true;
    }

    /** Bullets bounce off (parry spark) enemies that can't be damaged. */
    public boolean blocksBullets() {
        return !isDamageable();
    }

    /** Does touching the player hurt? */
    public boolean isCollidable() {
        return true;
    }

    /** Grunts and meteors explode when they ram a player, elites and bosses don't. */
    public boolean diesOnContact() {
        return true;
    }

    /** Elites and bosses pay their score through the coin-drop effect. */
    public boolean usesCoinReward() {
        return false;
    }

    /** Elites return true (skills like Vampiric Core care). */
    public boolean isElite() {
        return false;
    }

    /** Bosses return true (HUD + rewards care). */
    public boolean isBoss() {
        return false;
    }

    /** Elites/bosses that stay on the field can only hurt by touch once per cooldown. */
    public boolean isContactReady() {
        return contactCooldown <= 0.0;
    }

    /** Starts the cooldown after a body hit. */
    public void startContactCooldown() {
        contactCooldown = Balance.CONTACT_HIT_COOLDOWN;
    }

    public double getContactDamage() { return contactDamage; }
    public int getScoreValue() { return scoreValue; }

    /** Removes the enemy once it left the bottom of the screen. */
    protected void despawnBelow(double limitY) {
        if (getY() > limitY) {
            setActive(false);
        }
    }

    /** Small health bar above the enemy (elites). */
    protected void drawHealthBar(GraphicsContext gc, double halfWidth, double offsetY) {
        double ratio = Math.max(0.0, getHp() / getMaxHp());
        gc.setFill(Color.rgb(0, 0, 0, 0.6));
        gc.fillRect(-halfWidth, offsetY, halfWidth * 2, 5);
        gc.setFill(Color.web("#ff4d6d"));
        gc.fillRect(-halfWidth + 1, offsetY + 1, (halfWidth * 2 - 2) * ratio, 3);
    }

    /** Draws the ship picture (centered on 0, 0). False if the picture is missing. */
    protected boolean drawSkin(GraphicsContext gc, Skin skin) {
        return ctx.skins().draw(gc, skin, isFlashing() ? SkinLibrary.Flash.WHITE : SkinLibrary.Flash.NONE);
    }

    /**
     * Muzzle flashes at the chosen guns of this (downward-facing) ship. Bullets keep their old
     * start position, only the flash sits on the guns of the picture.
     */
    protected void flashMuzzles(Skin skin, double angleRad, double scale, int... gunIndexes) {
        double[][] guns = skin.muzzleOffsets();
        for (int index : gunIndexes) {
            double offsetX = 0.0;
            double offsetY = getHeight() * 0.5;
            if (ctx.skins().has(skin) && index < guns.length) {
                offsetX = guns[index][0];
                offsetY = guns[index][1];
            }
            EffectPresets.muzzleFlash(ctx.effects(), this, offsetX, offsetY, angleRad, scale);
        }
    }

    /** Shoots a bullet at the nearest player (straight down if nobody's alive). */
    protected double shootAtPlayer(double speed, double damage, Color color) {
        PlayerShip target = ctx.nearestPlayer(getX(), getY());
        double angle = Math.PI / 2.0;
        if (target != null) {
            angle = Math.atan2(target.getY() - getY(), target.getX() - getX());
        }
        shootAngle(angle, speed, damage, color);
        return angle;
    }

    /** One bullet from the front of the ship. */
    protected void shootAngle(double angleRad, double speed, double damage, Color color) {
        shootFrom(getX(), getY() + getHeight() * 0.4, angleRad, speed, damage, color);
    }

    /** One enemy bullet from any point (danmaku patterns use this a lot). */
    protected void shootFrom(double x, double y, double angleRad, double speed, double damage, Color color) {
        shootSized(x, y, angleRad, speed, damage, color, Bullet.DEFAULT_ENEMY_SIZE);
    }

    /** Same as shootFrom but with a chosen bullet size (hit box in px, normal is 8). */
    protected void shootSized(double x, double y, double angleRad, double speed, double damage, Color color, double size) {
        ctx.spawnProjectile(new Bullet(ctx, Projectile.Faction.ENEMY, null, x, y,
                Math.cos(angleRad) * speed, Math.sin(angleRad) * speed,
                damage * Difficulty.enemyDamageScale(ctx.level()), color, size));
    }

    /** Full circle of bullets around the enemy center. offsetRad turns the whole ring. */
    protected void shootRing(int count, double offsetRad, double speed, double damage, Color color) {
        for (int i = 0; i < count; i++) {
            shootFrom(getX(), getY(), offsetRad + i * 2.0 * Math.PI / count, speed, damage, color);
        }
    }

    /** Fan of bullets around centerRad, spreadRad = total opening angle. */
    protected void shootFan(int count, double centerRad, double spreadRad, double speed, double damage, Color color) {
        for (int i = 0; i < count; i++) {
            double t = count == 1 ? 0.0 : (double) i / (count - 1) - 0.5;
            shootFrom(getX(), getY(), centerRad + t * spreadRad, speed, damage, color);
        }
    }

    /** Angle to the nearest player (straight down if nobody's alive). */
    protected double angleToPlayer() {
        PlayerShip target = ctx.nearestPlayer(getX(), getY());
        return target == null ? Math.PI / 2.0 : Math.atan2(target.getY() - getY(), target.getX() - getX());
    }

    /** Screen width shortcut. */
    protected static double worldWidth() {
        return Balance.WORLD_WIDTH;
    }

    /** Screen height shortcut. */
    protected static double worldHeight() {
        return Balance.WORLD_HEIGHT;
    }
}
