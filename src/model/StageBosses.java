package model;

import engine.Balance;
import engine.BattleContext;
import engine.Difficulty;
import engine.EffectSystem.EffectType;
import engine.SkinLibrary.Skin;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * The three bosses, one per stage theme. All extend BossShip and only describe attack patterns:
 * Warlord (stage 1): fan, aimed shots, sweeping laser, ring burst.
 * Watcher (stage 2, like the Eye of Cthulhu): locked-on bullet bursts, eyeball dashes, lasers, sparse rings.
 * Skull King (stage 3): skull bullets, sparse fire rain, dash, black holes.
 * Every attack is followed by a short breather with only gentle single shots, so the player can hit back.
 * After stage 3 the order repeats: more health, more damage and faster attacks (see BossShip.attackSpeed).
 */
public final class StageBosses {

    /** Holder class, no instances. */
    private StageBosses() {
    }

    /** Picks the boss for the stage. */
    public static BossShip create(BattleContext ctx, int level) {
        return switch (Difficulty.stageTheme(level)) {
            case 2 -> new Watcher(ctx, level);
            case 3 -> new SkullKing(ctx, level);
            default -> new Warlord(ctx, level);
        };
    }

    /** Damage of one boss bullet. */
    private static double danmakuDamage() {
        return Balance.BOSS_DANMAKU_DAMAGE;
    }

    // ================================================================ stage 1

    /** The original warship boss. */
    public static final class Warlord extends BossShip {

        private double moveClock = 0.0;
        private double fireTimer = 0.8;
        private boolean fanToggle = false;
        private boolean sweepLeftToRight = true;
        private double ringOffset = 0.0;

        // lap 2+ patterns (the attacks of the other bosses, with plain bullets)
        private int burstLeft = 0;
        private double burstGap = 0.0;
        private double secondWaveTimer = -1.0;
        private double fanCenter = Math.PI / 2.0;
        private double lastGapX = -1.0;

        /** Stage 1 boss, stats scale with the level. */
        Warlord(BattleContext ctx, int level) {
            super(ctx, level, 170, 118, 150);
        }

        @Override
        protected int patternCount() {
            return isVeteran() ? 7 : 4;
        }

        @Override
        protected double patternDuration(int pattern) {
            return switch (pattern) {
                case 0 -> 6.0;      // fan
                case 1 -> 5.0;      // aimed
                case 2 -> 5.5;      // sweep
                case 4 -> 6.0;      // lock-on bursts
                case 5 -> 6.5;      // two-wave fan
                case 6 -> 7.0;      // bullet wall with a hole
                default -> 4.5;     // ring burst
            };
        }

        @Override
        protected void onPatternStart(int pattern) {
            burstLeft = 0;
            secondWaveTimer = -1.0;
            lastGapX = -1.0;
            fireTimer = 0.6;
            if (pattern == 2) {
                fireSweepLaser();
            }
        }

        @Override
        protected void runPattern(int pattern, double t, double dt) {
            if (pattern != 2) {
                moveClock += dt;
                setX(Balance.WORLD_WIDTH * 0.5 + 260 * Math.sin(moveClock * 0.6));
            }
            fireTimer -= dt;
            switch (pattern) {
                case 0 -> {
                    if (fireTimer <= 0) {
                        fireTimer = 1.1 * enrage();
                        fireFan();
                    }
                }
                case 1 -> {
                    if (fireTimer <= 0) {
                        fireTimer = 0.35 * enrage();
                        double angle = shootAtPlayer(340, Balance.BOSS_BULLET_DAMAGE, Color.web("#ffb347"));
                        flashMuzzles(Skin.ENEMY_BOSS, angle, 0.6, 0);
                    }
                }
                case 3 -> {
                    if (fireTimer <= 0) {
                        fireTimer = 1.0 * enrage();
                        shootRing(16, ringOffset, 200, danmakuDamage(), Color.web("#ff8a5c"));
                        ringOffset += 0.2;
                        shootFan(3, angleToPlayer(), Math.toRadians(20), 300, Balance.BOSS_BULLET_DAMAGE, Color.web("#ffd479"));
                    }
                }
                case 4 -> lockOnBursts(dt);
                case 5 -> twoWaveFan(dt);
                case 6 -> bulletWall();
                default -> { }   // sweep laser was fired when the pattern started
            }
        }

        /** Lap 2+: five single bullets, each aimed where the player is right then. */
        private void lockOnBursts(double dt) {
            if (burstLeft > 0) {
                burstGap -= dt;
                if (burstGap <= 0) {
                    burstGap = 0.14;
                    burstLeft--;
                    shootSized(getX(), getY() + 40, angleToPlayer(), 360, Balance.BOSS_BULLET_DAMAGE, Color.web("#ffe066"), 9);
                }
            } else if (fireTimer <= 0) {
                burstLeft = 5;
                burstGap = 0.0;
                fireTimer = 1.5 * enrage();
            }
        }

        /** Lap 2+: a wide fan, then 0.5 s later a faster, thinner one on the same angles (it catches up). */
        private void twoWaveFan(double dt) {
            if (fireTimer <= 0 && secondWaveTimer < 0) {
                fireTimer = 2.4 * enrage();
                fanCenter = angleToPlayer();
                for (int i = 0; i < 7; i++) {
                    double a = fanCenter - 0.95 + i * (1.9 / 6.0);
                    shootSized(getX(), getY() + 40, a, 230, Balance.BOSS_BULLET_DAMAGE, Color.web("#ff6fa8"), 9);
                }
                secondWaveTimer = 0.5;
            }
            if (secondWaveTimer >= 0) {
                secondWaveTimer -= dt;
                if (secondWaveTimer < 0) {
                    secondWaveTimer = -1.0;
                    for (int i = 0; i < 4; i++) {
                        double a = fanCenter - 0.95 + i * 2 * (1.9 / 6.0);
                        shootSized(getX(), getY() + 40, a, 360, Balance.BOSS_BULLET_DAMAGE, Color.web("#ffb347"), 9);
                    }
                }
            }
        }

        /** Lap 2+: a row of bullets drops straight down with a wide hole that moves every time. */
        private void bulletWall() {
            if (fireTimer > 0) {
                return;
            }
            fireTimer = 2.4 * enrage();
            double gapX;
            int tries = 0;
            do {
                gapX = 120 + ctx.random().nextDouble() * (Balance.WORLD_WIDTH - 240);
                tries++;
            } while (lastGapX >= 0 && Math.abs(gapX - lastGapX) < 260 && tries < 20);
            lastGapX = gapX;
            for (double x = 30; x <= Balance.WORLD_WIDTH - 30; x += 46) {
                if (Math.abs(x - gapX) >= 95) {
                    shootSized(x, getY() + 40, Math.PI / 2.0, 260, Balance.BOSS_BULLET_DAMAGE, Color.web("#ff8a5c"), 10);
                }
            }
        }

        /** Fan of bullets at the player. */
        private void fireFan() {
            int count = Math.min(13, 7 + 2 * (level - 1));
            double spread = Math.toRadians(110);
            double step = spread / (count - 1);
            double start = Math.PI / 2.0 - spread / 2.0 + (fanToggle ? step * 0.5 : 0.0);
            fanToggle = !fanToggle;
            for (int i = 0; i < count; i++) {
                shootAngle(start + i * step, 230, Balance.BOSS_BULLET_DAMAGE, Color.web("#ff6fa8"));
            }
            flashMuzzles(Skin.ENEMY_BOSS, Math.PI / 2.0, 0.8, 0, 1, 2);
        }

        /** One laser sweeping across the screen, direction alternates each time. */
        private void fireSweepLaser() {
            double fireSeconds = 2.2;
            double sweep = Math.toRadians(70);
            double startAngle = sweepLeftToRight ? Math.PI / 2.0 - sweep / 2.0 : Math.PI / 2.0 + sweep / 2.0;
            double speed = (sweepLeftToRight ? 1 : -1) * sweep / fireSeconds;
            ctx.spawnBeam(new BeamHazard(ctx, getX(), getY() + 20, startAngle, speed,
                    38.0, Balance.BOSS_LASER_DAMAGE * Difficulty.enemyDamageScale(level), 1.0, fireSeconds));
            sweepLeftToRight = !sweepLeftToRight;
        }

        @Override
        protected double restSeconds() {
            return 1.1 / attackSpeed();
        }

        @Override
        protected void runRest(double restTime, double dt) {
            moveClock += dt;
            setX(Balance.WORLD_WIDTH * 0.5 + 260 * Math.sin(moveClock * 0.6));
        }

        @Override
        protected void drawBody(GraphicsContext gc) {
            if (drawSkin(gc, Skin.ENEMY_BOSS)) {
                return;
            }
            // no picture: plain hull
            Color hull = flashTint(Color.web("#7d3cff"));
            fillBeveled(gc,
                    new double[]{0, 40, 75, 60, 30, 14, -14, -30, -60, -75, -40},
                    new double[]{30, 22, -2, -22, -30, -22, -22, -30, -22, -2, 22}, hull);
            gc.setFill(flashTint(Color.web("#3b1d7a")));
            gc.fillRect(-36, -8, 72, 14);
            double pulse = 0.5 + 0.5 * Math.sin(ctx.clock() * 5.0);
            gc.setFill(Color.web("#ff4d6d", 0.5 + 0.5 * pulse));
            gc.fillOval(-12, -6, 24, 24);
            gc.setFill(Color.WHITE);
            gc.fillOval(-4, 2, 8, 8);
        }
    }

    // ================================================================ stage 2

    /**
     * Giant floating eye, inspired by the Eye of Cthulhu. Four attacks:
     * 0 lock-on bursts (several single bullets, each aimed where the player is right now),
     * 1 eyeball dashes (shakes + red line, then rams where you stood),
     * 2 a sparse ring wave, 3 eye lasers.
     * After every attack it hovers and fires one slow bullet at a time.
     */
    public static final class Watcher extends BossShip {

        private static final Color RING_COLOR = Color.web("#c58bff");
        private static final Color LOCK_COLOR = Color.web("#ffe066");
        private static final Color SINGLE_COLOR = Color.web("#9dff6e");

        // eyeball dash timing (seconds, before the speed scaling)
        private static final double DASH_WARN = 0.85;
        private static final double DASH_TIME = 0.7;
        private static final double DASH_BACK = 0.95;
        private static final double DASH_SPEED = 640.0;
        private static final double HOVER_Y = 175.0;

        private enum Dash { WARN, GO, BACK }

        private double moveClock = 0.0;
        private double fireTimer = 0.0;
        private double ringOffset = 0.0;
        private double burstTimer = 0.0;     // lock-on bursts have their own clock so they can run beside other attacks
        private double ringTimer = 0.0;      // same for the ring waves
        private double dropTimer = 0.0;      // bullets left behind while dashing

        // lock-on bursts
        private int burstLeft = 0;
        private double burstGap = 0.0;

        // dashes
        private Dash dash = Dash.WARN;
        private double dashTimer = 0.0;
        private double dashDx = 0.0;
        private double dashDy = 1.0;
        private double shakeX = 0.0;

        /** Stage 2 boss. */
        Watcher(BattleContext ctx, int level) {
            super(ctx, level, 150, 150, HOVER_Y);
        }

        @Override
        protected int patternCount() {
            return 4;
        }

        /** One dash round (warn + go + back) in seconds. */
        private double dashCycle() {
            return (DASH_WARN + DASH_TIME + DASH_BACK) / attackSpeed();
        }

        @Override
        protected double patternDuration(int pattern) {
            return switch (pattern) {
                case 0 -> 6.0;                                   // lock-on bursts
                case 1 -> (isEnraged() ? 4 : 3) * dashCycle();   // dashes
                case 2 -> 5.5;                                   // sparse ring
                default -> 6.0;                                  // lasers
            };
        }

        @Override
        protected void onPatternStart(int pattern) {
            fireTimer = 0.5;
            burstTimer = 0.5;
            ringTimer = 0.8;
            dropTimer = 0.0;
            burstLeft = 0;
            shakeX = 0.0;
            if (pattern == 1) {
                dash = Dash.WARN;
                dashTimer = 0.0;
            } else if (pattern == 2 && isEnraged()) {
                summonBats(2);
            } else if (pattern == 3) {
                fireLasers(0.0);
            } else if (pattern == 0 && isVeteran()) {
                fireLasers(0.0);          // lap 2+: the bursts come with a laser
            }
        }

        @Override
        protected void runPattern(int pattern, double t, double dt) {
            fireTimer -= dt;
            burstTimer -= dt;
            ringTimer -= dt;
            dropTimer -= dt;
            boolean combo = isVeteran();
            switch (pattern) {
                case 0 -> lockOnBursts(dt);
                case 1 -> dashes(dt);
                case 2 -> {
                    ringWave(dt);
                    if (combo) {
                        lockOnBursts(dt);   // lap 2+: rings and lock-on bursts together
                    }
                }
                default -> {
                    laserPhase(t, dt);
                    if (combo) {
                        ringWave(dt);       // lap 2+: laser plus rings
                    }
                }
            }
        }

        @Override
        protected double restSeconds() {
            return 1.8 / attackSpeed();
        }

        /** Breather: hover and send one slow bullet at a time. */
        @Override
        protected void runRest(double restTime, double dt) {
            hover(dt, 150);
            fireTimer -= dt;
            if (fireTimer <= 0) {
                fireTimer = 0.85 * enrage();
                shootSized(getX(), getY() + 40, angleToPlayer(), 250, danmakuDamage(), SINGLE_COLOR, 9);
            }
        }

        /** Drifts left and right near the top, and eases back to the hover height. */
        private void hover(double dt, double amplitude) {
            moveClock += dt;
            double targetX = Balance.WORLD_WIDTH * 0.5 + amplitude * Math.sin(moveClock * 0.55);
            setX(getX() + (targetX - getX()) * Math.min(1.0, dt * 2.5));
            setY(getY() + (HOVER_Y + 10 * Math.sin(moveClock * 1.3) - getY()) * Math.min(1.0, dt * 3.0));
        }

        /** A burst of single bullets, every one aimed at where the player is at that moment. Then a pause. */
        private void lockOnBursts(double dt) {
            hover(dt, 200);
            if (burstLeft > 0) {
                burstGap -= dt;
                if (burstGap <= 0) {
                    burstGap = isEnraged() ? 0.11 : 0.14;
                    burstLeft--;
                    shootSized(getX(), getY() + 40, angleToPlayer(), 360, danmakuDamage(), LOCK_COLOR, 9);
                }
            } else if (burstTimer <= 0) {
                burstLeft = isEnraged() ? 6 : 5;
                burstGap = 0.0;
                burstTimer = 1.5 * enrage();      // pause before the next burst
            }
        }

        /** Shake and show a red line, then ram toward where the player was, then glide back up. Repeat. */
        private void dashes(double dt) {
            double k = 1.0 / attackSpeed();
            dashTimer += dt;
            switch (dash) {
                case WARN -> {
                    shakeX = Math.sin(dashTimer * 80) * 4.0;
                    // keep re-aiming until the last moment, then lock the direction
                    var target = ctx.nearestPlayer(getX(), getY());
                    if (target != null) {
                        double dx = target.getX() - getX();
                        double dy = target.getY() - getY();
                        double len = Math.max(1.0, Math.hypot(dx, dy));
                        dashDx = dx / len;
                        dashDy = dy / len;
                    }
                    if (dashTimer >= DASH_WARN * k) {
                        dash = Dash.GO;
                        dashTimer = 0.0;
                        shakeX = 0.0;
                    }
                }
                case GO -> {
                    if (isVeteran() && dropTimer <= 0) {
                        dropTimer = 0.2;   // lap 2+: the ram leaves a trail of bullets behind
                        shootRing(8, ringOffset, 95, danmakuDamage(), RING_COLOR);
                        ringOffset += 0.4;
                    }
                    setX(Math.max(60, Math.min(Balance.WORLD_WIDTH - 60, getX() + dashDx * DASH_SPEED * dt)));
                    setY(Math.max(90, Math.min(Balance.WORLD_HEIGHT - 150, getY() + dashDy * DASH_SPEED * dt)));
                    if (dashTimer >= DASH_TIME * k) {
                        dash = Dash.BACK;
                        dashTimer = 0.0;
                    }
                }
                default -> {
                    setX(getX() + (Balance.WORLD_WIDTH * 0.5 - getX()) * Math.min(1.0, dt * 1.8));
                    setY(getY() + (HOVER_Y - getY()) * Math.min(1.0, dt * 2.6));
                    if (dashTimer >= DASH_BACK * k) {
                        dash = Dash.WARN;
                        dashTimer = 0.0;
                    }
                }
            }
        }

        /** Slow rings with big holes in them, one every 1.5 s. */
        private void ringWave(double dt) {
            hover(dt, 120);
            if (ringTimer <= 0) {
                ringTimer = (isVeteran() ? 2.0 : 1.5) * enrage();
                shootRing(isEnraged() ? 16 : 12, ringOffset, 135, danmakuDamage(), RING_COLOR);
                ringOffset += 0.26;
                shootSized(getX(), getY() + 30, angleToPlayer(), 230, danmakuDamage(), LOCK_COLOR, 9);
            }
        }

        /** Second laser wave halfway through the attack. */
        private void laserPhase(double t, double dt) {
            hover(dt, 90);
            if (!secondLaserFired && t >= 3.1 * (1.0 / attackSpeed())) {
                secondLaserFired = true;
                fireLasers(0.0);
            }
        }

        private boolean secondLaserFired = false;

        /** One laser at the player's angle, two (spread a bit) when angry. They drift slowly across. */
        private void fireLasers(double extra) {
            secondLaserFired = false;
            double aim = angleToPlayer();
            double fire = 1.7;
            int beams = isEnraged() ? 2 : 1;
            for (int i = 0; i < beams; i++) {
                double offset = beams == 1 ? 0.0 : (i == 0 ? -0.22 : 0.22);
                double drift = (ctx.random().nextBoolean() ? 1 : -1) * 0.16;
                ctx.spawnBeam(new BeamHazard(ctx, getX(), getY() + 30, aim + offset + extra, drift,
                        30.0, Balance.BOSS_LASER_DAMAGE * Difficulty.enemyDamageScale(level), 1.1 / attackSpeed(), fire));
            }
        }

        /** Spawns a few bats from the boss (only when angry). */
        private void summonBats(int count) {
            double centerX = 140 + ctx.random().nextDouble() * (Balance.WORLD_WIDTH - 280);
            for (int i = 0; i < count; i++) {
                double offset = i - (count - 1) / 2.0;
                ctx.spawnEnemy(new Critters.Bat(ctx, centerX + offset * 60, -30, Balance.BAT_FALL_SPEED, i * 0.7, true));
            }
        }

        @Override
        protected void drawBody(GraphicsContext gc) {
            if (dash == Dash.WARN && isDashing()) {
                // red telegraph line toward the locked direction
                gc.setStroke(Color.web("#ff3b3b", 0.55));
                gc.setLineWidth(3);
                gc.setLineDashes(10, 8);
                gc.strokeLine(0, 0, dashDx * 520, dashDy * 520);
                gc.setLineDashes((double[]) null);
            }
            gc.translate(shakeX, 0);
            drawSheet(gc, EffectType.EYEBALL, 3.4, Color.web("#e8e0f0"));
        }

        /** True while the dash attack is the one running (so the telegraph line only shows then). */
        private boolean isDashing() {
            return shakeX != 0.0;
        }
    }

    // ================================================================ stage 3

    /** Bullet of the skull king: a flame with little skulls (necro-skulls sheet), flies straight. */
    public static final class SkullBullet extends Projectile {

        private final double angle;
        private final double startSpeed;
        private final double endSpeed;
        private final double slowTime;
        private final double scale;
        private double flightTime = 0.0;

        /** Starts at (x, y) and flies at the given angle and speed. */
        SkullBullet(BattleContext ctx, double x, double y, double angleRad, double speed, double damage) {
            this(ctx, x, y, angleRad, speed, speed, 0.0, damage, 0.42);
        }

        /** Same, but the speed eases from startSpeed to endSpeed over slowTime seconds; scale is the picture size. */
        SkullBullet(BattleContext ctx, double x, double y, double angleRad, double startSpeed, double endSpeed,
                double slowTime, double damage, double scale) {
            super(ctx, Faction.ENEMY, null, x, y, 33 * scale, 33 * scale, damage);
            this.angle = angleRad;
            this.startSpeed = startSpeed;
            this.endSpeed = endSpeed;
            this.slowTime = slowTime;
            this.scale = scale;
            setVx(Math.cos(angleRad) * startSpeed);
            setVy(Math.sin(angleRad) * startSpeed);
        }

        @Override
        protected void steer(double dt) {
            if (slowTime <= 0.0) {
                return;
            }
            flightTime += dt;
            double t = Math.min(1.0, flightTime / slowTime);
            double speed = startSpeed + (endSpeed - startSpeed) * (1.0 - (1.0 - t) * (1.0 - t));   // fast at first, eases out
            setVx(Math.cos(angle) * speed);
            setVy(Math.sin(angle) * speed);
        }

        @Override
        protected void drawBody(GraphicsContext gc) {
            if (!ctx.effects().drawLooping(gc, EffectType.NECRO_SKULLS, ctx.clock() + getX() * 0.01, 0, 0, scale, scale, 1.0)) {
                gc.setFill(Color.web("#ff7a2c"));
                gc.fillOval(-7, -7, 14, 14);
            }
        }
    }

    /**
     * Red whirlpool on the battlefield. Harmless while it opens (about a second), then it hurts any ship
     * that flies into its middle circle (once per 0.6 s). Player bullets fly right through it.
     */
    public static final class BlackHole extends Enemy {

        private static final double OPEN_TIME = 1.1;
        private static final double CLOSE_TIME = 0.8;
        private static final double CORE_SIZE = 38.0;      // hit box = the very middle of the swirl

        private final double lifetime;
        private double age = 0.0;

        /** Opens at (x, y) and stays for lifetime seconds. */
        BlackHole(BattleContext ctx, double x, double y, double lifetime) {
            super(ctx, x, y, CORE_SIZE, CORE_SIZE, 1.0, 24.0, 0);
            this.lifetime = lifetime;
        }

        @Override
        protected void updateBehavior(double dt) {
            age += dt;
            if (age >= lifetime) {
                setActive(false);
            }
        }

        @Override
        public boolean isDamageable() {
            return false;
        }

        @Override
        public boolean blocksBullets() {
            return false;
        }

        @Override
        public boolean diesOnContact() {
            return false;
        }

        /** Only hurts once it's fully open and before it starts closing. */
        @Override
        public boolean isCollidable() {
            return age >= OPEN_TIME && age < lifetime - CLOSE_TIME;
        }

        @Override
        protected void drawBody(GraphicsContext gc) {
            double open = Math.min(1.0, age / OPEN_TIME);
            double close = Math.min(1.0, (lifetime - age) / CLOSE_TIME);
            double fade = Math.min(open, close);
            double scale = 0.5 + 0.5 * fade;
            if (!ctx.effects().drawLooping(gc, EffectType.VOID_ORB, ctx.clock(), 0, 0, scale, scale, fade)) {
                gc.setFill(Color.web("#7a0f1f", 0.8 * fade));
                gc.fillOval(-45 * scale, -45 * scale, 90 * scale, 90 * scale);
            }
        }
    }

    /** Fireball that drops straight down (Skull King's meteor rows). Can't be shot, just dodged. */
    public static final class FallingMeteor extends Projectile {

        /** Falls from (x, y) at the given speed. */
        FallingMeteor(BattleContext ctx, double x, double y, double speed, double damage) {
            super(ctx, Faction.ENEMY, null, x, y, 24, 24, damage);
            setVy(speed);
        }

        @Override
        protected void drawBody(GraphicsContext gc) {
            int frame = ctx.effects().frameAt(EffectType.FIREBALL, ctx.clock() + getX() * 0.02);
            if (!ctx.effects().drawFrame(gc, EffectType.FIREBALL, frame, 0, 0, 0.55, 0.55, Math.PI / 2.0, 1.0)) {
                gc.setFill(Color.web("#ff8a3c"));
                gc.fillOval(-12, -12, 24, 24);
            }
        }
    }

    /**
     * Huge flaming skull. Six attacks:
     * 0 skull bullets (single flaming skulls at the player, now and then three at once),
     * 1 a two-shot fan (slow-down wave, then a faster thinner wave), 2 a thin fire rain,
     * 3 a row of meteors with a hole to hide in, 4 a dash across the screen, 5 black holes (2-3).
     * After every attack it hovers and fires one slow skull at a time.
     */
    public static final class SkullKing extends BossShip {

        private static final Color FIRE_COLOR = Color.web("#ff9a3c");
        private static final Color HOT_COLOR = Color.web("#ff5a3c");

        private static final double DASH_WARN = 1.0;
        private static final double DASH_SPEED = 600.0;

        private double moveClock = 0.0;
        private double fireTimer = 0.0;
        private int volleyCount = 0;
        private double dashDirection = 1.0;
        private double shakeX = 0.0;
        private double dropTimer = 0.0;      // dash drops
        private double scatterTimer = 0.0;   // ring scatter beside the meteors
        private double scatterOffset = 0.0;
        private boolean comboDash = false;   // fan + dash: the boss doesn't sway, the dash moves it

        /** Stage 3 boss. */
        SkullKing(BattleContext ctx, int level) {
            super(ctx, level, 120, 140, 170);
        }

        @Override
        protected int patternCount() {
            return isVeteran() ? 8 : 6;   // lap 2+: two combo attacks join the list
        }

        @Override
        protected double patternDuration(int pattern) {
            return switch (pattern) {
                case 0 -> 6.0;     // skull bullets
                case 1 -> 6.5;     // two-shot fan
                case 2 -> 5.5;     // thin fire rain
                case 3 -> 7.0;     // meteor rows
                case 4 -> 5.0;     // dash
                case 6 -> 7.0;     // meteors + scatter rings
                case 7 -> 6.5;     // fan + dash
                default -> 7.0;    // black holes
            };
        }

        @Override
        protected void onPatternStart(int pattern) {
            fireTimer = 0.5;
            shakeX = 0.0;
            volleyCount = 0;
            comboDash = pattern == 7;
            secondWaveTimer = -1.0;
            lastGapX = -1.0;
            dropTimer = 0.5;
            scatterTimer = 0.4;
            if (pattern == 3 || pattern == 6) {
                fireTimer = 0.8;
            } else if (pattern == 4 || pattern == 7) {
                // charge from the far side so it crosses the whole screen
                dashDirection = getX() < Balance.WORLD_WIDTH * 0.5 ? 1.0 : -1.0;
            } else if (pattern == 5) {
                openBlackHoles();
            }
        }

        @Override
        protected void runPattern(int pattern, double t, double dt) {
            fireTimer -= dt;
            switch (pattern) {
                case 0 -> skullBullets(dt);
                case 1 -> doubleFan(dt);
                case 2 -> fireRain(dt);
                case 3 -> meteorRows(dt);
                case 4 -> dash(t, dt);
                case 6 -> {
                    meteorRows(dt);
                    scatterRings(dt);
                }
                case 7 -> {
                    doubleFan(dt);
                    dash(t, dt);
                }
                default -> holePhase(dt);
            }
        }

        // two-shot fan state
        private double secondWaveTimer = -1.0;
        private double fanCenter = Math.PI / 2.0;
        private double lastGapX = -1.0;

        private static final double FAN_HALF_ANGLE = 0.95;

        /**
         * Fan of flaming skulls, twice in a row. Wave 1 is fast and slows down while spreading out.
         * 0.5 s later wave 2 covers the same angle with fewer skulls at a steady fast speed, so it
         * catches up with wave 1 and you have to keep reading the gaps.
         */
        private void doubleFan(double dt) {
            if (!comboDash) {
                sway(dt, 150);
            }
            double dmg = danmakuDamage() * Difficulty.enemyDamageScale(level);
            if (fireTimer <= 0 && secondWaveTimer < 0) {
                fireTimer = 2.4 * enrage();
                fanCenter = angleToPlayer();
                int count = 7;
                for (int i = 0; i < count; i++) {
                    double a = fanCenter - FAN_HALF_ANGLE + i * (2 * FAN_HALF_ANGLE / (count - 1));
                    ctx.spawnProjectile(new SkullBullet(ctx, getX(), getY() + 50, a, 430, 130, 1.4, dmg, 0.5));
                }
                secondWaveTimer = 0.5;
            }
            if (secondWaveTimer >= 0) {
                secondWaveTimer -= dt;
                if (secondWaveTimer < 0) {
                    secondWaveTimer = -1.0;
                    // same angles as every second skull of wave 1, so the gaps stay wide
                    int count = 4;
                    for (int i = 0; i < count; i++) {
                        double a = fanCenter - FAN_HALF_ANGLE + i * 2 * (2 * FAN_HALF_ANGLE / 6.0);
                        ctx.spawnProjectile(new SkullBullet(ctx, getX(), getY() + 50, a, 340, 340, 0.0, dmg, 0.5));
                    }
                }
            }
        }

        /**
         * A whole row of meteors drops at the same time, with a wide hole in it to hide in.
         * Every row moves the hole to a different spot, so you have to run over there.
         */
        private void meteorRows(double dt) {
            sway(dt, 100);
            if (fireTimer > 0) {
                return;
            }
            fireTimer = 2.4 * enrage();
            double gapWidth = 190;
            double gapX;
            int tries = 0;
            do {
                gapX = 120 + ctx.random().nextDouble() * (Balance.WORLD_WIDTH - 240);
                tries++;
            } while (lastGapX >= 0 && Math.abs(gapX - lastGapX) < 260 && tries < 20);
            lastGapX = gapX;
            double dmg = danmakuDamage() * 1.4 * Difficulty.enemyDamageScale(level);
            for (double x = 30; x <= Balance.WORLD_WIDTH - 30; x += 58) {
                if (Math.abs(x - gapX) < gapWidth / 2) {
                    continue;
                }
                ctx.spawnProjectile(new FallingMeteor(ctx, x, -20, 300, dmg));
            }
        }

        @Override
        protected double restSeconds() {
            return 1.8 / attackSpeed();
        }

        /** Breather: hover, one slow skull at a time. */
        @Override
        protected void runRest(double restTime, double dt) {
            sway(dt, 140);
            fireTimer -= dt;
            if (fireTimer <= 0) {
                fireTimer = 0.95 * enrage();
                ctx.spawnProjectile(new SkullBullet(ctx, getX(), getY() + 50, angleToPlayer(), 240,
                        danmakuDamage() * Difficulty.enemyDamageScale(level)));
            }
        }

        /** Slow left-right drifting. */
        private void sway(double dt, double amplitude) {
            moveClock += dt;
            double targetX = Balance.WORLD_WIDTH * 0.5 + amplitude * Math.sin(moveClock * 0.5);
            setX(getX() + (targetX - getX()) * Math.min(1.0, dt * 2.5));
            setY(getY() + (170 - getY()) * Math.min(1.0, dt * 3.0));
        }

        /** One flaming skull at the player every 0.5 s, every 4th time a three-skull fan. */
        private void skullBullets(double dt) {
            sway(dt, 220);
            if (fireTimer <= 0) {
                fireTimer = 0.55 * enrage();
                volleyCount++;
                double aim = angleToPlayer();
                double dmg = danmakuDamage() * Difficulty.enemyDamageScale(level);
                if (volleyCount % 4 == 0) {
                    for (int i = -1; i <= 1; i++) {
                        ctx.spawnProjectile(new SkullBullet(ctx, getX(), getY() + 50, aim + i * 0.28, 270, dmg));
                    }
                } else {
                    ctx.spawnProjectile(new SkullBullet(ctx, getX(), getY() + 50, aim, 320, dmg));
                }
            }
        }

        /** Bullets fall from the top at random places, about three per second. */
        private void fireRain(double dt) {
            sway(dt, 200);
            if (fireTimer <= 0) {
                fireTimer = 0.32 * enrage();
                double x = 30 + ctx.random().nextDouble() * (Balance.WORLD_WIDTH - 60);
                shootSized(x, -10, Math.PI / 2.0, 200, danmakuDamage(), FIRE_COLOR, 8);
            }
        }

        /** Warning shake, fast run across the screen with a few bullets dropping, then back to the middle. */
        private void dash(double t, double dt) {
            double dashEnd = DASH_WARN + (Balance.WORLD_WIDTH - 160) / DASH_SPEED;
            if (t < DASH_WARN) {
                shakeX = Math.sin(t * 70) * 4.0;
                return;
            }
            shakeX = 0.0;
            if (t < dashEnd) {
                double limit = dashDirection > 0 ? Balance.WORLD_WIDTH - 80 : 80;
                double next = getX() + dashDirection * DASH_SPEED * dt;
                setX(dashDirection > 0 ? Math.min(limit, next) : Math.max(limit, next));
                dropTimer -= dt;
                if (dropTimer <= 0) {
                    dropTimer = 0.24;
                    shootSized(getX(), getY() + 50, Math.PI / 2.0, 150, danmakuDamage(), FIRE_COLOR, 8);
                }
            } else {
                // glide back to the middle
                setX(getX() + (Balance.WORLD_WIDTH * 0.5 - getX()) * Math.min(1.0, dt * 3.0));
            }
        }

        /** Opens 2 black holes (3 when angry) at random spots, not on top of a player or each other. */
        private void openBlackHoles() {
            int count = isEnraged() ? 3 : 2;
            double[][] placed = new double[count][2];
            int done = 0;
            for (int attempt = 0; attempt < 60 && done < count; attempt++) {
                double x = 110 + ctx.random().nextDouble() * (Balance.WORLD_WIDTH - 220);
                double y = 260 + ctx.random().nextDouble() * 260;
                var player = ctx.nearestPlayer(x, y);
                boolean tooClose = player != null && Math.hypot(player.getX() - x, player.getY() - y) < 110;
                for (int i = 0; i < done; i++) {
                    tooClose |= Math.hypot(placed[i][0] - x, placed[i][1] - y) < 200;
                }
                if (!tooClose) {
                    placed[done][0] = x;
                    placed[done][1] = y;
                    done++;
                    ctx.spawnEnemy(new BlackHole(ctx, x, y, 7.5));
                }
            }
        }

        /** Slow sparse ring of fire bullets, scattered from the boss now and then. */
        private void scatterRings(double dt) {
            scatterTimer -= dt;
            if (scatterTimer <= 0) {
                scatterTimer = 1.9 * enrage();
                shootRing(14, scatterOffset, 120, danmakuDamage(), FIRE_COLOR);
                scatterOffset += 0.22;
            }
        }

        /** While the holes are open the skull only sends slow single skulls, so you can focus on the holes. */
        private void holePhase(double dt) {
            sway(dt, 160);
            if (fireTimer <= 0) {
                fireTimer = 1.1 * enrage();
                ctx.spawnProjectile(new SkullBullet(ctx, getX(), getY() + 50, angleToPlayer(), 260,
                        danmakuDamage() * Difficulty.enemyDamageScale(level)));
            }
        }

        @Override
        protected void drawBody(GraphicsContext gc) {
            gc.translate(shakeX, 0);
            drawSheet(gc, EffectType.FLYING_SKULL_LAVA, 3.0, Color.web("#f0e6d0"));
        }
    }
}
