package model;

import java.util.HashSet;
import java.util.Set;

import engine.Balance;
import engine.BattleContext;

/**
 * Base class of every shot: player bullets, lasers, shells, missiles, enemy bullets.
 * Subclasses decide how they move (steer) and what happens on a hit.
 */
public abstract class Projectile extends GameEntity {

    /** Whose side the shot is on. */
    public enum Faction { PLAYER, ENEMY }

    private static final double OUTSIDE_MARGIN = 30.0;

    protected final BattleContext ctx;
    private final Faction faction;
    private final PlayerShip owner;       // null for enemy shots
    private final double damage;
    private final Set<GameEntity> alreadyHit = new HashSet<>();
    private double age = 0.0;

    protected Projectile(
            BattleContext ctx,
            Faction faction,
            PlayerShip owner,
            double x,
            double y,
            double width,
            double height,
            double damage
    ) {
        super(x, y, width, height, 1);
        this.ctx = ctx;
        this.faction = faction;
        this.owner = owner;
        this.damage = damage;
    }

    @Override
    public void update(double dt) {
        age += dt;
        steer(dt);
        setX(getX() + getVx() * dt);
        setY(getY() + getVy() * dt);
        if (isActive() && isOutsideWorld()) {
            onLeftWorld();
            setActive(false);
        }
    }

    /** Hook for shots that change direction (homing missiles). */
    protected void steer(double dt) {
    }

    /** Piercing shots keep flying after a hit and hit each target once. */
    public boolean isPiercing() {
        return false;
    }

    /** True only the first time this shot touches the target. */
    public boolean registerHit(GameEntity target) {
        return alreadyHit.add(target);
    }

    /** Called when a non-piercing shot hits something. */
    public void onImpact(double hitX, double hitY) {
    }

    /** Called when the shot leaves the battlefield. */
    protected void onLeftWorld() {
    }

    /** Out of the screen (with a margin)? */
    private boolean isOutsideWorld() {
        return getX() < -OUTSIDE_MARGIN || getX() > Balance.WORLD_WIDTH + OUTSIDE_MARGIN
                || getY() < -OUTSIDE_MARGIN || getY() > Balance.WORLD_HEIGHT + OUTSIDE_MARGIN;
    }

    public Faction getFaction() { return faction; }
    public PlayerShip getOwner() { return owner; }
    public double getDamage() { return damage; }
    protected double getAge() { return age; }
}
