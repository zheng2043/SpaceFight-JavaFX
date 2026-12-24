package model;

import engine.Balance;
import engine.BattleContext;
import java.util.ArrayList;
import java.util.List;

import engine.Difficulty;
import engine.EffectSystem.EffectType;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.paint.Color;

/**
 * The monsters of stage 2 and 3 (bat, eyeball, ghost, jellyfish, flying skull).
 * They all look the same way (a looping sprite sheet), only the moves and bullet
 * patterns differ, so each is a small subclass of Critter.
 */
public final class Critters {

    /** Holder class, no instances. */
    private Critters() {
    }

    private static final Color GREEN_BULLET = Color.web("#9dff6e");
    private static final Color PURPLE_BULLET = Color.web("#c58bff");
    private static final Color GHOST_BULLET = Color.web("#a8e6ff");
    private static final Color JELLY_BULLET = Color.web("#ff8bd8");
    private static final Color LAVA_BULLET = Color.web("#ff9a3c");

    // ------------------------------------------------------------ base class

    /** Draws a looping sprite sheet at the body center, subclasses add the behavior. */
    public abstract static class Critter extends Enemy {

        private static final ColorAdjust HIT_BRIGHTEN = new ColorAdjust(0.0, -0.3, 0.75, 0.0);

        private final EffectType sheet;
        private final double drawScale;
        private final double animationOffset;   // so a flock doesn't flap in perfect sync
        protected double age = 0.0;

        protected Critter(BattleContext ctx, EffectType sheet, double drawScale, double x, double y,
                          double width, double height, double hp, double contactDamage, int score) {
            super(ctx, x, y, width, height, hp, contactDamage, score);
            this.sheet = sheet;
            this.drawScale = drawScale;
            this.animationOffset = ctx.random().nextDouble() * 2.0;
        }

        /** 1 = solid, lower = see-through (the ghost uses this) */
        protected double alpha() {
            return 1.0;
        }

        @Override
        protected void updateBehavior(double dt) {
            age += dt;
            move(dt);
        }

        protected abstract void move(double dt);

        @Override
        protected void drawBody(GraphicsContext gc) {
            if (isFlashing()) {
                gc.setEffect(HIT_BRIGHTEN);
            }
            boolean drawn = ctx.effects().drawLooping(gc, sheet, ctx.clock() + animationOffset,
                    0, 0, drawScale, drawScale, alpha());
            gc.setEffect(null);
            if (!drawn) {
                // no sprite: plain blob so you can still see it
                gc.setFill(flashTint(Color.web("#b46bff", alpha())));
                gc.fillOval(-getWidth() / 2, -getHeight() / 2, getWidth(), getHeight());
            }
        }
    }

    // -------------------------------------------------------------------- bat

    /**
     * Clone sent out by a BatElite: flutters down in a wavy line, then dives once at the player.
     * No bullets, it just rams.
     */
    public static final class Bat extends Critter {

        private final double baseX;
        private final double speed;
        private final double wavePhase;
        private final double diveY;
        private boolean diving = false;
        private double diveVx;
        private double diveVy;

        /** x/y start, fall speed, wave offset, darker variant or not. */
        public Bat(BattleContext ctx, double x, double y, double speed, double wavePhase, boolean shadow) {
            super(ctx, shadow ? EffectType.BAT_SHADOW : EffectType.BAT, 1.2, x, y, 60, 40,
                    Balance.BAT_HP * Difficulty.enemyHpScale(ctx.level()), Balance.BAT_DAMAGE, Balance.BAT_SCORE);
            this.baseX = x;
            this.speed = speed;
            this.wavePhase = wavePhase;
            this.diveY = 160 + ctx.random().nextDouble() * 160;
        }

        @Override
        protected void move(double dt) {
            if (diving) {
                setX(getX() + diveVx * dt);
                setY(getY() + diveVy * dt);
            } else {
                setY(getY() + speed * dt);
                setX(baseX + 70 * Math.sin(age * 3.2 + wavePhase));
                if (getY() > diveY) {
                    startDive();
                }
            }
            if (getY() > worldHeight() + 40 || getX() < -60 || getX() > worldWidth() + 60) {
                setActive(false);
            }
        }

        /** Locks onto the player's current position and goes. */
        private void startDive() {
            diving = true;
            double angle = angleToPlayer();
            diveVx = Math.cos(angle) * Balance.BAT_DIVE_SPEED;
            diveVy = Math.sin(angle) * Balance.BAT_DIVE_SPEED;
        }
    }

    // -------------------------------------------------------------- bat elite

    /**
     * Elite of stage 2/3 (takes the place of the elite ship). A big bat that strafes at the top and
     * fires aimed bullet fans. It never rams itself: every few seconds it splits off two small
     * bat clones that dive at the player instead. After 12-18 s it flies away.
     * The dark version (stage 3) fires fire bullets and sends more clones.
     */
    public static final class BatElite extends Critter {

        private static final double HOVER_Y = 105.0;

        @Override
        public boolean isElite() {
            return true;
        }

        private final boolean dark;
        private final double lifetime;
        private final List<Bat> clones = new ArrayList<>();
        private double strafePhase = 0.0;
        private double shotTimer = 1.0;
        private double cloneTimer = 2.5;
        private boolean leaving = false;

        /** Comes in from the top at x. dark = stage 3 look + fire bullets. */
        public BatElite(BattleContext ctx, double x, boolean dark) {
            super(ctx, dark ? EffectType.BAT_SHADOW : EffectType.BAT, 2.6, x, -60, 150, 90,   // hit box ~ the drawn wings (was 58x44, far smaller than the sprite)
                    Difficulty.eliteHp(ctx.level()), Balance.ELITE_RAM_DAMAGE, Balance.ELITE_SCORE);
            this.dark = dark;
            this.lifetime = Balance.ELITE_MIN_LIFETIME
                    + ctx.random().nextDouble() * (Balance.ELITE_MAX_LIFETIME - Balance.ELITE_MIN_LIFETIME);
        }

        @Override
        public boolean diesOnContact() {
            return false;
        }

        @Override
        public boolean usesCoinReward() {
            return true;
        }

        @Override
        protected void move(double dt) {
            if (leaving) {
                setY(getY() - 300 * dt);
                if (getY() < -80) {
                    setActive(false);
                }
                return;
            }
            if (getY() < HOVER_Y) {
                setY(Math.min(HOVER_Y, getY() + 180 * dt));
                return;
            }
            strafePhase += dt * 0.8;
            setX(Balance.WORLD_WIDTH * 0.5 + 280 * Math.sin(strafePhase));
            setY(HOVER_Y + 10 * Math.sin(age * 2.0));

            shotTimer -= dt;
            if (shotTimer <= 0) {
                shotTimer = Balance.BAT_ELITE_SHOT_SECONDS;
                shootFan(3, angleToPlayer(), Math.toRadians(30), 240, Balance.ELITE_BULLET_DAMAGE * 0.6,
                        dark ? LAVA_BULLET : PURPLE_BULLET);
            }
            cloneTimer -= dt;
            if (cloneTimer <= 0) {
                cloneTimer = Balance.BAT_ELITE_CLONE_SECONDS;
                splitClones();
            }
            if (age > lifetime) {
                leaving = true;
            }
        }

        /** Sends out two small bats (more in the dark version), as long as not too many are alive. */
        private void splitClones() {
            clones.removeIf(c -> !c.isActive());
            int count = dark ? 3 : 2;
            for (int i = 0; i < count && clones.size() < Balance.BAT_CLONE_MAX_ALIVE; i++) {
                Bat clone = new Bat(ctx, getX() + (i - (count - 1) / 2.0) * 30, getY() + 20,
                        Balance.BAT_FALL_SPEED, i * 0.9, dark);
                clones.add(clone);
                ctx.spawnEnemy(clone);
            }
        }

        /** Same loot as the elite ship: health pack, mana star, shield. */
        @Override
        public void onKilled() {
            ctx.spawnPickup(PickupItem.heart(ctx, getX() - 36, getY()));
            ctx.spawnPickup(PickupItem.manaStar(ctx, getX() + 36, getY()));
            ctx.spawnPickup(PickupItem.shield(ctx, getX(), getY() - 10));
        }

        @Override
        protected void drawBody(GraphicsContext gc) {
            super.drawBody(gc);
            drawHealthBar(gc, 34, -40);
        }
    }

    // ---------------------------------------------------------------- eyeball

    /** Floats in, hovers, alternates between aimed bursts and a ring of bullets. */
    public static final class Eyeball extends Critter {

        private final double hoverY;
        private final double hoverSeconds;
        private double shotTimer = 1.2;
        private int attackCount = 0;
        private double ringOffset = 0.0;
        private boolean leaving = false;

        /** Enters from the top at x. */
        public Eyeball(BattleContext ctx, double x) {
            super(ctx, EffectType.EYEBALL, 1.3, x, -60, 44, 44,
                    Balance.EYEBALL_HP * Difficulty.enemyHpScale(ctx.level()), Balance.EYEBALL_DAMAGE, Balance.EYEBALL_SCORE);
            this.hoverY = 90 + ctx.random().nextDouble() * 110;
            this.hoverSeconds = 10 + ctx.random().nextDouble() * 4;
        }

        @Override
        public boolean diesOnContact() {
            return false;
        }

        @Override
        protected void move(double dt) {
            if (leaving) {
                setY(getY() - 120 * dt);
                if (getY() < -80) {
                    setActive(false);
                }
                return;
            }
            double targetY = hoverY + 14 * Math.sin(age * 1.6);
            setY(getY() + Math.max(-90, Math.min(90, (targetY - getY()) * 2.0)) * dt);
            setX(getX() + 30 * Math.cos(age * 0.7) * dt);   // slow drift
            if (age > hoverSeconds) {
                leaving = true;
                return;
            }
            shotTimer -= dt;
            if (shotTimer <= 0 && getY() > 40) {
                attack();
                shotTimer = 2.8;
            }
        }

        /** Alternates burst / ring. */
        private void attack() {
            double damage = Balance.CRITTER_BULLET_DAMAGE;
            attackCount++;
            if (attackCount % 2 == 1) {
                // aimed 3-way burst
                shootFan(3, angleToPlayer(), Math.toRadians(26), 220, damage, GREEN_BULLET);
            } else {
                // ring turns a bit each time so the gaps move
                shootRing(10, ringOffset, 130, damage, PURPLE_BULLET);
                ringOffset += 0.26;
            }
        }
    }

    // ------------------------------------------------------------------ ghost

    /**
     * Drifts down, keeps fading in and out. Faded = can't be hurt and can't hurt you.
     * When solid it spits a slowly turning single-arm spiral (only one ghost at a time).
     */
    public static final class Ghost extends Critter {

        private static final double CYCLE = 4.2;

        private final double baseX;
        private final double phase;
        private double spiralAngle = 0.0;
        private double shotTimer = 0.8;

        /** Starts at a random point of its fade cycle. */
        public Ghost(BattleContext ctx, double x) {
            super(ctx, EffectType.GHOST, 1.3, x, -50, 34, 40,
                    Balance.GHOST_HP * Difficulty.enemyHpScale(ctx.level()), Balance.GHOST_DAMAGE, Balance.GHOST_SCORE);
            this.baseX = x;
            this.phase = ctx.random().nextDouble() * CYCLE;
        }

        /** solid for the first 2.4 s of the cycle, then fades out, stays faint, fades back in */
        @Override
        protected double alpha() {
            double t = (age + phase) % CYCLE;
            if (t < 2.4) {
                return 1.0;
            }
            if (t < 2.9) {
                return 1.0 - 0.8 * (t - 2.4) / 0.5;
            }
            if (t < 3.7) {
                return 0.2;
            }
            return 0.2 + 0.8 * (t - 3.7) / 0.5;
        }

        /** Visible enough to be hit and to hit? */
        private boolean solid() {
            return alpha() > 0.55;
        }

        @Override
        public boolean isDamageable() {
            return solid();
        }

        @Override
        public boolean isCollidable() {
            return solid();
        }

        @Override
        protected void move(double dt) {
            setY(getY() + 58 * dt);
            setX(baseX + 90 * Math.sin(age * 1.1));
            if (solid() && getY() > 30) {
                shotTimer -= dt;
                if (shotTimer <= 0) {
                    shootFrom(getX(), getY(), spiralAngle, 130, Balance.CRITTER_BULLET_DAMAGE, GHOST_BULLET);
                    spiralAngle += 0.6;
                    shotTimer = 0.5;
                }
            }
            despawnBelow(worldHeight() + 50);
        }
    }

    // -------------------------------------------------------------- jellyfish

    /** Sinks slowly, hovers a while, sends out a slow ring of bullets every couple of seconds. */
    public static final class Jellyfish extends Critter {

        private final double hoverY;
        private final double hoverSeconds;
        private double pulseTimer = 1.5;
        private boolean flip = false;
        private boolean leaving = false;

        /** Enters from the top at x. */
        public Jellyfish(BattleContext ctx, double x) {
            super(ctx, EffectType.JELLYFISH, 1.3, x, -70, 36, 56,
                    Balance.JELLYFISH_HP * Difficulty.enemyHpScale(ctx.level()), Balance.JELLYFISH_DAMAGE, Balance.JELLYFISH_SCORE);
            this.hoverY = 110 + ctx.random().nextDouble() * 120;
            this.hoverSeconds = 9 + ctx.random().nextDouble() * 4;
        }

        @Override
        public boolean diesOnContact() {
            return false;
        }

        @Override
        protected void move(double dt) {
            if (leaving) {
                setY(getY() + 75 * dt);
                despawnBelow(worldHeight() + 80);
                return;
            }
            double targetY = hoverY + 18 * Math.sin(age * 1.4);   // bobbing like it's swimming
            setY(getY() + Math.max(-70, Math.min(70, (targetY - getY()) * 1.5)) * dt);
            if (age > hoverSeconds) {
                leaving = true;
                return;
            }
            pulseTimer -= dt;
            if (pulseTimer <= 0 && getY() > 40) {
                // every second ring is shifted half a gap, so you have to weave through
                shootRing(8, flip ? Math.PI / 8 : 0.0, 100, Balance.CRITTER_BULLET_DAMAGE, JELLY_BULLET);
                flip = !flip;
                pulseTimer = 3.2;
            }
        }
    }

    // ------------------------------------------------------------------ skull

    /**
     * Flying skull: hovers and shakes (that's the warning), then dashes through the spot where
     * you were. The lava one also throws a fan of fireballs during the warning.
     */
    public static final class Skull extends Critter {

        /** Coming in, shaking (warning), dashing. */
        private enum State { ENTER, WARN, DASH }

        private static final double WARN_SECONDS = 0.95;

        private final boolean lava;
        private final double hoverY;
        private State state = State.ENTER;
        private double stateTimer = 0.0;
        private double shakeX = 0.0;

        /** lava = also fires fireballs. */
        public Skull(BattleContext ctx, double x, boolean lava) {
            super(ctx, lava ? EffectType.FLYING_SKULL_LAVA : EffectType.FLYING_SKULL, 1.3, x, -60, 32, 48,
                    Balance.SKULL_HP * Difficulty.enemyHpScale(ctx.level()), Balance.SKULL_DAMAGE, Balance.SKULL_SCORE);
            this.lava = lava;
            this.hoverY = 90 + ctx.random().nextDouble() * 80;
        }

        @Override
        protected void move(double dt) {
            stateTimer += dt;
            switch (state) {
                case ENTER -> {
                    setY(getY() + 260 * dt);
                    if (getY() >= hoverY) {
                        state = State.WARN;
                        stateTimer = 0.0;
                        if (lava) {
                            shootFan(3, angleToPlayer(), Math.toRadians(40), 220, Balance.CRITTER_BULLET_DAMAGE, LAVA_BULLET);
                        }
                    }
                }
                case WARN -> {
                    shakeX = Math.sin(stateTimer * 60) * 3.5;   // trembling = "about to charge"
                    if (stateTimer >= WARN_SECONDS) {
                        double angle = angleToPlayer();
                        setVx(Math.cos(angle) * Balance.SKULL_DASH_SPEED);
                        setVy(Math.sin(angle) * Balance.SKULL_DASH_SPEED);
                        shakeX = 0.0;
                        state = State.DASH;
                    }
                }
                case DASH -> {
                    setX(getX() + getVx() * dt);
                    setY(getY() + getVy() * dt);
                    if (getY() > worldHeight() + 60 || getX() < -80 || getX() > worldWidth() + 80) {
                        setActive(false);
                    }
                }
            }
        }

        @Override
        protected void drawBody(GraphicsContext gc) {
            gc.translate(shakeX, 0);
            super.drawBody(gc);
        }
    }
}
