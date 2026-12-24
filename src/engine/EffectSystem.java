package engine;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;

/**
 * Plays all the sprite-sheet effects: frame ranges, flying-to-target, callbacks, and one
 * render pass for everything.
 *
 * Every sheet is described by EffectType. If the real PNG doesn't match the numbers in the
 * enum, frame size is auto-fitted from the image and a warning is printed so you can fix the enum.
 */
public class EffectSystem {

    /**
     * One entry per sprite sheet. Constant name = png/json name in caps (small-explosion.png ->
     * SMALL_EXPLOSION), numbers come from the Aseprite JSON.
     *
     * Constructor order: file, total frames, columns, frame w, frame h, frame ms, loop,
     * pivot X, pivot Y. Rows = frames / columns. Pivot = the point of the frame that sits
     * on the entity position.
     *
     * Palettes: divine-shield = electric, arcane-orb = water, life-steal-own = its own
     * (health pack), life-steal-electric = electric (mana pack).
     *
     * Which frames get played where: see EffectPresets.
     */
    public enum EffectType {
        // --- sheets without a JSON (worked before, left alone) ---
        HIT_SPARK("hit-spark.png", 16, 4, 136, 80, 33, false, 44, 64),
        MUZZLE_PISTOL("muzzle-pistol.png", 55, 7, 96, 72, 33, false, 44, 66),
        BLACK_HOLE("black-hole.png", 120, 10, 184, 132, 33, true, 92, 124),
        SPAWN_PORTAL("spawn-portal.png", 115, 10, 208, 150, 33, false, 104, 122),

        // --- Menu / background ---
        AURORA("aurora.png", 360, 15, 320, 180, 33, true, 160, 180),
        SHOOTING_STARS("shooting-stars.png", 300, 13, 320, 180, 33, true, 160, 180),
        FIREBALL("fireball.png", 36, 4, 136, 56, 33, true, 100, 29),         // points right, loops
        METEOR("meteor.png", 151, 12, 272, 232, 33, false, 150, 195),        // falls diagonally and explodes
        FIREBALL_ICE("fireball-ice.png", 36, 4, 136, 56, 33, true, 108, 29),    // engine flame of the Standard and Laser ships
        FIREBALL_GOLD("fireball-gold.png", 36, 4, 136, 56, 33, true, 108, 29),  // engine flame of the Artillery ship

        // --- Countdown and UI ---
        COUNTDOWN("countdown.png", 94, 10, 152, 136, 33, false, 76, 68),     // 3 (0-19) 2 (20-39) 1 (40-56) GO! (57-84)
        HEALTH_BAR_HIT("health-bar-hit.png", 61, 5, 160, 64, 33, false, 80, 32),
        SCANNER("scanner.png", 96, 9, 112, 78, 33, false, 41, 38),

        // --- Explosions and hits ---
        SMALL_EXPLOSION("small-explosion.png", 163, 12, 300, 240, 33, false, 152, 190),
        RIPPLES("ripples.png", 60, 5, 136, 52, 33, true, 68, 29),
        PARRY("parry.png", 31, 5, 200, 112, 33, false, 100, 65),
        HIT_FLASH("hit-flash.png", 16, 4, 80, 64, 33, false, 40, 35),        // humanoid silhouette flash (not used)
        COIN_DROP("coin-drop.png", 91, 8, 160, 88, 33, false, 80, 62),

        // --- Weapons (all point to the RIGHT, so rotate them with the flight direction) ---
        MUZZLE_SMG("muzzle-smg.png", 30, 5, 112, 72, 33, false, 57, 42),
        BULLET_TRACER("bullet-tracer.png", 18, 2, 200, 40, 33, true, 185, 20),
        CANNONBALL("cannonball.png", 115, 9, 208, 116, 33, false, 60, 87),   // muzzle blast + smoke
        ROCKET("rocket.png", 36, 4, 288, 76, 33, true, 245, 40),
        HOMING_MISSILE("homing-missile.png", 115, 9, 248, 140, 33, false, 160, 105), // scripted launch, arc and impact
        ARCANE_MISSILES("arcane-missiles.png", 54, 6, 240, 116, 33, false, 24, 58),  // scripted salvo
        FLAME_PILLAR("flame-pillar.png", 151, 15, 184, 256, 33, false, 88, 245),   // not used any more (the laser ship uses smite)
        ARCANE_BEAM("arcane-beam.png", 36, 4, 264, 100, 33, true, 210, 60),
        LIGHTNING_STRIKE("lightning-strike.png", 91, 11, 240, 264, 33, false, 120, 228),   // Smite Storm bolt, hits around frame 12
        MAGIC_CIRCLE_CAST("magic-circle-cast-stone.png", 118, 12, 200, 220, 33, false, 100, 192),   // Annihilation Beam charge circle
        SMITE("smite.png", 85, 9, 224, 176, 33, false, 111, 145),
        // electric palette of smite (same frames/size as smite.png), used by the laser ship's bolt
        SMITE_ELECTRIC("smite-electric.png", 85, 9, 224, 176, 33, false, 111, 145),

        // --- Shields and pickups ---
        DIVINE_SHIELD("divine-shield.png", 72, 9, 88, 84, 33, true, 43, 45),      // electric palette
        ARCANE_ORB("arcane-orb.png", 72, 8, 136, 112, 33, true, 67, 54),          // water palette
        HEART_PICKUP("heart-pickup.png", 36, 7, 56, 60, 33, true, 25, 35),
        POWER_STAR("power-star.png", 48, 7, 88, 84, 33, true, 43, 52),
        LIFE_STEAL_OWN("life-steal-own.png", 67, 7, 184, 100, 33, false, 40, 70),            // its own palette (health)
        LIFE_STEAL_ELECTRIC("life-steal-electric.png", 67, 7, 184, 100, 33, false, 40, 70),  // electric palette (mana)

        // --- Critters (stage 2 and 3 enemies). Pivot = center of the body, not the floor shadow ---
        BAT("bat.png", 72, 8, 112, 80, 33, true, 56, 40),
        BAT_SHADOW("bat-shadow.png", 72, 8, 112, 80, 33, true, 56, 40),
        EYEBALL("eyeball.png", 96, 11, 96, 108, 33, true, 48, 52),
        FLYING_SKULL("flying-skull.png", 72, 10, 96, 132, 33, true, 48, 66),
        FLYING_SKULL_LAVA("flying-skull-lava.png", 72, 10, 96, 132, 33, true, 48, 66),
        GHOST("ghost.png", 72, 9, 96, 100, 33, true, 48, 48),
        JELLYFISH("jellyfish.png", 96, 11, 96, 120, 33, true, 48, 42),
        // flame with little skulls around it (skull king bullet) and the red whirlpool (black hole)
        NECRO_SKULLS("necro-skulls-lava.png", 90, 9, 136, 116, 33, true, 68, 78),
        VOID_ORB("void-orb-blood.png", 96, 10, 168, 160, 33, true, 84, 80),

        // --- Boss cutscene ---
        TELEPORTER_PAD("teleporter-pad.png", 72, 9, 96, 104, 33, true, 47, 90);

        public final String spritePath;
        public final int totalFrames;
        public final int columns;
        public final int rows;
        public final int frameWidth;
        public final int frameHeight;
        public final int frameDurationMs;
        public final double frameDurationSec;
        public final boolean loop;
        public final int pivotX;
        public final int pivotY;

        EffectType(
                String spritePath,
                int totalFrames,
                int columns,
                int frameWidth,
                int frameHeight,
                int frameDurationMs,
                boolean loop,
                int pivotX,
                int pivotY
        ) {
            this.spritePath = spritePath;
            this.totalFrames = totalFrames;
            this.columns = columns;
            this.rows = (int) Math.ceil((double) totalFrames / columns);
            this.frameWidth = frameWidth;
            this.frameHeight = frameHeight;
            this.frameDurationMs = frameDurationMs;
            this.frameDurationSec = frameDurationMs / 1000.0;
            this.loop = loop;
            this.pivotX = pivotX;
            this.pivotY = pivotY;
        }

        /** Pixel rectangle of a frame inside the sheet. */
        public FrameRect getFrameRect(int frameIndex) {
            int clamped = Math.max(0, Math.min(frameIndex, totalFrames - 1));
            int col = clamped % columns;
            int row = clamped / columns;
            return new FrameRect(col * frameWidth, row * frameHeight, frameWidth, frameHeight);
        }
    }

    /** Something to run when an effect finishes. */
    @FunctionalInterface
    public interface EffectCallback {
        void onComplete(ActiveEffect effect);
    }

    public static final class FrameRect {
        public final int x, y, width, height;

        public FrameRect(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }

    /** A sheet image plus the real size of one frame (measured from the PNG). */
    private static final class SpriteInfo {
        final Image image;
        final double frameW;
        final double frameH;

        SpriteInfo(Image image, double frameW, double frameH) {
            this.image = image;
            this.frameW = frameW;
            this.frameH = frameH;
        }
    }

    /** One effect that's currently playing. */
    public static final class ActiveEffect {
        public final EffectType type;
        public double x;
        public double y;
        public double scaleX = 1.0;
        public double scaleY = 1.0;
        public double alpha = 1.0;
        public double rotationRad = 0.0;

        public final int startFrame;
        public final int endFrame;
        public final boolean loop;
        public final double frameDurationSec;

        public double elapsedSeconds = 0.0;
        public int currentFrame;
        public boolean finished = false;

        private boolean homingToTarget = false;
        private double targetX;
        private double targetY;
        private double homingSpeed = 520.0;

        private EffectCallback onComplete;

        // optional: stay glued to a moving point (a gun) for the first frames
        private DoubleSupplier followX;
        private DoubleSupplier followY;
        private int followUntilFrame = 0;

        public ActiveEffect(EffectType type, double x, double y, double scaleX, double scaleY) {
            this(type, x, y, scaleX, scaleY, 0, type.totalFrames - 1, type.loop, type.frameDurationSec, null);
        }

        public ActiveEffect(
                EffectType type,
                double x,
                double y,
                double scaleX,
                double scaleY,
                int startFrame,
                int endFrame,
                boolean loop,
                double frameDurationSec,
                EffectCallback onComplete
        ) {
            this.type = type;
            this.x = x;
            this.y = y;
            this.scaleX = scaleX;
            this.scaleY = scaleY;
            this.startFrame = Math.max(0, Math.min(startFrame, type.totalFrames - 1));
            this.endFrame = Math.max(this.startFrame, Math.min(endFrame, type.totalFrames - 1));
            this.loop = loop;
            this.frameDurationSec = Math.max(0.008, frameDurationSec);
            this.currentFrame = this.startFrame;
            this.onComplete = onComplete;
        }

        /**
         * Keeps the effect on a moving point (e.g. a ship's gun) until the given frame,
         * after that it stays put, like smoke left behind.
         */
        public void follow(DoubleSupplier x, DoubleSupplier y, int untilFrame) {
            this.followX = x;
            this.followY = y;
            this.followUntilFrame = untilFrame;
        }

        /** Makes the effect fly to a point, finishes when it arrives. */
        public void flyTo(double targetX, double targetY, double speedPxPerSec) {
            this.homingToTarget = true;
            this.targetX = targetX;
            this.targetY = targetY;
            this.homingSpeed = Math.max(80.0, speedPxPerSec);
        }

        /** Call every frame if the target moves (e.g. the player ship). */
        public void updateTargetPosition(double targetX, double targetY) {
            this.targetX = targetX;
            this.targetY = targetY;
        }

        public void setOnComplete(EffectCallback onComplete) {
            this.onComplete = onComplete;
        }

        /** Ends an effect early (e.g. its owner died). */
        public void cancel() {
            finished = true;
        }

        /** Moves the effect and advances its frame. */
        public void update(double dtSec) {
            if (finished) {
                return;
            }
            if (followX != null && currentFrame < followUntilFrame) {
                x = followX.getAsDouble();
                y = followY.getAsDouble();
            }

            if (homingToTarget) {
                double dx = targetX - x;
                double dy = targetY - y;
                double dist = Math.hypot(dx, dy);
                double stepMove = homingSpeed * dtSec;
                if (dist <= stepMove || dist < 6.0) {
                    x = targetX;
                    y = targetY;
                    finished = true;
                    if (onComplete != null) {
                        onComplete.onComplete(this);
                    }
                    return;
                }
                x += (dx / dist) * stepMove;
                y += (dy / dist) * stepMove;
            }

            elapsedSeconds += dtSec;
            int advance = (int) (elapsedSeconds / frameDurationSec);
            if (advance > 0) {
                elapsedSeconds -= advance * frameDurationSec;
                int span = endFrame - startFrame + 1;
                int offset = (currentFrame - startFrame) + advance;

                if (offset >= span) {
                    if (loop) {
                        currentFrame = startFrame + (offset % span);
                    } else {
                        currentFrame = endFrame;
                        if (!homingToTarget) {
                            finished = true;
                            if (onComplete != null) {
                                onComplete.onComplete(this);
                            }
                        }
                    }
                } else {
                    currentFrame = startFrame + offset;
                }
            }
        }

        public FrameRect getCurrentFrameRect() {
            return type.getFrameRect(currentFrame);
        }

        public double getDrawX() {
            return x - type.pivotX * scaleX;
        }

        public double getDrawY() {
            return y - type.pivotY * scaleY;
        }
    }

    /** Expanding fading ring. Uses ripples.png, or a plain circle if the sprite is missing. */
    private static final class Ring {
        final double x;
        final double y;
        double age = 0.0;

        Ring(double x, double y) {
            this.x = x;
            this.y = y;
        }
    }

    /** A sheet stretched from a fixed point to a moving target (life steal). */
    private static final class Stream {
        final EffectType type;
        final double srcX;
        final double srcY;
        final DoubleSupplier targetX;
        final DoubleSupplier targetY;
        final Runnable onArrive;
        final int arriveFrame;
        double age = 0.0;
        boolean arrived = false;

        Stream(EffectType type, double srcX, double srcY, DoubleSupplier targetX, DoubleSupplier targetY,
               int arriveFrame, Runnable onArrive) {
            this.type = type;
            this.srcX = srcX;
            this.srcY = srcY;
            this.targetX = targetX;
            this.targetY = targetY;
            this.arriveFrame = arriveFrame;
            this.onArrive = onArrive;
        }

        int frame() {
            return (int) (age / type.frameDurationSec);
        }
    }

    private final List<ActiveEffect> activeEffects = new ArrayList<>();
    private final List<ActiveEffect> pendingEffects = new ArrayList<>();
    private final List<Ring> rings = new ArrayList<>();
    private final List<Stream> streams = new ArrayList<>();
    private final Map<EffectType, SpriteInfo> sprites = new EnumMap<>(EffectType.class);

    // ------------------------------------------------------------ sprites

    /** Registers a loaded sheet and checks it against the numbers in the enum. */
    public void registerSprite(EffectType type, Image image) {
        double frameW = image.getWidth() / type.columns;
        double frameH = image.getHeight() / type.rows;
        double expectedW = (double) type.frameWidth * type.columns;
        double expectedH = (double) type.frameHeight * type.rows;
        if (Math.abs(image.getWidth() - expectedW) > 2 || Math.abs(image.getHeight() - expectedH) > 2) {
            System.out.printf("[EffectSystem] %s: expected %.0fx%.0f (%d cols x %d rows), image is %.0fx%.0f -> auto-fitting frames to %.1fx%.1f%n",
                    type.spritePath, expectedW, expectedH, type.columns, type.rows,
                    image.getWidth(), image.getHeight(), frameW, frameH);
        }
        sprites.put(type, new SpriteInfo(image, frameW, frameH));
    }

    /** True if this sheet was loaded. */
    public boolean hasSprite(EffectType type) {
        return sprites.containsKey(type);
    }

    // -------------------------------------------------------------- spawn

    /** Plays a whole sheet once (or looping, if the type says so) at a position. */
    public ActiveEffect spawn(EffectType type, double worldX, double worldY) {
        return spawn(type, worldX, worldY, 1.0, 1.0);
    }

    /** Same, with a scale. */
    public ActiveEffect spawn(EffectType type, double worldX, double worldY, double scaleX, double scaleY) {
        ActiveEffect fx = new ActiveEffect(type, worldX, worldY, scaleX, scaleY);
        pendingEffects.add(fx);
        return fx;
    }

    public ActiveEffect spawnRange(
            EffectType type,
            double worldX,
            double worldY,
            double scaleX,
            double scaleY,
            int startFrame,
            int endFrame,
            boolean loop,
            double frameDurationSec,
            EffectCallback onComplete
    ) {
        ActiveEffect fx = new ActiveEffect(
                type, worldX, worldY, scaleX, scaleY,
                startFrame, endFrame, loop, frameDurationSec, onComplete
        );
        pendingEffects.add(fx);
        return fx;
    }

    public ActiveEffect spawnFlying(
            EffectType type,
            double startX,
            double startY,
            double targetX,
            double targetY,
            double speedPxPerSec,
            double scale,
            EffectCallback onArrived
    ) {
        ActiveEffect fx = new ActiveEffect(type, startX, startY, scale, scale);
        fx.flyTo(targetX, targetY, speedPxPerSec);
        fx.setOnComplete(onArrived);
        pendingEffects.add(fx);
        return fx;
    }

    /** Expanding fade-out shockwave (radius 10 -> 70 px, alpha 0.7 -> 0). */
    public void spawnShockwave(double worldX, double worldY) {
        rings.add(new Ring(worldX, worldY));
    }

    /**
     * Plays a sheet that connects a fixed source to a moving target, e.g. life-steal orbs flying
     * from a pickup to the ship. Sheet is rotated + stretched so its "target end" lands on the
     * target. Callback runs when the orbs arrive.
     */
    public void spawnStream(
            EffectType type,
            double srcX,
            double srcY,
            DoubleSupplier targetX,
            DoubleSupplier targetY,
            int arriveFrame,
            Runnable onArrive
    ) {
        streams.add(new Stream(type, srcX, srcY, targetX, targetY, arriveFrame, onArrive));
    }

    /** Is one of this type still playing? */
    public boolean hasActiveEffect(EffectType type) {
        for (ActiveEffect fx : activeEffects) {
            if (fx.type == type && !fx.finished) {
                return true;
            }
        }
        for (ActiveEffect fx : pendingEffects) {
            if (fx.type == type && !fx.finished) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------- update

    /** Advances every effect, removes the finished ones. */
    public void update(double dtSec) {
        Iterator<ActiveEffect> it = activeEffects.iterator();
        while (it.hasNext()) {
            ActiveEffect fx = it.next();
            fx.update(dtSec);
            if (fx.finished) {
                it.remove();
            }
        }
        // effects spawned from callbacks wait here so we don't edit the list while looping
        activeEffects.addAll(pendingEffects);
        pendingEffects.clear();

        for (Iterator<Stream> streamIt = streams.iterator(); streamIt.hasNext(); ) {
            Stream st = streamIt.next();
            st.age += dtSec;
            if (!st.arrived && st.frame() >= st.arriveFrame) {
                st.arrived = true;
                if (st.onArrive != null) {
                    st.onArrive.run();
                }
            }
            if (st.frame() >= st.type.totalFrames) {
                if (!st.arrived && st.onArrive != null) {
                    st.onArrive.run();
                }
                streamIt.remove();
            }
        }

        for (Iterator<Ring> ringIt = rings.iterator(); ringIt.hasNext(); ) {
            Ring ring = ringIt.next();
            ring.age += dtSec;
            if (ring.age >= Balance.SHOCKWAVE_SECONDS) {
                ringIt.remove();
            }
        }
    }

    // ------------------------------------------------------------- render

    /** Draws every effect, then rings and streams. */
    public void render(GraphicsContext gc) {
        for (ActiveEffect fx : activeEffects) {
            if (fx.finished) {
                continue;
            }
            drawFrame(gc, fx.type, fx.currentFrame, fx.x, fx.y, fx.scaleX, fx.scaleY, fx.rotationRad, fx.alpha);
        }
        renderStreams(gc);
        renderRings(gc);
    }

    /** Draws the expanding shockwave rings. */
    private void renderRings(GraphicsContext gc) {
        for (Ring ring : rings) {
            double t = Math.min(1.0, ring.age / Balance.SHOCKWAVE_SECONDS);
            double eased = 1.0 - (1.0 - t) * (1.0 - t);               // expands fast, then slows down
            double radius = Balance.SHOCKWAVE_START_RADIUS
                    + (Balance.SHOCKWAVE_END_RADIUS - Balance.SHOCKWAVE_START_RADIUS) * eased;
            double alpha = Balance.SHOCKWAVE_START_ALPHA * (1.0 - t);

            // ripples.png: widest ellipse is ~115 px, so scale = diameter / 115
            double scale = (radius * 2) / 115.0;
            int frame = frameAt(EffectType.RIPPLES, ring.age);
            if (drawFrame(gc, EffectType.RIPPLES, frame, ring.x, ring.y, scale, scale, 0.0, alpha)) {
                continue;
            }
            gc.save();
            gc.setGlobalAlpha(alpha);
            gc.setStroke(Color.web("#bfe3ff"));
            gc.setLineWidth(1.5 + 3.0 * (1.0 - t));
            gc.strokeOval(ring.x - radius, ring.y - radius, radius * 2, radius * 2);
            gc.restore();
        }
    }

    /** Draws the life-steal streams. */
    private void renderStreams(GraphicsContext gc) {
        for (Stream st : streams) {
            double tx = st.targetX.getAsDouble();
            double ty = st.targetY.getAsDouble();
            double dx = st.srcX - tx;
            double dy = st.srcY - ty;
            double dist = Math.max(1.0, Math.hypot(dx, dy));
            // in the sheet the orbs travel from (140, 68) to (40, 70) = 100 px
            double stretch = Math.max(0.6, Math.min(3.0, dist / 100.0));
            double scaleY = 1.0 + (stretch - 1.0) * 0.3;
            drawFrame(gc, st.type, st.frame(), tx, ty, stretch, scaleY, Math.atan2(dy, dx), 1.0);
        }
    }

    /**
     * Draws one frame around its pivot. Entities use this directly (bullets, shields...).
     * Returns false if the sprite isn't loaded, so the caller can draw a fallback shape.
     */
    public boolean drawFrame(
            GraphicsContext gc,
            EffectType type,
            int frame,
            double x,
            double y,
            double scaleX,
            double scaleY,
            double rotationRad,
            double alpha
    ) {
        SpriteInfo info = sprites.get(type);
        if (info == null) {
            return false;
        }
        int clamped = Math.max(0, Math.min(frame, type.totalFrames - 1));
        int col = clamped % type.columns;
        int row = clamped / type.columns;

        gc.save();
        gc.setGlobalAlpha(Math.max(0.0, Math.min(1.0, alpha)) * gc.getGlobalAlpha());
        gc.translate(x, y);
        if (rotationRad != 0.0) {
            gc.rotate(Math.toDegrees(rotationRad));
        }
        gc.drawImage(
                info.image,
                col * info.frameW, row * info.frameH, info.frameW, info.frameH,
                -type.pivotX * scaleX, -type.pivotY * scaleY,
                type.frameWidth * scaleX, type.frameHeight * scaleY
        );
        gc.restore();
        return true;
    }

    /** Same, but picks the frame from a running clock (seconds). */
    public boolean drawLooping(
            GraphicsContext gc,
            EffectType type,
            double clockSec,
            double x,
            double y,
            double scaleX,
            double scaleY,
            double alpha
    ) {
        return drawFrame(gc, type, frameAt(type, clockSec), x, y, scaleX, scaleY, 0.0, alpha);
    }

    /** Draws one frame stretched into a rectangle (backgrounds, banners). */
    public boolean drawFrameStretched(
            GraphicsContext gc,
            EffectType type,
            int frame,
            double dx,
            double dy,
            double dw,
            double dh,
            double alpha
    ) {
        SpriteInfo info = sprites.get(type);
        if (info == null) {
            return false;
        }
        int clamped = Math.max(0, Math.min(frame, type.totalFrames - 1));
        int col = clamped % type.columns;
        int row = clamped / type.columns;

        double previousAlpha = gc.getGlobalAlpha();
        gc.setGlobalAlpha(Math.max(0.0, Math.min(1.0, alpha)) * previousAlpha);
        gc.drawImage(info.image, col * info.frameW, row * info.frameH, info.frameW, info.frameH, dx, dy, dw, dh);
        gc.setGlobalAlpha(previousAlpha);
        return true;
    }

    /**
     * Draws part of a frame into a rectangle, around the pivot of the current transform.
     * Used to stretch the middle of a beam without stretching its glowing head.
     * Source numbers are "nominal" frame pixels (the ones from the JSON).
     */
    public boolean drawFrameSlice(
            GraphicsContext gc,
            EffectType type,
            int frame,
            double srcX,
            double srcY,
            double srcW,
            double srcH,
            double destX,
            double destY,
            double destW,
            double destH,
            double alpha
    ) {
        SpriteInfo info = sprites.get(type);
        if (info == null) {
            return false;
        }
        int clamped = Math.max(0, Math.min(frame, type.totalFrames - 1));
        int col = clamped % type.columns;
        int row = clamped / type.columns;
        double kx = info.frameW / type.frameWidth;     // nominal -> real pixels (1.0 when the JSON is right)
        double ky = info.frameH / type.frameHeight;

        double previousAlpha = gc.getGlobalAlpha();
        gc.setGlobalAlpha(Math.max(0.0, Math.min(1.0, alpha)) * previousAlpha);
        gc.drawImage(info.image,
                col * info.frameW + srcX * kx, row * info.frameH + srcY * ky, srcW * kx, srcH * ky,
                destX, destY, destW, destH);
        gc.setGlobalAlpha(previousAlpha);
        return true;
    }

    /** Which frame a looping sheet shows at this clock time. */
    public int frameAt(EffectType type, double clockSec) {
        return ((int) Math.floor(clockSec / type.frameDurationSec)) % type.totalFrames;
    }

    /** Throws everything away (new game / back to menu). */
    public void clear() {
        activeEffects.clear();
        pendingEffects.clear();
        rings.clear();
        streams.clear();
    }

    public List<ActiveEffect> getActiveEffects() {
        return activeEffects;
    }
}
