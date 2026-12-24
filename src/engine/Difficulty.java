package engine;

/** Score-based difficulty curves. Pure functions, easy to test and tweak. */
public final class Difficulty {

    /** Static helper, no instances. */
    private Difficulty() {
    }

    /** Solo grunt fall speed: +12 px/s per 500 points, capped at 210. */
    public static double gruntFallSpeed(int score) {
        double speed = Balance.GRUNT_FALL_SPEED + (score / 500) * Balance.GRUNT_FALL_SPEED_PER_500;
        return Math.min(Balance.GRUNT_FALL_SPEED_MAX, speed);
    }

    /** Meteors speed up with score too. */
    public static double meteorFallSpeed(int score) {
        double speed = Balance.METEOR_FALL_SPEED + (score / 500) * Balance.METEOR_FALL_SPEED_PER_500;
        return Math.min(Balance.METEOR_FALL_SPEED_MAX, speed);
    }

    /** Snake length: starts at 5, +1 per stage or per 1500 points, max 8. */
    public static int snakeLength(int level, int score) {
        int length = Balance.SNAKE_BASE_LENGTH + (level - 1) + score / 1500;
        return Math.min(Balance.SNAKE_MAX_LENGTH, length);
    }

    /** Snake speed: always a bit faster than a lone grunt. */
    public static double snakeSpeed(int score) {
        return Math.min(Balance.SNAKE_SPEED_MAX, gruntFallSpeed(score) * Balance.SNAKE_SPEED_FACTOR);
    }

    /** Chance a solo grunt shoots: 0% at the start, 25% at 5000 points. */
    public static double gruntShootChance(int score) {
        double t = Math.min(1.0, score / (double) Balance.GRUNT_MAX_SHOOT_CHANCE_SCORE);
        return t * Balance.GRUNT_MAX_SHOOT_CHANCE;
    }

    /** Laser ship warning time: 1.4 s, shrinking with score, never under 0.5 s. */
    public static double laserWarningSeconds(int score) {
        double warning = Balance.LASER_WARNING_START - 0.1 * (score / 500);
        return Math.max(Balance.LASER_WARNING_MIN, warning);
    }

    /** How many rams an elite does: 2^stage (2, 4, ...), capped at 15. */
    public static int eliteRamCount(int level) {
        int rams = 1 << Math.min(Math.max(level, 1), 10);
        return Math.min(Balance.ELITE_MAX_RAMS, rams);
    }

    /** Elite health = hits needed (30, 50, 70...) x the player's attack at that stage. */
    public static double eliteHp(int level) {
        int hits = Balance.ELITE_HITS_STAGE_1 + Balance.ELITE_HITS_PER_STAGE * (level - 1);
        double atk = Balance.ELITE_REFERENCE_ATK + Balance.BOSS_REWARD_ATK_BONUS * (level - 1);
        return hits * atk;
    }

    /**
     * Which "look" a stage uses: 1 = original ships, 2 = ghostly critters, 3 = fire + jellyfish.
     * After stage 3 it loops (stage 4 = theme 1 again, but harder).
     */
    public static int stageTheme(int level) {
        return (Math.max(level, 1) - 1) % 3 + 1;
    }

    /** Points between bosses: 1500, 2000, 2500... (added on top of the last boss). */
    public static int bossScoreStep(int level) {
        return Balance.BOSS_BASE_STEP + Balance.BOSS_STEP_GROWTH * (level - 1);
    }

    /** Boss health grows by 1000 per stage. */
    public static double bossHp(int level) {
        return Balance.BOSS_BASE_HP + (level - 1) * Balance.BOSS_HP_PER_LEVEL;
    }

    /** Enemy damage +12% per stage (max x3) so a buffed player doesn't trivialize late stages. */
    public static double enemyDamageScale(int level) {
        return Math.min(3.0, 1.0 + 0.12 * (level - 1));
    }

    /** Grunt health +10% per stage (max x3). Meteors, elites and bosses have their own rules. */
    public static double enemyHpScale(int level) {
        return Math.min(3.0, 1.0 + 0.10 * (level - 1));
    }

    /** Spawn interval multiplier: higher score = busier sky (min 0.5). */
    public static double spawnIntervalScale(int score) {
        return Math.max(0.5, 1.0 - score / 8000.0);
    }
}
