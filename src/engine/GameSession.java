package engine;

import engine.InputManager.PlayerControls;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

import engine.EffectSystem.EffectType;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import model.BossShip;
import model.Enemy;
import model.GameRecords.GameResult;
import model.PlayerShip;
import model.GameRecords.SaveSlot;
import model.ShipType;
import model.Skill;
import model.Skill.SkillSlot;

/**
 * One whole run: countdown, waves, boss fights, skill picks, game over.
 * Owns the GameWorld and decides which phase we're in.
 */
public class GameSession implements GameWorld.Listener {

    /** Where the run currently is. */
    public enum Phase { COUNTDOWN, COMBAT, BOSS_TRANSITION, BOSS_FIGHT, BOSS_REWARD, SKILL_PICK, GAME_OVER }

    /** Callbacks for the UI (HUD, overlays). */
    public interface Listener {
        void onPlayerDamaged(PlayerShip player);

        void onBossDamaged();

        void onSkillPickRequested(PlayerShip player, List<Skill> offers);

        void onGameOver(GameResult result);
    }

    private static final double GAME_OVER_DELAY = 1.4;

    private final InputManager input;
    private final PlayerProfile profile;
    private final Listener listener;
    private final boolean coop;
    private final ShipType shipType;
    private final ShipType partnerShip;   // P2's ship (co-op only, same as shipType otherwise)

    private final GameWorld world;
    private final WaveSpawner spawner;
    private final Starfield starfield = new Starfield(65);
    private final List<PlayerShip> players = new ArrayList<>();
    private final List<PlayerShip> resultShips = new ArrayList<>();
    private final Deque<PlayerShip> pendingPicks = new ArrayDeque<>();

    private Phase phase = Phase.COUNTDOWN;
    private double countdownElapsed = 0.0;
    private double playSeconds = 0.0;
    private double gameOverTimer = 0.0;
    private int nextBossScore = Difficulty.bossScoreStep(1);
    private double combatSinceBoss = 0.0;    // seconds of normal fighting since the last boss
    private int rewardsPending = 0;
    private double resultStartClock = 0.0;

    private BossTransition transition;
    private BossShip boss;
    private Enemy defeatedBoss;     // handled after the world update, never in the middle of it

    public GameSession(
            EffectSystem effects,
            SkinLibrary skins,
            GameSettings settings,
            AudioManager audio,
            InputManager input,
            PlayerProfile profile,
            ShipType shipType,
            ShipType partnerShip,
            boolean coop,
            SaveSlot save,
            Listener listener
    ) {
        this.input = input;
        this.profile = profile;
        this.shipType = shipType;
        this.partnerShip = coop && partnerShip != null ? partnerShip : shipType;
        this.coop = coop;
        this.listener = listener;

        effects.clear();
        this.world = new GameWorld(effects, skins, settings, audio);
        this.world.setListener(this);
        this.spawner = new WaveSpawner(world);

        createPlayers();
        if (save != null) {
            restoreFromSave(save);
        }
        for (PlayerShip p : players) {
            p.setInputLocked(true); // locked until the 3-2-1 countdown is over
        }
        playCountdownEffect(effects);
    }

    // ---------------------------------------------------------------- setup

    /** Makes one ship (or two in co-op) at the bottom. */
    private void createPlayers() {
        double y = Balance.WORLD_HEIGHT - 120;
        int count = coop ? 2 : 1;
        for (int i = 0; i < count; i++) {
            double x = Balance.WORLD_WIDTH * 0.5 + (coop ? (i == 0 ? -70 : 70) : 0);
            PlayerShip ship = new PlayerShip(i == 0 ? shipType : partnerShip, i, x, y, world);
            ship.setTwinTint(i == 1 && partnerShip == shipType);
            players.add(ship);
            world.addPlayer(ship);
        }
    }

    /** Puts a saved game's stats, skills and score back. */
    private void restoreFromSave(SaveSlot save) {
        PlayerShip ship = players.get(0);
        ship.restoreStats(save.maxHp, save.hp, save.atk, save.moveSpeed, save.fireInterval, save.defense, save.mana);
        for (int i = 0; i < save.skillNames.length; i++) {
            if (save.skillNames[i] == null) {
                continue;
            }
            try {
                Skill skill = Skill.valueOf(save.skillNames[i]);
                ship.learnSkill(skill);
                for (int lv = 1; lv < save.skillLevels[i]; lv++) {
                    ship.learnSkill(skill);
                }
            } catch (IllegalArgumentException ignored) {
                // skill doesn't exist anymore, just skip it
            }
        }
        world.setScore(save.score);
        world.setLevel(save.level);
        nextBossScore = save.nextBossScore;
        spawner.syncToScore(save.score);
    }

    /** 3-2-1 sprite, played in place. Frames 0-60 are stretched over the countdown time. */
    private void playCountdownEffect(EffectSystem effects) {
        EffectPresets.countdown(effects, Balance.WORLD_WIDTH * 0.5, Balance.WORLD_HEIGHT * 0.42,
                1.25, Balance.COUNTDOWN_SECONDS);
    }

    // --------------------------------------------------------------- update

    /** One game tick: phase logic first, then the world, then boss/game over checks. */
    public void update(double dt) {
        starfield.update(dt);
        if (phase != Phase.COUNTDOWN && phase != Phase.GAME_OVER) {
            playSeconds += dt;
        }

        switch (phase) {
            case COUNTDOWN -> updateCountdown(dt);
            case COMBAT -> updateCombat(dt);
            case BOSS_TRANSITION -> updateBossTransition(dt);
            case BOSS_FIGHT -> updateBossFight(dt);
            default -> { }
        }

        world.update(dt);

        if (defeatedBoss != null) {
            onBossDefeated(defeatedBoss);
            defeatedBoss = null;
        }
        checkGameOver(dt);
    }

    /** Waits out the 3-2-1, then unlocks the ships. */
    private void updateCountdown(double dt) {
        countdownElapsed += dt;
        if (countdownElapsed >= Balance.COUNTDOWN_SECONDS) {
            phase = Phase.COMBAT;
            for (PlayerShip p : players) {
                p.setInputLocked(false);
            }
        }
    }

    /** Normal waves; checks if it's boss time. */
    private void updateCombat(double dt) {
        handlePlayerInput(dt);
        spawner.update(dt);
        combatSinceBoss += dt;
        // both must be true so a lucky fast-scoring run can't rush the boss
        if (world.score() >= nextBossScore && combatSinceBoss >= Balance.BOSS_MIN_COMBAT_SECONDS) {
            beginBossFight();
        }
    }

    /** Stops spawning and starts the black hole cutscene. */
    private void beginBossFight() {
        spawner.setMode(WaveSpawner.Mode.OFF);       // no new enemies, old ones keep falling
        transition = new BossTransition(world, starfield, world.level());
        transition.start();
        phase = Phase.BOSS_TRANSITION;
    }

    /** Runs the cutscene, then starts the fight when it's done. */
    private void updateBossTransition(double dt) {
        handlePlayerInput(dt);   // ships stay controllable until the black hole grabs them
        transition.update(dt);
        if (transition.getBoss() != null) {
            boss = transition.getBoss();
        }
        if (transition.isFinished()) {
            spawner.setMode(WaveSpawner.Mode.BOSS_MINIONS);
            phase = Phase.BOSS_FIGHT;
        }
    }

    /** Boss fight tick (players + boss helpers). */
    private void updateBossFight(double dt) {
        handlePlayerInput(dt);
        spawner.update(dt);
    }

    /** Which keys a player uses (solo accepts both WASD and arrows). */
    private PlayerControls controlsFor(int playerIndex) {
        if (!coop) {
            return PlayerControls.solo();
        }
        return playerIndex == 0 ? PlayerControls.player1() : PlayerControls.player2();
    }

    /** Moves, shoots and casts skills for every player. */
    private void handlePlayerInput(double dt) {
        for (int i = 0; i < players.size(); i++) {
            PlayerShip ship = players.get(i);
            PlayerControls controls = controlsFor(i);
            ship.moveByInput(input.axisX(controls), input.axisY(controls), dt,
                    Balance.WORLD_WIDTH, Balance.WORLD_HEIGHT);
            if (input.isFiring(controls)) {
                ship.tryFire();
            }
            for (int slot = 0; slot < Balance.PLAYER_SKILL_SLOTS; slot++) {
                if (input.wasPressed(controls.skillKey(slot))) {
                    ship.useSkill(slot);
                }
            }
        }
    }

    // ---------------------------------------------------------- boss reward

    /** Boss is dead: clear the screen and send the loot orbs. */
    private void onBossDefeated(Enemy defeated) {
        phase = Phase.BOSS_REWARD;
        spawner.setMode(WaveSpawner.Mode.OFF);
        world.clearHostiles();

        // Boss loot isn't a normal pickup: two life-steal orbs fly straight to every living ship
        rewardsPending = 0;
        for (PlayerShip p : players) {
            if (!p.isActive()) {
                continue;
            }
            rewardsPending += 2;
            world.spawnFlight(EffectType.LIFE_STEAL_OWN, defeated.getX(), defeated.getY(), p, this::onRewardOrbArrived);
            world.spawnFlight(EffectType.LIFE_STEAL_ELECTRIC, defeated.getX(), defeated.getY(), p, this::onRewardOrbArrived);
        }
        if (rewardsPending == 0) {
            grantBossReward();
        }
    }

    /** Counts the orbs; the last one triggers the reward. */
    private void onRewardOrbArrived() {
        rewardsPending--;
        if (rewardsPending == 0 && phase == Phase.BOSS_REWARD) {
            grantBossReward();
        }
    }

    /** Revive, stat bonus, next stage, then the skill picks. */
    private void grantBossReward() {
        int clearedLevel = world.level();
        pendingPicks.clear();
        for (PlayerShip p : players) {
            if (!p.isActive()) {
                revivePartner(p);       // co-op: a fallen player comes back once the boss is down
            }
            if (p.isActive()) {
                p.applyBossReward();
                pendingPicks.add(p);
            }
        }
        world.setLevel(clearedLevel + 1);
        nextBossScore += Difficulty.bossScoreStep(clearedLevel + 1);
        for (PlayerShip p : players) {
            profile.onStageCleared(clearedLevel, p.getShipType());
        }

        phase = Phase.SKILL_PICK;
        requestNextPick();
    }

    /** Stands a dead co-op player back up next to the survivor: half health, short grace time. */
    private void revivePartner(PlayerShip fallen) {
        PlayerShip buddy = world.nearestPlayer(Balance.WORLD_WIDTH * 0.5, Balance.WORLD_HEIGHT);
        double x = buddy == null ? Balance.WORLD_WIDTH * 0.5 : buddy.getX() + (fallen.getPlayerIndex() == 0 ? -90 : 90);
        x = Math.max(60, Math.min(Balance.WORLD_WIDTH - 60, x));
        fallen.revive(Balance.REVIVE_HP_FRACTION, x, Balance.WORLD_HEIGHT - 120);
        EffectPresets.parry(world.effects(), fallen.getX(), fallen.getY(), 1.2);
        world.effects().spawnShockwave(fallen.getX(), fallen.getY());
        gameOverTimer = 0.0;
    }

    /** Asks the UI for the next player's skill pick, or goes back to the waves. */
    private void requestNextPick() {
        while (!pendingPicks.isEmpty()) {
            PlayerShip next = pendingPicks.peek();
            List<Skill> offers = rollOffers(next);
            if (!offers.isEmpty()) {
                listener.onSkillPickRequested(next, offers);
                return;
            }
            pendingPicks.poll(); // nothing left to learn for this ship
        }
        resumeNormalWaves();
    }

    /** Three different skills the ship hasn't maxed yet. */
    private List<Skill> rollOffers(PlayerShip ship) {
        List<Skill> pool = new ArrayList<>();
        for (Skill skill : Skill.values()) {
            if (ship.getSkillLevel(skill) < SkillSlot.MAX_LEVEL) {
                pool.add(skill);
            }
        }
        Collections.shuffle(pool, world.random());
        // at most one passive per set of cards
        List<Skill> offers = new ArrayList<>();
        boolean passiveTaken = false;
        for (Skill skill : pool) {
            if (offers.size() >= 3) {
                break;
            }
            if (skill.isPassive()) {
                if (passiveTaken) {
                    continue;
                }
                passiveTaken = true;
            }
            offers.add(skill);
        }
        return offers;
    }

    /** UI calls this once the player picked a skill. */
    public void chooseSkill(Skill skill) {
        chooseSkill(skill, -1);
    }

    /** replaceSlot = slot the player wants to overwrite, or -1 if nothing needs replacing. */
    public void chooseSkill(Skill skill, int replaceSlot) {
        PlayerShip ship = pendingPicks.poll();
        if (ship != null && skill != null) {   // null = the player skipped
            if (replaceSlot >= 0 && ship.needsReplacement(skill)) {
                ship.replaceSkill(replaceSlot, skill);
            } else {
                ship.learnSkill(skill);
            }
        }
        requestNextPick();
    }

    /** Back to normal combat after the boss. */
    private void resumeNormalWaves() {
        transition = null;
        boss = null;
        spawner.syncToScore(world.score());
        combatSinceBoss = 0.0;
        spawner.setMode(WaveSpawner.Mode.NORMAL);
        for (PlayerShip p : players) {
            p.setInputLocked(false);
        }
        phase = Phase.COMBAT;
    }

    // ------------------------------------------------------------ game over

    /** When everybody is dead, wait a moment, then end the run. */
    private void checkGameOver(double dt) {
        if (phase == Phase.GAME_OVER || world.anyPlayerAlive()) {
            return;
        }
        gameOverTimer += dt;
        if (gameOverTimer >= GAME_OVER_DELAY) {
            phase = Phase.GAME_OVER;
            resultStartClock = world.clock();
            for (int i = 0; i < players.size(); i++) {
                resultShips.add(new PlayerShip(i == 0 ? shipType : partnerShip, i, 0, 0, world));
            }
            listener.onGameOver(new GameResult(shipType, coop ? partnerShip : null, world.score(), world.level(),
                    world.getKills(), playSeconds, coop));
        }
    }

    // -------------------------------------------------------------- saving

    /** Safe point to save? (single player, normal combat, no boss) */
    public boolean canSave() {
        return !coop && phase == Phase.COMBAT && players.get(0).isActive();
    }

    /** Snapshot of the single-player run (null if saving isn't allowed now). */
    public SaveSlot createSave() {
        if (!canSave()) {
            return null;
        }
        PlayerShip ship = players.get(0);
        SaveSlot save = new SaveSlot();
        save.shipType = shipType;
        save.score = world.score();
        save.level = world.level();
        save.nextBossScore = nextBossScore;
        save.maxHp = ship.getMaxHp();
        save.hp = ship.getHp();
        save.atk = ship.getBaseAtk();
        save.moveSpeed = ship.getBaseMoveSpeed();
        save.fireInterval = ship.getBaseFireInterval();
        save.defense = ship.getDefense();
        save.mana = ship.getMana();
        for (int i = 0; i < Balance.PLAYER_SKILL_SLOTS; i++) {
            SkillSlot slot = ship.getSkillSlot(i);
            if (slot != null) {
                save.skillNames[i] = slot.getSkill().name();
                save.skillLevels[i] = slot.getLevel();
            }
        }
        return save;
    }

    // --------------------------------------------------------------- render

    /** Draws background, stars, world, then cutscene/result overlays. */
    public void render(GraphicsContext gc) {
        gc.setFill(switch (Difficulty.stageTheme(world.level())) {
            case 2 -> Color.rgb(19, 11, 34);     // haunted purple
            case 3 -> Color.rgb(30, 11, 16);     // ember red
            default -> Color.rgb(11, 14, 28);
        });
        gc.fillRect(0, 0, Balance.WORLD_WIDTH, Balance.WORLD_HEIGHT);
        starfield.render(gc, 0.45);
        world.render(gc);

        if (phase == Phase.COUNTDOWN && !world.effects().hasSprite(EffectType.COUNTDOWN)) {
            drawFallbackCountdown(gc);
        }
        if (transition != null) {
            transition.renderOverlay(gc);
        }
        if (phase == Phase.GAME_OVER) {
            renderResultBackdrop(gc);
        }
    }

    /** Plain number if countdown.png is missing. */
    private void drawFallbackCountdown(GraphicsContext gc) {
        int number = Math.max(1, 3 - (int) Math.floor(countdownElapsed));
        gc.setFill(Color.web("#8CC8FF"));
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 72));
        gc.fillText(String.valueOf(number), Balance.WORLD_WIDTH * 0.5 - 22, Balance.WORLD_HEIGHT * 0.42 + 24);
    }

    /** Result screen: dimmed field, scanner in the middle, ship standing on it. */
    private void renderResultBackdrop(GraphicsContext gc) {
        gc.setFill(Color.rgb(5, 8, 20, 0.62));
        gc.fillRect(0, 0, Balance.WORLD_WIDTH, Balance.WORLD_HEIGHT);

        double cx = Balance.WORLD_WIDTH * 0.5;
        double cy = Balance.WORLD_HEIGHT * 0.5;
        // scanner.png: frames 0-78 scan once, then the "OK" frames 60-78 repeat
        double scanTime = world.clock() - resultStartClock;
        int frame = world.effects().frameAt(EffectType.SCANNER, Math.max(0.0, scanTime));
        if (frame > 78) {
            frame = 60 + (frame - 60) % 19;
        }
        boolean scannerDrawn = world.effects().drawFrame(gc, EffectType.SCANNER, frame, cx, cy, 3.4, 3.4, 0.0, 0.95);
        if (scannerDrawn) {
            drawScanLine(gc, cx, cy, scanTime);
        } else {
            gc.setStroke(Color.web("#4da3ff", 0.7));
            gc.setLineWidth(3);
            double r = 110 + 8 * Math.sin(world.clock() * 3);
            gc.strokeOval(cx - r, cy - r, r * 2, r * 2);
        }
        for (int i = 0; i < resultShips.size(); i++) {
            double offset = (i - (resultShips.size() - 1) / 2.0) * 90;
            gc.save();
            gc.translate(cx + offset, cy);
            gc.scale(2.4, 2.4);
            resultShips.get(i).render(gc);
            gc.restore();
        }
    }

    /** White line sweeping up and down inside the scan brackets (0.5 s - 1.9 s). */
    private void drawScanLine(GraphicsContext gc, double cx, double cy, double scanTime) {
        double progress = (scanTime - 0.5) / 1.4;
        if (progress < 0.0 || progress > 1.0) {
            return;
        }
        double wave = progress < 0.5 ? progress * 2.0 : (1.0 - progress) * 2.0;   // down, then back up
        double localY = 20.0 + 36.0 * wave;                                        // inside the brackets (frame pixels)
        double screenY = cy + (localY - 38.0) * 3.4;
        gc.save();
        gc.setStroke(Color.web("#e8fff0", 0.9));
        gc.setLineWidth(2.5);
        gc.strokeLine(cx + (27 - 41) * 3.4, screenY, cx + (56 - 41) * 3.4, screenY);
        gc.restore();
    }

    // ------------------------------------------------ GameWorld.Listener

    @Override
    public void onPlayerDamaged(PlayerShip player) {
        listener.onPlayerDamaged(player);
    }

    @Override
    public void onPlayerDied(PlayerShip player) {
        // game over gets detected in update() after a short delay so the explosion stays visible
    }

    @Override
    public void onEnemyHit(Enemy enemy) {
        if (enemy.isBoss()) {
            listener.onBossDamaged();
        }
    }

    @Override
    public void onEnemyKilled(Enemy enemy) {
        if (enemy.isBoss()) {
            defeatedBoss = enemy;
        }
    }

    // --------------------------------------------------------------- music

    /**
     * Which track fits right now (null = silence). Black-hole cutscene is quiet on purpose,
     * then the boss theme comes in when the fight starts.
     */
    public AudioManager.Track wantedMusic() {
        return switch (phase) {
            case BOSS_TRANSITION, GAME_OVER -> null;
            case BOSS_FIGHT, BOSS_REWARD -> AudioManager.Track.BOSS;
            default -> Difficulty.stageTheme(world.level()) == 1
                    ? AudioManager.Track.STAGE_1 : AudioManager.Track.STAGE_2_3;
        };
    }

    // ------------------------------------------------------------- getters

    public Phase getPhase() { return phase; }
    public GameWorld getWorld() { return world; }
    public List<PlayerShip> getPlayers() { return players; }
    public boolean isCoop() { return coop; }
    public ShipType getShipType() { return shipType; }
    public int getScore() { return world.score(); }
    public int getLevel() { return world.level(); }
    public double getPlaySeconds() { return playSeconds; }

    /** The boss while it's on the field, otherwise null. HUD uses it to switch to the boss layout. */
    public BossShip getBoss() {
        return (boss != null && boss.isActive()) ? boss : null;
    }
}
