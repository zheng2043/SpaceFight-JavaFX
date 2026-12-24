package model;

import java.util.HashSet;
import java.util.Set;

import engine.Balance;
import engine.BattleContext;
import engine.EffectSystem;
import engine.EffectSystem.EffectType;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * A hostile laser: first a red dashed aim line, then a damaging beam drawn with the arcane-beam
 * sprite. Laser ships use it with a fixed angle, the boss with a sweeping one.
 */
public class BeamHazard {

    /** Aiming (harmless), firing (hurts), done. */
    public enum State { WARNING, FIRING, DONE }

    private static final double BEAM_LENGTH = 1500.0;

    private final BattleContext ctx;
    private final double originX;
    private final double originY;
    private double angleRad;            // 0 = right, PI/2 = down (screen coords)
    private final double angularSpeed;  // radians per second while firing
    private final double width;
    private final double damage;
    private final double warningSeconds;
    private final double fireSeconds;

    private State state = State.WARNING;
    private double timer = 0.0;
    private final Set<PlayerShip> alreadyHit = new HashSet<>();

    public BeamHazard(
            BattleContext ctx,
            double originX,
            double originY,
            double angleRad,
            double angularSpeed,
            double width,
            double damage,
            double warningSeconds,
            double fireSeconds
    ) {
        this.ctx = ctx;
        this.originX = originX;
        this.originY = originY;
        this.angleRad = angleRad;
        this.angularSpeed = angularSpeed;
        this.width = width;
        this.damage = damage;
        this.warningSeconds = warningSeconds;
        this.fireSeconds = fireSeconds;
    }

    /** Counts the timers and turns the beam while it fires. */
    public void update(double dt) {
        if (state == State.DONE) {
            return;
        }
        timer += dt;
        if (state == State.WARNING && timer >= warningSeconds) {
            state = State.FIRING;
            timer = 0.0;
        } else if (state == State.FIRING) {
            angleRad += angularSpeed * dt;
            if (timer >= fireSeconds) {
                state = State.DONE;
            }
        }
    }

    /** True while the beam is dangerous and touching the ship. */
    public boolean hits(PlayerShip player) {
        if (state != State.FIRING || !player.isActive()) {
            return false;
        }
        double dx = Math.cos(angleRad);
        double dy = Math.sin(angleRad);
        double px = player.getX() - originX;
        double py = player.getY() - originY;
        double along = px * dx + py * dy;
        if (along < 0 || along > BEAM_LENGTH) {
            return false;
        }
        double distance = Math.abs(px * dy - py * dx);
        return distance < width * 0.5 + player.getWidth() * 0.35;
    }

    /** Each player only gets hurt once per beam, so a slow sweep can't chain-hit. */
    public boolean registerHit(PlayerShip player) {
        return alreadyHit.add(player);
    }

    /** Damage of one hit. */
    public double getDamage() {
        return damage;
    }

    /** True when it can be removed. */
    public boolean isDone() {
        return state == State.DONE;
    }

    /** Current state. */
    public State getState() {
        return state;
    }

    // ------------------------------------------------------------- render

    /** Draws the aim line or the beam. */
    public void render(GraphicsContext gc) {
        if (state == State.DONE) {
            return;
        }
        if (state == State.WARNING) {
            renderAimLine(gc);
        } else if (!renderArcaneBeam(gc)) {
            renderFallbackBeam(gc);
        }
    }

    /** Red dashed aim line. */
    private void renderAimLine(GraphicsContext gc) {
        double toX = originX + Math.cos(angleRad) * BEAM_LENGTH;
        double toY = originY + Math.sin(angleRad) * BEAM_LENGTH;
        gc.save();
        gc.setGlobalAlpha(0.45 + 0.35 * Math.sin(timer * 22.0));
        gc.setStroke(Color.web("#ff3b4f"));
        gc.setLineWidth(2.0);
        gc.setLineDashes(12, 8);
        gc.strokeLine(originX, originY, toX, toY);
        gc.restore();
    }

    /**
     * arcane-beam.png: glowing head is on the right (x = 210), body runs to the left.
     * The body is stretched along the beam, the head keeps its proportions.
     */
    private boolean renderArcaneBeam(GraphicsContext gc) {
        EffectSystem fx = ctx.effects();
        if (!fx.hasSprite(EffectType.ARCANE_BEAM)) {
            return false;
        }
        int frame = fx.frameAt(EffectType.ARCANE_BEAM, ctx.clock());
        double thickness = Math.max(0.5, width / 30.0);        // glow is about 30 px tall at scale 1
        double headStart = (185 - 210) * thickness;
        double bodyLength = BEAM_LENGTH + headStart;

        gc.save();
        gc.translate(originX, originY);
        gc.rotate(Math.toDegrees(angleRad) + 180.0);           // local +x points backwards, beam goes toward -x
        fx.drawFrameSlice(gc, EffectType.ARCANE_BEAM, frame, 70, 0, 115, 100,
                -BEAM_LENGTH, -60 * thickness, bodyLength, 100 * thickness, 1.0);
        fx.drawFrameSlice(gc, EffectType.ARCANE_BEAM, frame, 185, 0, 65, 100,
                headStart, -60 * thickness, 65 * thickness, 100 * thickness, 1.0);
        gc.restore();
        return true;
    }

    /** Plain glowing line, only when the sprite is missing. */
    private void renderFallbackBeam(GraphicsContext gc) {
        double toX = originX + Math.cos(angleRad) * BEAM_LENGTH;
        double toY = originY + Math.sin(angleRad) * BEAM_LENGTH;
        gc.save();
        gc.setStroke(Color.web("#ff4d6d", 0.35));
        gc.setLineWidth(width * 1.5);
        gc.strokeLine(originX, originY, toX, toY);
        gc.setStroke(Color.WHITE);
        gc.setLineWidth(width * 0.28);
        gc.strokeLine(originX, originY, toX, toY);
        gc.restore();
    }
}
