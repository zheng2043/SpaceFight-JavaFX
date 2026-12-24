package model;

import engine.BattleContext;

/**
 * Strategy object: every ship type owns a weapon that knows how to fire.
 * The ship only handles the cooldown, the weapon handles bullets and its own rules.
 */
public abstract class Weapon {

    /** Spawns the shots (and muzzle effects) for one trigger pull. */
    public abstract void fire(PlayerShip owner, BattleContext ctx);

    /** Seconds until the next shot is allowed. Burst weapons override this. */
    public double cooldownAfterShot(PlayerShip owner) {
        return owner.getEffectiveFireInterval();
    }

    /** Average shots per second (for balancing). */
    public double averageShotsPerSecond(PlayerShip owner) {
        return 1.0 / owner.getEffectiveFireInterval();
    }

    /** Extra firing condition, e.g. not overheated. */
    public boolean isReady() {
        return true;
    }

    /** Per-frame tick for weapons with timers (heat, move lock). */
    public void update(double dt) {
    }

    /** True while the ship has to stand still (laser ship while firing). */
    public boolean locksMovement() {
        return false;
    }

    /** True while the gun is cooling down. */
    public boolean isOverheated() {
        return false;
    }

    /** Muzzle position: the nose of the ship. */
    protected double muzzleY(PlayerShip owner) {
        return owner.getY() - owner.getHeight() * 0.5;
    }
}
