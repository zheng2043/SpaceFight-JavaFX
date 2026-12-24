package engine;

/** Every tunable number in the game. Want to rebalance? Change it here, nowhere else. */
public final class Balance {

    /** Constants only, no instances. */
    private Balance() {
    }

    // ---------------------------------------------------------------- world
    public static final int WORLD_WIDTH = 960;
    public static final int WORLD_HEIGHT = 640;

    /** Set to true while testing to unlock every ship without playing to stage 3. */
    public static final boolean DEBUG_UNLOCK_ALL_SHIPS = false;

    // --------------------------------------------------------------- player
    /** Tiny grace time after a hit, just enough so one bullet can't hit twice. */
    public static final double PLAYER_INVULN_SECONDS = 0.1;
    public static final int PLAYER_MAX_MANA = 3;
    /** Arcane Reservoir can raise the cap to this. */
    public static final int PLAYER_MAX_MANA_CAP = 6;
    public static final int PLAYER_SKILL_SLOTS = 3;
    /** Each defense point removes 1 damage, but never more than half of a hit. */
    public static final double MAX_DEFENSE_REDUCTION = 0.5;
    /** Per-enemy cooldown for body hits from elites/bosses (they don't explode on contact). */
    public static final double CONTACT_HIT_COOLDOWN = 0.6;

    // Boss reward growth (per boss defeated)
    public static final double BOSS_REWARD_HP_MULTIPLIER = 1.15;
    public static final double BOSS_REWARD_ATK_BONUS = 5.0;
    public static final double BOSS_REWARD_SPEED_BONUS = 15.0;
    public static final double BOSS_REWARD_FIRE_INTERVAL_CUT = 0.02;
    public static final double MIN_FIRE_INTERVAL = 0.10;

    // -------------------------------------------------------------- weapons
    public static final double BULLET_SPEED = 720.0;
    public static final double CANNON_SPEED = 520.0;
    public static final double MINI_MISSILE_SPEED = 380.0;
    public static final int CANNON_SPLIT_COUNT = 5;
    /** A shell only splits when it hits an enemy, and only 1 time in 3. */
    public static final double CANNON_SPLIT_CHANCE = 1.0 / 3.0;
    /** Each mini missile does ATK / 5 (20 / 5 = 4 at the start). */
    public static final int ARTILLERY_BURST_LIMIT = 10;
    public static final double ARTILLERY_OVERHEAT_SECONDS = 1.5;
    public static final double ARTILLERY_RESET_IDLE_SECONDS = 2.0;
    public static final double LASER_SHOT_SECONDS = 0.16;
    /** Same width as a normal bullet, the laser ship is precise, not a wide beam. */
    public static final double LASER_SHOT_WIDTH = 8.0;
    /** Laser comes in bursts: 2 bolts 0.1 s apart, then a 0.5 s pause. */
    /** Beam stops under the top HUD bar. */
    public static final double LASER_TOP_LIMIT = 60.0;

    // ---------------------------------------------------------- grunt enemy
    public static final double GRUNT_HP = 40.0;
    public static final double GRUNT_DAMAGE = 15.0;
    public static final double GRUNT_FALL_SPEED = 90.0;
    public static final double GRUNT_FALL_SPEED_PER_500 = 12.0;
    public static final double GRUNT_FALL_SPEED_MAX = 210.0;
    /** Snake links move 30% faster than a lone grunt (capped) and keep this gap between them. */
    public static final double SNAKE_SPEED_FACTOR = 1.3;
    public static final double SNAKE_SPEED_MAX = 250.0;
    public static final double SNAKE_LINK_SPACING = 42.0;
    public static final double SNAKE_WAVELENGTH = 450.0;
    public static final int SNAKE_BASE_LENGTH = 5;
    public static final int SNAKE_MAX_LENGTH = 8;
    public static final double GRUNT_MAX_SHOOT_CHANCE = 0.25;
    public static final int GRUNT_MAX_SHOOT_CHANCE_SCORE = 5000;
    public static final double GRUNT_BULLET_SPEED = 260.0;
    public static final int GRUNT_SCORE = 10;
    public static final int SNAKE_SCORE = 15;
    /** Health packs drop 1/10 as often as before (was 16.8%), mana stars 1/5 (was 11.2%). */
    public static final double GRUNT_HEART_DROP_CHANCE = 0.0168;
    public static final double GRUNT_MANA_DROP_CHANCE = 0.04;

    // -------------------------------------------------------- laser enemy
    public static final double LASER_ENEMY_DAMAGE = 25.0;
    public static final double LASER_ENEMY_ENTRY_SPEED = 130.0;
    /** Laser ships slide sideways (top ones) or up/down (side ones) before they aim. */
    public static final double LASER_ENEMY_SLIDE_SPEED = 150.0;
    public static final double LASER_SLIDE_MIN_SECONDS = 1.0;
    public static final double LASER_SLIDE_MAX_SECONDS = 2.0;
    public static final int LASER_ENEMY_MAX_ALIVE = 6;
    public static final double LASER_WARNING_START = 1.4;
    public static final double LASER_WARNING_MIN = 0.5;
    public static final double LASER_FIRE_SECONDS = 0.55;
    public static final double LASER_BEAM_WIDTH = 34.0;

    // -------------------------------------------------------- elite enemy
    /** Hits an elite needs from a player of that stage: 30 at stage 1, 50 at stage 2, 70 at 3... */
    public static final int ELITE_HITS_STAGE_1 = 30;
    public static final int ELITE_HITS_PER_STAGE = 20;
    /** Player attack at stage 1 (20) and growth per boss, used to turn hits into HP. */
    public static final double ELITE_REFERENCE_ATK = 20.0;
    public static final double ELITE_RAM_DAMAGE = 35.0;
    public static final double ELITE_BULLET_DAMAGE = 20.0;
    public static final double ELITE_MIN_LIFETIME = 12.0;
    public static final double ELITE_MAX_LIFETIME = 18.0;
    public static final double ELITE_FOLLOW_SECONDS = 3.0;
    public static final double ELITE_LOCK_SECONDS = 0.05;
    public static final double ELITE_DIVE_SPEED = 640.0;
    /** Rams per elite: 2^stage (2, 4, 8...), capped so later stages stay playable. */
    public static final int ELITE_MAX_RAMS = 15;
    public static final int ELITE_SCORE = 120;
    public static final int ELITE_FIRST_SCORE = 600;
    public static final int ELITE_SCORE_STEP = 800;
    public static final int SHIELD_MIN_DEFENSE = 1;
    public static final int SHIELD_MAX_DEFENSE = 3;

    // --------------------------------------------------------------- meteor
    public static final double METEOR_HP = 20.0;
    public static final double METEOR_DAMAGE = 10.0;
    public static final double METEOR_FALL_SPEED = 110.0;
    public static final double METEOR_FALL_SPEED_PER_500 = 14.0;
    public static final double METEOR_FALL_SPEED_MAX = 300.0;
    public static final int METEOR_SCORE = 5;
    public static final int METEOR_TUMBLE_FRAMES = 6;

    // ----------------------------------------------------------------- boss
    /** First boss at 1500 points, every later boss needs 500 more than the one before. */
    public static final int BOSS_BASE_STEP = 1500;
    public static final int BOSS_STEP_GROWTH = 500;
    /** Boss never shows up earlier than this many seconds after the previous one. */
    public static final double BOSS_MIN_COMBAT_SECONDS = 90.0;
    public static final double BOSS_BASE_HP = 2500.0;
    public static final double BOSS_HP_PER_LEVEL = 1000.0;
    public static final double BOSS_BULLET_DAMAGE = 20.0;
    public static final double BOSS_LASER_DAMAGE = 30.0;
    /** Danmaku bullets of the stage 2/3 bosses hit softer than single shots, there are so many. */
    public static final double BOSS_DANMAKU_DAMAGE = 13.0;
    public static final int BOSS_SCORE = 1000;

    // ------------------------------------------------------ stage 2 / 3 critters
    public static final double CRITTER_BULLET_DAMAGE = 10.0;

    // numbers are small on purpose: few monsters, thin health, nice score (stage 2/3 must reach the boss)
    public static final double BAT_HP = 14.0;               // the clones the bat elite sends out
    public static final double BAT_DAMAGE = 10.0;
    public static final double BAT_FALL_SPEED = 150.0;
    public static final double BAT_DIVE_SPEED = 300.0;
    public static final int BAT_SCORE = 12;
    public static final int BAT_CLONE_MAX_ALIVE = 6;        // how many clones a bat elite may have out at once
    public static final double BAT_ELITE_CLONE_SECONDS = 4.5;
    public static final double BAT_ELITE_SHOT_SECONDS = 1.5;

    public static final double EYEBALL_HP = 70.0;
    public static final double EYEBALL_DAMAGE = 18.0;
    public static final int EYEBALL_SCORE = 110;
    public static final int EYEBALL_MAX_ALIVE = 2;

    public static final double GHOST_HP = 45.0;
    public static final double GHOST_DAMAGE = 14.0;
    public static final int GHOST_SCORE = 70;
    public static final int GHOST_MAX_ALIVE = 1;            // only one shooting ghost at a time

    public static final double JELLYFISH_HP = 90.0;
    public static final double JELLYFISH_DAMAGE = 18.0;
    public static final int JELLYFISH_SCORE = 110;
    public static final int JELLYFISH_MAX_ALIVE = 2;

    public static final double SKULL_HP = 45.0;
    public static final double SKULL_DAMAGE = 24.0;
    public static final double SKULL_DASH_SPEED = 400.0;
    public static final int SKULL_SCORE = 60;
    public static final int SKULL_MAX_ALIVE = 2;

    // ------------------------------------------------------------------ co-op
    /** A dead partner comes back after a boss with this share of max health. */
    public static final double REVIVE_HP_FRACTION = 0.5;

    // --------------------------------------------------------------- pickups
    public static final double HEART_HEAL = 80.0;
    public static final int MANA_PACK_AMOUNT = 1;
    public static final double SHIELD_FALL_SPEED = 55.0;
    public static final double PICKUP_LIFETIME_SECONDS = 12.0;

    // -------------------------------------------------------- game feedback
    public static final double FLASH_SECONDS = 0.035;
    public static final double SHAKE_SECONDS = 0.12;
    public static final double SHAKE_AMPLITUDE = 5.0;
    public static final double SHOCKWAVE_START_RADIUS = 10.0;
    public static final double SHOCKWAVE_END_RADIUS = 70.0;
    public static final double SHOCKWAVE_START_ALPHA = 0.7;
    public static final double SHOCKWAVE_SECONDS = 0.45;

    // ------------------------------------------------------------- countdown
    public static final double COUNTDOWN_SECONDS = 3.0;
    public static final int COUNTDOWN_LAST_FRAME = 60;
}
