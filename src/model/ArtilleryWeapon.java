package model;

import engine.Balance;
import engine.AudioManager;
import engine.BattleContext;
import engine.EffectPresets;

/**
 * Artillery gunship: heavy shells that split into 5 homing missiles.
 * 10 shots in a row overheats the gun for 1.5 s, and 2.0 s of not firing resets the counter.
 */
public class ArtilleryWeapon extends Weapon {

    private int consecutiveShots = 0;
    private double idleSinceLastShot = 0.0;
    private double overheatTimer = 0.0;

    @Override
    public void fire(PlayerShip owner, BattleContext ctx) {
        ctx.playSound(AudioManager.Sfx.SHOOT_ARTILLERY);
        double muzzleY = muzzleY(owner);
        ctx.spawnProjectile(new CannonShell(ctx, owner, owner.getX(), muzzleY, owner.getAtk()));
        for (double[] gun : owner.getMuzzleOffsets()) {
            EffectPresets.cannonFire(ctx.effects(), owner, gun[0], gun[1]);
        }

        idleSinceLastShot = 0.0;
        consecutiveShots++;
        if (consecutiveShots >= Balance.ARTILLERY_BURST_LIMIT) {
            consecutiveShots = 0;
            overheatTimer = Balance.ARTILLERY_OVERHEAT_SECONDS;
        }
    }

    @Override
    public boolean isReady() {
        return overheatTimer <= 0.0;
    }

    @Override
    public boolean isOverheated() {
        return overheatTimer > 0.0;
    }

    @Override
    public void update(double dt) {
        if (overheatTimer > 0.0) {
            overheatTimer = Math.max(0.0, overheatTimer - dt);
        } else if (consecutiveShots > 0) {
            idleSinceLastShot += dt;
            if (idleSinceLastShot >= Balance.ARTILLERY_RESET_IDLE_SECONDS) {
                consecutiveShots = 0;
                idleSinceLastShot = 0.0;
            }
        }
    }
}
