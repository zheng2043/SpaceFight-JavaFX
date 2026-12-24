package model;

import engine.Balance;
import engine.AudioManager;
import engine.BattleContext;
import engine.EffectPresets;
import javafx.scene.paint.Color;

/** Standard fighter: one tracer bullet per shot, with an SMG muzzle flash. */
public class StandardWeapon extends Weapon {

    @Override
    public void fire(PlayerShip owner, BattleContext ctx) {
        ctx.playSound(AudioManager.Sfx.SHOOT_STANDARD);
        double muzzleY = muzzleY(owner);
        ctx.spawnProjectile(new Bullet(ctx, Projectile.Faction.PLAYER, owner,
                owner.getX(), muzzleY, 0, -Balance.BULLET_SPEED, owner.getAtk(), Color.CYAN));
        for (double[] gun : owner.getMuzzleOffsets()) {
            EffectPresets.muzzleSmg(ctx.effects(), owner, gun[0], gun[1]);
        }
    }
}
