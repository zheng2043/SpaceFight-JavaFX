package engine;

import model.BeamHazard;
import model.Enemy;
import model.PickupItem;
import model.PlayerShip;
import model.Projectile;

/** Finds overlapping entities and tells GameWorld what to do about it. */
public final class CollisionSystem {

    /** Static helper, no instances. */
    private CollisionSystem() {
    }

    /** Runs every collision check once per frame. */
    public static void resolve(GameWorld world) {
        playerShotsVersusEnemies(world);
        enemyShotsVersusPlayers(world);
        enemiesVersusPlayers(world);
        beamsVersusPlayers(world);
        pickupsVersusPlayers(world);
    }

    /** Player bullets vs enemies (piercing shots hit each enemy once). */
    private static void playerShotsVersusEnemies(GameWorld world) {
        for (Projectile shot : world.getProjectileList()) {
            if (!shot.isActive() || shot.getFaction() != Projectile.Faction.PLAYER) {
                continue;
            }
            for (Enemy enemy : world.getEnemyList()) {
                if (!enemy.isActive() || !shot.intersects(enemy)) {
                    continue;
                }
                if (!enemy.isDamageable()) {
                    if (enemy.blocksBullets() && !shot.isPiercing()) {
                        world.parryShot(shot);   // spark, bullet gone
                        break;
                    }
                    continue;
                }
                if (shot.isPiercing()) {
                    // Piercing shots hit every enemy once and keep going
                    if (shot.registerHit(enemy)) {
                        world.damageEnemy(enemy, shot.getDamage(), enemy.getX(), enemy.getY());
                    }
                } else {
                    world.damageEnemy(enemy, shot.getDamage(), shot.getX(), shot.getY());
                    shot.onImpact(shot.getX(), shot.getY());
                    shot.setActive(false);
                    break;
                }
            }
        }
    }

    /** Enemy bullets vs players. */
    private static void enemyShotsVersusPlayers(GameWorld world) {
        for (Projectile shot : world.getProjectileList()) {
            if (!shot.isActive() || shot.getFaction() != Projectile.Faction.ENEMY) {
                continue;
            }
            for (PlayerShip player : world.getPlayers()) {
                if (player.isActive() && shot.intersects(player)) {
                    if (!world.damagePlayer(player, shot.getDamage())) {
                        world.parryShot(shot);   // invulnerable: bullet bounces off with a spark
                    }
                    shot.setActive(false);       // bullet is used up either way
                    break;
                }
            }
        }
    }

    /** Bodies touching: rams, elite/boss contact hits. */
    private static void enemiesVersusPlayers(GameWorld world) {
        for (Enemy enemy : world.getEnemyList()) {
            if (!enemy.isActive() || !enemy.isCollidable()) {
                continue;
            }
            for (PlayerShip player : world.getPlayers()) {
                if (!player.isActive() || !enemy.intersects(player)) {
                    continue;
                }
                if (!enemy.diesOnContact() && !enemy.isContactReady()) {
                    continue;                       // elites/bosses: one body hit per cooldown
                }
                boolean hurt = world.damagePlayer(player, enemy.getContactDamage());
                if (enemy.diesOnContact() && (hurt || player.isInvulnerable())) {
                    world.crashEnemy(enemy);
                    break;
                }
                if (!enemy.diesOnContact()) {
                    enemy.startContactCooldown();
                }
            }
        }
    }

    /** Enemy laser beams vs players. */
    private static void beamsVersusPlayers(GameWorld world) {
        for (BeamHazard beam : world.getHazardList()) {
            for (PlayerShip player : world.getPlayers()) {
                if (beam.hits(player) && beam.registerHit(player)) {
                    world.damagePlayer(player, beam.getDamage());
                }
            }
        }
    }

    /** Players grabbing pickups. */
    private static void pickupsVersusPlayers(GameWorld world) {
        for (PickupItem item : world.getPickupList()) {
            if (!item.isActive()) {
                continue;
            }
            for (PlayerShip player : world.getPlayers()) {
                if (player.isActive() && item.intersects(player)) {
                    world.collectPickup(player, item);
                    break;
                }
            }
        }
    }
}
