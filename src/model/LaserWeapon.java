package model;

import engine.Balance;
import engine.AudioManager;
import engine.BattleContext;
import engine.EffectPresets;

/**
 * Laser interceptor: a steady stream of piercing bolts, a little faster than the standard ship.
 * The bolt and its lightning look live in LaserShot.
 */
public class LaserWeapon extends Weapon {

    private double lockSeconds = 0.0;      // ship can't move while a bolt is still on screen

    @Override
    public void fire(PlayerShip owner, BattleContext ctx) {
        ctx.playSound(AudioManager.Sfx.SHOOT_LASER);
        double muzzleY = muzzleY(owner);
        ctx.spawnProjectile(new LaserShot(ctx, owner, owner.getX(), muzzleY, owner.getAtk()));

        // Flash at the nose emitter (the bolt itself still starts at the old spot)
        for (double[] gun : owner.getMuzzleOffsets()) {
            EffectPresets.laserMuzzle(ctx.effects(), owner, gun[0], gun[1]);
        }

        lockSeconds = Balance.LASER_SHOT_SECONDS;   // renewed by every bolt, so you can't move while firing
    }

    /** No burst any more: one bolt every fire interval, a bit faster than the standard ship. */
    @Override
    public double cooldownAfterShot(PlayerShip owner) {
        return owner.getEffectiveFireInterval();
    }

    @Override
    public double averageShotsPerSecond(PlayerShip owner) {
        return 1.0 / owner.getEffectiveFireInterval();
    }

    /** Ship stands still while bolts are being fired (and for a blink after the last one). */
    @Override
    public boolean locksMovement() {
        return lockSeconds > 0.0;
    }

    @Override
    public void update(double dt) {
        lockSeconds = Math.max(0.0, lockSeconds - dt);
    }
}
