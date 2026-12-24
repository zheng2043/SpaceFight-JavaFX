package engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import engine.EffectSystem.EffectType;
import javafx.scene.canvas.GraphicsContext;
import model.BeamHazard;
import model.Enemy;
import model.PickupItem;
import model.PlayerShip;
import model.Projectile;

/**
 * The battlefield: holds every entity, updates + draws them, and applies the rules that
 * need several entities at once (damage, kills, loot, pickups).
 */
public class GameWorld implements BattleContext {

    /** Events the world reports to whoever runs the game (GameSession). */
    public interface Listener {
        void onPlayerDamaged(PlayerShip player);

        void onPlayerDied(PlayerShip player);

        void onEnemyHit(Enemy enemy);

        void onEnemyKilled(Enemy enemy);
    }

    /** life-steal.png: orbs reach the ship at this frame, that's when the reward is paid */
    private static final int LIFE_STEAL_ARRIVE_FRAME = 28;

    private final EffectSystem effects;
    private final SkinLibrary skins;
    private final GameSettings settings;
    private final AudioManager audio;       // can be null in headless tests
    private final ScreenShake shake = new ScreenShake();
    private final Random random = new Random();

    private final List<PlayerShip> players = new ArrayList<>();
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Projectile> projectiles = new ArrayList<>();
    private final List<PickupItem> pickups = new ArrayList<>();
    private final List<BeamHazard> hazards = new ArrayList<>();

    // New entities wait here until the update loop is done (avoids ConcurrentModification)
    private final List<Enemy> pendingEnemies = new ArrayList<>();
    private final List<Projectile> pendingProjectiles = new ArrayList<>();
    private final List<PickupItem> pendingPickups = new ArrayList<>();
    private final List<BeamHazard> pendingHazards = new ArrayList<>();

    // timed actions from skills (lightning waits for its animation), and Chrono Field slow
    private final List<double[]> timerTimes = new ArrayList<>();      // [secondsLeft]
    private final List<Runnable> timerActions = new ArrayList<>();
    private double slowTimer = 0.0;
    private double slowTotal = 0.0;
    private double slowFactor = 1.0;

    private Listener listener;
    private double clock = 0.0;
    private int score = 0;
    private int level = 1;
    private int kills = 0;

    /** audio can be null (tests). */
    public GameWorld(EffectSystem effects, SkinLibrary skins, GameSettings settings, AudioManager audio) {
        this.effects = effects;
        this.skins = skins;
        this.settings = settings;
        this.audio = audio;
    }

    /** Who gets the events. */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    // ------------------------------------------------------------ progress

    public void addScore(int amount) {
        score += amount;
    }

    public void setScore(int score) {
        this.score = score;
    }

    public void setLevel(int level) {
        this.level = level;
    }

    public int getKills() {
        return kills;
    }

    public ScreenShake getShake() {
        return shake;
    }

    // ---------------------------------------------------------- populating

    public void addPlayer(PlayerShip player) {
        players.add(player);
    }

    @Override
    public void spawnEnemy(Enemy enemy) {
        pendingEnemies.add(enemy);
    }

    public List<PlayerShip> getPlayers() {
        return players;
    }

    public List<Enemy> getEnemyList() {
        return enemies;
    }

    public List<Projectile> getProjectileList() {
        return projectiles;
    }

    public List<PickupItem> getPickupList() {
        return pickups;
    }

    public List<BeamHazard> getHazardList() {
        return hazards;
    }

    /** False means game over. */
    public boolean anyPlayerAlive() {
        for (PlayerShip p : players) {
            if (p.isActive()) {
                return true;
            }
        }
        return false;
    }

    /** Removes every enemy, bullet and beam, no rewards (boss fight start/end). */
    public void clearHostiles() {
        enemies.clear();
        pendingEnemies.clear();
        hazards.clear();
        pendingHazards.clear();
        clearEnemyProjectiles();
    }

    // -------------------------------------------------------------- update

    /** Updates everything, resolves collisions, cleans up. */
    public void update(double dt) {
        clock += dt;
        flushPending();

        updateTimers(dt);
        slowTimer = Math.max(0.0, slowTimer - dt);
        double slow = slowTimer > 0.0 ? slowFactor : 1.0;

        for (PlayerShip p : players) {
            p.update(dt);
        }
        for (Enemy e : enemies) {
            // bosses only slow down to half so Chrono Field doesn't just freeze the fight
            e.update(e.isBoss() ? dt * Math.max(slow, 0.5) : dt * slow);
        }
        for (Projectile p : projectiles) {
            p.update(p.getFaction() == Projectile.Faction.ENEMY ? dt * slow : dt);
        }
        for (BeamHazard h : hazards) {
            h.update(dt * slow);
        }
        for (PickupItem item : pickups) {
            item.update(dt);
        }

        CollisionSystem.resolve(this);

        effects.update(dt);
        shake.update(dt);
        flushPending();
        removeFinished();
    }

    /** Counts down the scheduled actions and runs the ones that are due. */
    private void updateTimers(double dt) {
        for (int i = timerTimes.size() - 1; i >= 0; i--) {
            timerTimes.get(i)[0] -= dt;
            if (timerTimes.get(i)[0] <= 0.0) {
                Runnable action = timerActions.get(i);
                timerTimes.remove(i);
                timerActions.remove(i);
                action.run();
            }
        }
    }

    /** Moves newly spawned entities into the real lists. */
    private void flushPending() {
        enemies.addAll(pendingEnemies);
        pendingEnemies.clear();
        projectiles.addAll(pendingProjectiles);
        pendingProjectiles.clear();
        pickups.addAll(pendingPickups);
        pendingPickups.clear();
        hazards.addAll(pendingHazards);
        pendingHazards.clear();
    }

    /** Drops dead entities. */
    private void removeFinished() {
        enemies.removeIf(e -> !e.isActive());
        projectiles.removeIf(p -> !p.isActive());
        pickups.removeIf(p -> !p.isActive());
        hazards.removeIf(BeamHazard::isDone);
    }

    /**
     * Sends life-steal orbs from (x, y) to a ship. They follow the ship; the callback (the reward)
     * runs when they arrive, even if the ship died on the way.
     */
    public void spawnFlight(EffectType type, double x, double y, PlayerShip target, Runnable onArrive) {
        effects.spawnStream(type, x, y, target::getX, target::getY, LIFE_STEAL_ARRIVE_FRAME, () -> {
            EffectPresets.parry(effects, target.getX(), target.getY(), 0.6);   // little star flash where the orbs land
            onArrive.run();
        });
    }

    // -------------------------------------------------------------- render

    /** Draws the battlefield (with screen shake). Background stars are drawn by the caller. */
    public void render(GraphicsContext gc) {
        gc.save();
        if (settings.isScreenShakeEnabled()) {
            gc.translate(shake.getOffsetX(), shake.getOffsetY());
        }
        for (PickupItem item : pickups) {
            item.render(gc);
        }
        for (Enemy e : enemies) {
            e.render(gc);
        }
        for (BeamHazard h : hazards) {
            h.render(gc);
        }
        for (Projectile p : projectiles) {
            p.render(gc);
        }
        for (PlayerShip p : players) {
            p.render(gc);
        }
        effects.render(gc);
        if (slowTimer > 0.0) {
            // Chrono Field: cold blue wash that fades in and out
            double fade = Math.min(1.0, Math.min(slowTimer, slowTotal - slowTimer + 0.3) / 0.4);
            gc.setFill(javafx.scene.paint.Color.web("#4a8cff", 0.14 * Math.max(0.0, fade)));
            gc.fillRect(0, 0, Balance.WORLD_WIDTH, Balance.WORLD_HEIGHT);
        }
        gc.restore();
    }

    // ------------------------------------------------------ game rules

    /** Damages a player and reports it. Returns true if the hit landed. */
    public boolean damagePlayer(PlayerShip player, double damage) {
        if (!player.takeDamage(damage)) {
            return false;
        }
        spawnDecor(player.getX(), player.getY(), 0.8);
        shake();
        if (listener != null) {
            listener.onPlayerDamaged(player);
        }
        if (!player.isActive()) {
            EffectPresets.explosion(effects, player.getX(), player.getY(), 1.1);
            playSound(AudioManager.Sfx.EXPLOSION_BIG);
            effects.spawnShockwave(player.getX(), player.getY());
            if (listener != null) {
                listener.onPlayerDied(player);
            }
        }
        return true;
    }

    @Override
    public void damageEnemy(Enemy enemy, double damage, double hitX, double hitY) {
        if (!enemy.isActive() || !enemy.isDamageable()) {
            return;
        }
        boolean killed = enemy.takeHit(damage);
        spawnDecor(hitX, hitY, 0.6);
        if (listener != null) {
            listener.onEnemyHit(enemy);
        }
        if (killed) {
            killEnemy(enemy);
        }
    }

    /** Whole kill sequence: explosion, shockwave, loot, score. */
    private void killEnemy(Enemy enemy) {
        kills++;
        double size = enemy.isBoss() ? 2.0 : (enemy.usesCoinReward() ? 1.1 : 0.7);
        EffectPresets.explosion(effects, enemy.getX(), enemy.getY(), size);
        playSound(size >= 1.0 ? AudioManager.Sfx.EXPLOSION_BIG : AudioManager.Sfx.EXPLOSION_SMALL);
        effects.spawnShockwave(enemy.getX(), enemy.getY());
        shake();

        enemy.onKilled();
        for (PlayerShip p : players) {
            p.onEnemyKilled(enemy);   // Vampiric Core / Mana Siphon passives
        }

        int reward = enemy.getScoreValue();
        if (enemy.usesCoinReward()) {
            // score only "jumps up" after the coin effect is done
            double coinScale = enemy.isBoss() ? 1.6 : 1.0;
            EffectPresets.coinBurst(effects, enemy.getX(), enemy.getY() + 20, coinScale, () -> addScore(reward));
        } else {
            addScore(reward);
        }
        if (listener != null) {
            listener.onEnemyKilled(enemy);
        }
    }

    /** Bullet bounces off something it can't hurt: spark, gone. */
    public void parryShot(Projectile shot) {
        shot.setActive(false);
        EffectPresets.parry(effects, shot.getX(), shot.getY(), 0.5);
    }

    /** Enemy rams a player: explodes, no score or loot. */
    public void crashEnemy(Enemy enemy) {
        enemy.setActive(false);
        EffectPresets.explosion(effects, enemy.getX(), enemy.getY(), 0.6);
        playSound(AudioManager.Sfx.EXPLOSION_SMALL);
        shake();
    }

    /** Applies a pickup, with the matching flying effect. */
    public void collectPickup(PlayerShip player, PickupItem pickup) {
        pickup.setActive(false);
        switch (pickup.getType()) {
            case HEART -> spawnFlight(EffectType.LIFE_STEAL_OWN,
                    pickup.getX(), pickup.getY(), player, () -> pickup.applyTo(player));
            case POWER_STAR -> spawnFlight(EffectType.LIFE_STEAL_ELECTRIC,
                    pickup.getX(), pickup.getY(), player, () -> pickup.applyTo(player));
            case SHIELD -> {
                pickup.applyTo(player);
                EffectPresets.parry(effects, player.getX(), player.getY(), 0.7);   // short sparkle when the shield locks on
            }
        }
    }

    /** Hit sparks are decoration, so they follow the "particle intensity" setting. */
    private void spawnDecor(double x, double y, double scale) {
        if (random.nextDouble() <= settings.getParticleIntensity()) {
            EffectPresets.hitSpark(effects, x, y, scale);
        }
    }

    // ------------------------------------------------- BattleContext

    @Override
    public void spawnProjectile(Projectile projectile) {
        pendingProjectiles.add(projectile);
    }

    @Override
    public void spawnBeam(BeamHazard beam) {
        pendingHazards.add(beam);
    }

    @Override
    public void spawnPickup(PickupItem pickup) {
        pendingPickups.add(pickup);
    }

    @Override
    public PlayerShip nearestPlayer(double x, double y) {
        PlayerShip best = null;
        double bestDist = Double.MAX_VALUE;
        for (PlayerShip p : players) {
            if (!p.isActive()) {
                continue;
            }
            double d = Math.hypot(p.getX() - x, p.getY() - y);
            if (d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    @Override
    public Enemy nearestTarget(double x, double y) {
        Enemy best = null;
        double bestDist = Double.MAX_VALUE;
        for (Enemy e : enemies) {
            if (!e.isActive() || !e.isDamageable()) {
                continue;
            }
            double d = Math.hypot(e.getX() - x, e.getY() - y);
            if (d < bestDist) {
                bestDist = d;
                best = e;
            }
        }
        return best;
    }

    @Override
    public Iterable<Enemy> enemies() {
        return new ArrayList<>(enemies); // snapshot so skills can safely damage while looping
    }

    @Override
    public Iterable<PlayerShip> players() {
        return new ArrayList<>(players);
    }

    @Override
    public void schedule(double delaySeconds, Runnable action) {
        timerTimes.add(new double[]{delaySeconds});
        timerActions.add(action);
    }

    @Override
    public void slowEnemies(double factor, double seconds) {
        slowFactor = factor;
        slowTimer = Math.max(slowTimer, seconds);
        slowTotal = slowTimer;
    }

    @Override
    public void clearEnemyProjectilesIn(double x1, double y1, double x2, double y2) {
        projectiles.removeIf(p -> p.getFaction() == Projectile.Faction.ENEMY
                && p.getX() >= x1 && p.getX() <= x2 && p.getY() >= y1 && p.getY() <= y2);
    }

    @Override
    public void clearEnemyProjectiles() {
        projectiles.removeIf(p -> p.getFaction() == Projectile.Faction.ENEMY);
        pendingProjectiles.removeIf(p -> p.getFaction() == Projectile.Faction.ENEMY);
    }

    @Override
    public EffectSystem effects() {
        return effects;
    }

    @Override
    public SkinLibrary skins() {
        return skins;
    }

    @Override
    public Random random() {
        return random;
    }

    @Override
    public int score() {
        return score;
    }

    @Override
    public int level() {
        return level;
    }

    @Override
    public double clock() {
        return clock;
    }

    @Override
    public void playSound(AudioManager.Sfx sfx) {
        if (audio != null) {
            audio.playSfx(sfx);
        }
    }

    @Override
    public void shake() {
        shake.trigger(Balance.SHAKE_SECONDS, Balance.SHAKE_AMPLITUDE);
    }
}
