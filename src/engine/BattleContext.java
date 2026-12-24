package engine;

import java.util.Random;

import model.Enemy;
import model.PickupItem;
import model.PlayerShip;
import model.Projectile;
import model.BeamHazard;

/**
 * What an entity is allowed to ask the battlefield for. Entities only see this small
 * interface, not the whole GameWorld.
 */
public interface BattleContext {

    void spawnProjectile(Projectile projectile);

    void spawnBeam(BeamHazard beam);

    /** Adds an enemy (bosses use this to call helpers). */
    void spawnEnemy(Enemy enemy);

    void spawnPickup(PickupItem pickup);

    /** Nearest living player, or null if everybody is dead. */
    PlayerShip nearestPlayer(double x, double y);

    /** Nearest enemy that can actually be hurt (homing missiles use it). */
    Enemy nearestTarget(double x, double y);

    /** All enemies, for area skills like Nova Burst. */
    Iterable<Enemy> enemies();

    /** Every player (co-op skills need the partner too). */
    Iterable<PlayerShip> players();

    /** Runs something after a delay in seconds (skills use it to time damage with an animation). */
    void schedule(double delaySeconds, Runnable action);

    /** Chrono Field: enemies and their bullets run at this speed factor (0.3 = 30%) for some seconds. */
    void slowEnemies(double factor, double seconds);

    /** Removes enemy bullets inside a rectangle (the big beam eats them). */
    void clearEnemyProjectilesIn(double x1, double y1, double x2, double y2);

    /** Wipes every enemy bullet from the screen. */
    void clearEnemyProjectiles();

    EffectSystem effects();

    SkinLibrary skins();

    Random random();

    /** Current score (difficulty curves use it). */
    int score();

    /** Current stage number. */
    int level();

    /** Seconds since the battle started, drives looping sprite animations. */
    double clock();

    /** Damages an enemy for a skill/projectile and handles the kill. */
    void damageEnemy(Enemy enemy, double damage, double hitX, double hitY);

    /** Short screen shake (kills, big hits). */
    void shake();

    /** Plays a sound effect (does nothing if there's no audio). */
    void playSound(AudioManager.Sfx sfx);
}
