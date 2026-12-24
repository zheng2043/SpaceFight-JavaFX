package engine;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import engine.EffectSystem.EffectType;

/**
 * Animated background for the menus: pixel stars, black hole, aurora, shooting stars,
 * and once in a while a fireball flyby or a meteor crash.
 */
public class MenuBackdrop {

    /** One flyby / crash that's currently happening. */
    private static final class MenuEvent {
        double x, y;
        final double vx, vy, scale;
        double animTime = 0.0;

        /** Position, speed and size of the event. */
        MenuEvent(double x, double y, double vx, double vy, double scale) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.scale = scale;
        }
    }

    private static final int W = Balance.WORLD_WIDTH;
    private static final int H = Balance.WORLD_HEIGHT;

    private final Random random = new Random();
    private final EffectSystem effects;
    private final Starfield starfield = new Starfield(65);
    private final List<MenuEvent> events = new ArrayList<>();

    private double auroraTimer = 0.0;
    private double shootingStarsTimer = 0.0;
    private double nextEventTimer = 20.0;

    /** Sets up the stars and schedules the first event. */
    public MenuBackdrop(EffectSystem effects) {
        this.effects = effects;
        scheduleNextEvent();
    }

    /** Puts the black hole back (effects get cleared when a game starts). */
    public void spawnBlackHoleIfNeeded() {
        if (!effects.hasActiveEffect(EffectType.BLACK_HOLE) && effects.hasSprite(EffectType.BLACK_HOLE)) {
            effects.spawn(EffectType.BLACK_HOLE, W - 350, 205, 1.5, 1.6);
        }
    }

    /** Moves stars and events, starts new events on a timer. */
    public void update(double dt) {
        auroraTimer = (auroraTimer + dt) % 12.0;
        shootingStarsTimer = (shootingStarsTimer + dt) % 10.0;
        starfield.update(dt);

        nextEventTimer -= dt;
        if (nextEventTimer <= 0.0) {
            triggerRandomEvent();
            scheduleNextEvent();
        }

        for (int i = events.size() - 1; i >= 0; i--) {
            MenuEvent e = events.get(i);
            e.animTime += dt;
            e.x += e.vx * dt;
            e.y += e.vy * dt;
            if (e.x < -160 || e.x > W + 160 || e.y < -160 || e.y > H + 160) {
                events.remove(i);
            }
        }
        effects.update(dt);
    }

    /** Draws stars, aurora, shooting stars, black hole and events. */
    public void render(GraphicsContext gc) {
        gc.setFill(Color.rgb(11, 14, 28));
        gc.fillRect(0, 0, W, H);

        double auroraH = H * 0.68;
        effects.drawFrameStretched(gc, EffectType.AURORA, effects.frameAt(EffectType.AURORA, auroraTimer),
                0, H - auroraH, W, auroraH, 0.65);

        starfield.render(gc, 1.0);

        effects.drawFrameStretched(gc, EffectType.SHOOTING_STARS,
                effects.frameAt(EffectType.SHOOTING_STARS, shootingStarsTimer), 0, 0, W, H, 0.70);

        effects.render(gc);
        renderEvents(gc);
    }

    /** fireball.png points right with its tail on the left, so rotate it to the flight direction. */
    private void renderEvents(GraphicsContext gc) {
        for (MenuEvent e : events) {
            int frame = effects.frameAt(EffectType.FIREBALL, e.animTime);
            double rotation = Math.atan2(e.vy, e.vx);
            if (!effects.drawFrame(gc, EffectType.FIREBALL, frame, e.x, e.y, e.scale, e.scale, rotation, 1.0)) {
                gc.setFill(Color.ORANGE);
                gc.fillRect(e.x - 10, e.y - 10, 20, 20);
            }
        }
    }

    /** Picks a random wait until the next event. */
    private void scheduleNextEvent() {
        nextEventTimer = 20.0 + random.nextDouble() * 20.0;
    }

    /** Fires a fireball or a meteor. */
    private void triggerRandomEvent() {
        double scale = 0.8 + random.nextDouble() * 0.6;
        if (random.nextBoolean()) {
            spawnFireballPass(scale);
        } else {
            spawnMeteorImpact(scale);
        }
    }

    /** A fireball crossing the whole screen. */
    private void spawnFireballPass(double scale) {
        int edge = random.nextInt(3);
        double startX, startY, endX, endY;
        if (edge == 0) {
            startX = -80;
            startY = 60 + random.nextDouble() * (H * 0.65);
            endX = W + 100;
            endY = startY + (-60 + random.nextDouble() * 140);
        } else if (edge == 1) {
            startX = W + 80;
            startY = 60 + random.nextDouble() * (H * 0.65);
            endX = -100;
            endY = startY + (-60 + random.nextDouble() * 140);
        } else {
            startX = 80 + random.nextDouble() * (W - 160);
            startY = -80;
            endX = startX + (-180 + random.nextDouble() * 360);
            endY = H + 100;
        }
        double speed = 360 + random.nextDouble() * 160;
        double dx = endX - startX;
        double dy = endY - startY;
        double len = Math.max(1.0, Math.hypot(dx, dy));
        events.add(new MenuEvent(startX, startY, dx / len * speed, dy / len * speed, scale));
    }

    /**
     * meteor.png is a full animation (falls, explodes, smoke), so just play it once somewhere.
     * Frames 0-110 have everything visible.
     */
    private void spawnMeteorImpact(double scale) {
        double x = 200 + random.nextDouble() * (W - 400);
        double y = 200 + random.nextDouble() * (H - 280);
        effects.spawnRange(EffectType.METEOR, x, y, scale, scale, 0, 110, false, 0.033, null);
    }
}
