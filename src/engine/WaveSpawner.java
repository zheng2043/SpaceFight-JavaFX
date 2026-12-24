package engine;

import model.Critters;
import model.Enemy;
import model.EliteEnemy;
import model.GruntEnemy;
import model.LaserEnemy;
import model.Meteor;

/** Decides what falls from the sky and when. Numbers come from Balance and Difficulty. */
public class WaveSpawner {

    /** What the spawner is allowed to do. */
    public enum Mode {
        /** Normal waves: meteors, elites and whatever the stage theme brings. */
        NORMAL,
        /** Boss fight: a few grunts (stage 1 only), nothing else. */
        BOSS_MINIONS,
        /** Nothing new appears (before/after the boss). */
        OFF
    }

    /** Where a laser squad comes from. */
    private enum SquadType { TOP, SIDES, BOTH }

    private final GameWorld world;
    private Mode mode = Mode.NORMAL;

    private double meteorTimer = 2.0;
    private double gruntTimer = 1.0;
    private double snakeCooldown = 8.0;
    private double laserCooldown = 10.0;
    private double minionTimer = 4.0;

    // snake being released one link at a time
    private int snakeLinksLeft = 0;
    private double snakeLinkTimer = 0.0;
    private double snakePathX = 0.0;
    private double snakeSpeed = 0.0;

    // stage 2/3 critter timers
    private double eyeballTimer = 7.0;
    private double ghostTimer = 5.0;
    private double jellyTimer = 5.0;
    private double skullTimer = 4.0;

    private int nextEliteScore = Balance.ELITE_FIRST_SCORE;

    /** Needs the world to spawn into. */
    public WaveSpawner(GameWorld world) {
        this.world = world;
    }

    /** Switches between normal / boss / off. */
    public void setMode(Mode mode) {
        this.mode = mode;
    }

    /** After loading a save: skip elite thresholds we already passed. */
    public void syncToScore(int score) {
        nextEliteScore = Balance.ELITE_FIRST_SCORE;
        while (nextEliteScore <= score) {
            nextEliteScore += Balance.ELITE_SCORE_STEP;
        }
    }

    /** Runs the spawner for the current mode. */
    public void update(double dt) {
        switch (mode) {
            case NORMAL -> updateNormal(dt);
            case BOSS_MINIONS -> updateBossMinions(dt);
            case OFF -> { }
        }
    }

    // --------------------------------------------------------- normal waves

    /** Meteors + elites for every stage, then the stage-specific enemies. */
    private void updateNormal(double dt) {
        int score = world.score();
        double pace = Difficulty.spawnIntervalScale(score);

        meteorTimer -= dt;
        if (meteorTimer <= 0) {
            world.spawnEnemy(new Meteor(world, randomX(40)));
            meteorTimer = (1.8 + world.random().nextDouble() * 1.4) * pace;
        }

        // elites don't block other enemy types, everything can be on screen at once
        if (countAlive(EliteEnemy.class) + countAlive(Critters.BatElite.class) == 0 && score >= nextEliteScore) {
            int theme = Difficulty.stageTheme(world.level());
            world.spawnEnemy(theme == 1 ? new EliteEnemy(world, randomX(200))
                    : new Critters.BatElite(world, randomX(200), theme == 3));
            nextEliteScore += Balance.ELITE_SCORE_STEP;
        }

        switch (Difficulty.stageTheme(world.level())) {
            case 2 -> updateHauntedStage(dt, pace);
            case 3 -> updateInfernoStage(dt, pace);
            default -> updateShipStage(dt, pace, score);
        }
    }

    /** Stage 1: grunts, snakes, laser squads. */
    private void updateShipStage(double dt, double pace, int score) {
        gruntTimer -= dt;
        snakeCooldown -= dt;
        laserCooldown -= dt;

        if (gruntTimer <= 0 && countSolo() < 4) {
            world.spawnEnemy(GruntEnemy.solo(world, randomX(40)));
            gruntTimer = (2.0 + world.random().nextDouble() * 1.2) * pace;
        }
        if (snakeCooldown <= 0 && score >= 200 && !snakeActive()) {
            startSnake();
            snakeCooldown = 12.0 * pace;
        }
        if (laserCooldown <= 0 && score >= 500 && spawnLaserSquad()) {
            laserCooldown = (7.0 + world.random().nextDouble() * 5.0) * pace;
        }
        releaseSnakeLinks(dt);
    }

    // ------------------------------------------------------- stage 2 and 3

    /**
     * Stage 2: eyeballs take the place of the laser squads (one or two, they hover and shoot),
     * plus one shooting ghost at a time. The bat elite comes from the elite timer.
     */
    private void updateHauntedStage(double dt, double pace) {
        eyeballTimer -= dt;
        ghostTimer -= dt;
        if (eyeballTimer <= 0 && countAlive(Critters.Eyeball.class) == 0) {
            int count = 1 + world.random().nextInt(Balance.EYEBALL_MAX_ALIVE);
            for (int i = 0; i < count; i++) {
                world.spawnEnemy(new Critters.Eyeball(world, randomX(160)));
            }
            eyeballTimer = (9.0 + world.random().nextDouble() * 4.0) * pace;
        }
        if (ghostTimer <= 0 && countAlive(Critters.Ghost.class) < Balance.GHOST_MAX_ALIVE) {
            world.spawnEnemy(new Critters.Ghost(world, randomX(120)));
            ghostTimer = (5.0 + world.random().nextDouble() * 3.0) * pace;
        }
    }

    /**
     * Stage 3: jellyfish take the place of the laser squads, skulls dash now and then,
     * one ghost at a time. The dark bat elite comes from the elite timer.
     */
    private void updateInfernoStage(double dt, double pace) {
        jellyTimer -= dt;
        skullTimer -= dt;
        ghostTimer -= dt;
        if (jellyTimer <= 0 && countAlive(Critters.Jellyfish.class) == 0) {
            int count = 1 + world.random().nextInt(Balance.JELLYFISH_MAX_ALIVE);
            for (int i = 0; i < count; i++) {
                world.spawnEnemy(new Critters.Jellyfish(world, randomX(160)));
            }
            jellyTimer = (9.0 + world.random().nextDouble() * 4.0) * pace;
        }
        if (skullTimer <= 0 && countAlive(Critters.Skull.class) < Balance.SKULL_MAX_ALIVE) {
            world.spawnEnemy(new Critters.Skull(world, randomX(80), world.random().nextBoolean()));
            skullTimer = (4.5 + world.random().nextDouble() * 2.5) * pace;
        }
        if (ghostTimer <= 0 && countAlive(Critters.Ghost.class) < Balance.GHOST_MAX_ALIVE) {
            world.spawnEnemy(new Critters.Ghost(world, randomX(120)));
            ghostTimer = (7.0 + world.random().nextDouble() * 3.0) * pace;
        }
    }

    // ---------------------------------------------------------------- snake

    /** Is a snake still being released or still alive? */
    private boolean snakeActive() {
        if (snakeLinksLeft > 0) {
            return true;
        }
        for (Enemy e : world.getEnemyList()) {
            if (e instanceof GruntEnemy g && g.getFormation() == GruntEnemy.Formation.SNAKE && g.isActive()) {
                return true;
            }
        }
        return false;
    }

    /** Starts a new snake formation. */
    private void startSnake() {
        snakeLinksLeft = Difficulty.snakeLength(world.level(), world.score());
        snakeLinkTimer = 0.0;
        snakePathX = randomX(200);
        snakeSpeed = Difficulty.snakeSpeed(world.score());
    }

    /** Spawns the next link when it's time. */
    private void releaseSnakeLinks(double dt) {
        if (snakeLinksLeft <= 0) {
            return;
        }
        snakeLinkTimer -= dt;
        if (snakeLinkTimer <= 0) {
            world.spawnEnemy(GruntEnemy.snakeLink(world, snakePathX, snakeSpeed));
            snakeLinksLeft--;
            snakeLinkTimer = Balance.SNAKE_LINK_SPACING / snakeSpeed;   // same gap between links at any speed
        }
    }

    // ---------------------------------------------------------------- lasers

    /**
     * Sends in a laser squad (2-3 from the top, 2-3 from the sides, or both) as long as there's
     * room under the limit of 6. Whole squad slides the same random 1-2 s, then aims and fires together.
     * Returns false when there was no room.
     */
    private boolean spawnLaserSquad() {
        int room = Balance.LASER_ENEMY_MAX_ALIVE - countAlive(LaserEnemy.class);
        if (room < 2) {
            return false;
        }
        double warning = Difficulty.laserWarningSeconds(world.score());
        double slideSeconds = Balance.LASER_SLIDE_MIN_SECONDS
                + world.random().nextDouble() * (Balance.LASER_SLIDE_MAX_SECONDS - Balance.LASER_SLIDE_MIN_SECONDS);
        boolean angled = world.level() >= 2;

        SquadType type = SquadType.values()[world.random().nextInt(SquadType.values().length)];
        if (type == SquadType.BOTH && room < 4) {
            type = world.random().nextBoolean() ? SquadType.TOP : SquadType.SIDES;
        }
        int topShips = 0;
        int sideShips = 0;
        switch (type) {
            case TOP -> topShips = Math.min(room, 2 + world.random().nextInt(2));
            case SIDES -> sideShips = Math.min(room, 2 + world.random().nextInt(2));
            case BOTH -> {
                topShips = 2 + world.random().nextInt(2);
                sideShips = Math.min(room - topShips, 2 + world.random().nextInt(2));
            }
        }
        if (topShips > 0) {
            spawnTopLasers(topShips, warning, slideSeconds, angled);
        }
        if (sideShips > 0) {
            spawnSideLasers(sideShips, warning, slideSeconds, angled);
        }
        return true;
    }

    /** Ships come in from the top, slide left/right together (same spacing), then shoot down. */
    private void spawnTopLasers(int count, double warning, double slideSeconds, boolean angled) {
        double w = Balance.WORLD_WIDTH;
        double spacing = count == 2 ? 260 : 200;
        double span = (count - 1) * spacing;
        double margin = 80;
        double firstX = margin + world.random().nextDouble() * (w - 2 * margin - span);

        // slide toward the side with more room
        double roomRight = (w - margin) - (firstX + span);
        double roomLeft = firstX - margin;
        int direction = roomRight >= roomLeft ? 1 : -1;
        double maxTravel = Math.max(roomRight, roomLeft);

        for (int i = 0; i < count; i++) {
            double x = firstX + i * spacing;
            world.spawnEnemy(new LaserEnemy(world, x, -40, x, 70, Math.PI / 2 + tilt(angled), warning,
                    LaserEnemy.Axis.HORIZONTAL, direction, slideSeconds, maxTravel));
        }
    }

    /** Ships come in from left and right edges, slide up/down together, then shoot across. */
    private void spawnSideLasers(int count, double warning, double slideSeconds, boolean angled) {
        double h = Balance.WORLD_HEIGHT;
        double w = Balance.WORLD_WIDTH;
        double spacing = 150;                       // rows alternate between left and right edge
        double span = (count - 1) * spacing;
        double top = 120;
        double bottom = h - 170;
        double firstY = top + world.random().nextDouble() * Math.max(1.0, bottom - top - span);

        double roomDown = bottom - (firstY + span);
        double roomUp = firstY - top;
        int direction = roomDown >= roomUp ? 1 : -1;
        double maxTravel = Math.max(roomDown, roomUp);

        for (int i = 0; i < count; i++) {
            double y = firstY + i * spacing;
            boolean fromLeft = i % 2 == 0;
            if (fromLeft) {
                world.spawnEnemy(new LaserEnemy(world, -40, y, 36, y, tilt(angled), warning,
                        LaserEnemy.Axis.VERTICAL, direction, slideSeconds, maxTravel));
            } else {
                world.spawnEnemy(new LaserEnemy(world, w + 40, y, w - 36, y, Math.PI + tilt(angled), warning,
                        LaserEnemy.Axis.VERTICAL, direction, slideSeconds, maxTravel));
            }
        }
    }

    /** Beams are tilted by a random 12-28 degrees on later loops (aim line tilts too). */
    private double tilt(boolean angled) {
        if (!angled) {
            return 0.0;
        }
        double degrees = 12 + world.random().nextDouble() * 16;
        return Math.toRadians(world.random().nextBoolean() ? degrees : -degrees);
    }

    // ----------------------------------------------------------------- boss

    /** Occasional grunt during the stage 1 boss fight. */
    private void updateBossMinions(double dt) {
        if (Difficulty.stageTheme(world.level()) != 1) {
            return;     // stage 2/3 bosses call their own helpers
        }
        minionTimer -= dt;
        if (minionTimer <= 0 && countAlive(GruntEnemy.class) < 3) {
            world.spawnEnemy(GruntEnemy.solo(world, randomX(60)));
            minionTimer = 5.0;
        }
    }

    // -------------------------------------------------------------- helpers

    /** How many solo grunts are alive. */
    private int countSolo() {
        int count = 0;
        for (Enemy e : world.getEnemyList()) {
            if (e instanceof GruntEnemy g && g.getFormation() == GruntEnemy.Formation.SOLO && g.isActive()) {
                count++;
            }
        }
        return count;
    }

    /** How many enemies of this class are alive. */
    private int countAlive(Class<? extends Enemy> type) {
        int count = 0;
        for (Enemy e : world.getEnemyList()) {
            if (type.isInstance(e) && e.isActive()) {
                count++;
            }
        }
        return count;
    }

    /** Random x with a margin from the edges. */
    private double randomX(double margin) {
        return margin + world.random().nextDouble() * (Balance.WORLD_WIDTH - margin * 2);
    }
}
