package model;

import engine.Balance;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * Base class of everything on the battlefield. Position (x, y) is always the CENTER and
 * the hit box is an axis-aligned rectangle around it.
 */
public abstract class GameEntity {
    // encapsulation: state is private, subclasses go through getters/setters
    private double x;
    private double y;
    private double vx;
    private double vy;
    private double width;
    private double height;
    private double hp;
    private double maxHp;
    private boolean active = true;

    // hit feedback (visual only, never touches the real x, y)
    private double flashTimer = 0.0;      // flash time left (seconds)
    private boolean flashRed = false;     // true = player hit (red), false = enemy hit (white)
    private double scaleX = 1.0;          // squash & stretch, horizontal
    private double scaleY = 1.0;          // squash & stretch, vertical
    private double bounceOffsetX = 0.0;   // tiny knock-back, X
    private double bounceOffsetY = 0.0;   // tiny knock-back, Y

    /** x, y = center. maxHp = starting health. */
    public GameEntity(double x, double y, double width, double height, double maxHp) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.maxHp = maxHp;
        this.hp = maxHp;
    }

    /** Advances the entity by dt seconds. Subclasses decide what that means. */
    public abstract void update(double dt);

    /** Draws the entity centered on (0, 0) of an already moved + scaled canvas. */
    protected abstract void drawBody(GraphicsContext gc);

    /**
     * Template method: moves the canvas to the entity, applies squash/stretch, then the subclass draws itself.
     */
    public void render(GraphicsContext gc) {
        if (!active) {
            return;
        }
        gc.save();
        gc.translate(getRenderX(), getRenderY());
        gc.scale(scaleX, scaleY);
        drawBody(gc);
        gc.restore();
    }

    /** White/red while the hit flash runs, otherwise the normal color. */
    protected Color flashTint(Color normal) {
        if (flashTimer <= 0) {
            return normal;
        }
        return flashRed ? Color.RED : Color.WHITE;
    }

    /**
     * Pixel-art 2.5D polygon: dark drop shadow, colored hull, thin light edge so it looks slightly beveled.
     */
    protected static void fillBeveled(GraphicsContext gc, double[] xs, double[] ys, Color color) {
        gc.save();
        gc.translate(3, 5);
        gc.setFill(Color.rgb(0, 0, 0, 0.35));
        gc.fillPolygon(xs, ys, xs.length);
        gc.restore();

        gc.setFill(color);
        gc.fillPolygon(xs, ys, xs.length);
        gc.setStroke(color.brighter());
        gc.setLineWidth(1.5);
        gc.strokePolygon(xs, ys, xs.length);
    }

    /** Hit feedback: flash + squash/stretch + tiny bounce (real x, y untouched). */
    public void triggerHitFeedback(boolean isPlayerHit) {
        this.flashTimer = Balance.FLASH_SECONDS;
        this.flashRed = isPlayerHit;

        if (isPlayerHit) {
            this.scaleX = 1.15;
            this.scaleY = 0.85;
            this.bounceOffsetY = 4.0;
        } else {
            this.scaleX = 1.18;
            this.scaleY = 0.82;
            this.bounceOffsetX = (Math.random() < 0.5 ? -1 : 1) * (4.0 + Math.random() * 2.0);
            this.bounceOffsetY = -3.0;
        }
    }

    /** Eases squash/stretch and bounce back to normal so nothing stays deformed. */
    protected void updateFeedback(double dt) {
        if (flashTimer > 0) {
            flashTimer = Math.max(0, flashTimer - dt);
        }

        double lerpSpeed = Math.min(1.0, dt * 18.0);
        scaleX += (1.0 - scaleX) * lerpSpeed;
        scaleY += (1.0 - scaleY) * lerpSpeed;
        bounceOffsetX += (0.0 - bounceOffsetX) * lerpSpeed;
        bounceOffsetY += (0.0 - bounceOffsetY) * lerpSpeed;
    }

    /** Rectangle collision test between two center-based hit boxes. */
    public boolean intersects(GameEntity other) {
        if (!this.active || !other.active) {
            return false;
        }
        return Math.abs(this.x - other.x) < (this.width + other.width) * 0.5
                && Math.abs(this.y - other.y) < (this.height + other.height) * 0.5;
    }

    // getters & setters
    public double getX() { return x; }
    public void setX(double x) { this.x = x; }

    public double getY() { return y; }
    public void setY(double y) { this.y = y; }

    public double getVx() { return vx; }
    public void setVx(double vx) { this.vx = vx; }

    public double getVy() { return vy; }
    public void setVy(double vy) { this.vy = vy; }

    public double getWidth() { return width; }
    public void setWidth(double width) { this.width = width; }

    public double getHeight() { return height; }
    public void setHeight(double height) { this.height = height; }

    public double getHp() { return hp; }
    /** Clamps health, and marks the entity dead at 0. */
    public void setHp(double hp) {
        this.hp = Math.max(0, Math.min(maxHp, hp));
        if (this.hp <= 0) {
            this.active = false;
        }
    }

    public double getMaxHp() { return maxHp; }
    public void setMaxHp(double maxHp) { this.maxHp = Math.max(1, maxHp); }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public boolean isFlashing() { return flashTimer > 0; }
    public boolean isFlashRed() { return flashRed; }
    public double getScaleX() { return scaleX; }
    public double getScaleY() { return scaleY; }
    public double getRenderX() { return x + bounceOffsetX; }
    public double getRenderY() { return y + bounceOffsetY; }
}
