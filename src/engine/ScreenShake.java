package engine;

import java.util.Random;

/** Short camera shake: 5 px for 0.12 s by default, dies down quickly. */
public class ScreenShake {

    private final Random random = new Random();
    private double timeLeft = 0.0;
    private double duration = 0.0;
    private double amplitude = 0.0;
    private double offsetX = 0.0;
    private double offsetY = 0.0;

    /** Starts a shake (won't replace a stronger one that's still running). */
    public void trigger(double seconds, double amplitudePx) {
        if (seconds >= timeLeft) {
            this.duration = seconds;
            this.timeLeft = seconds;
            this.amplitude = amplitudePx;
        }
    }

    /** Counts the shake down and picks a random offset. */
    public void update(double dt) {
        if (timeLeft <= 0.0) {
            offsetX = 0.0;
            offsetY = 0.0;
            return;
        }
        timeLeft = Math.max(0.0, timeLeft - dt);
        double strength = amplitude * (timeLeft / duration);
        offsetX = (random.nextDouble() * 2 - 1) * strength;
        offsetY = (random.nextDouble() * 2 - 1) * strength;
    }

    public double getOffsetX() { return offsetX; }
    public double getOffsetY() { return offsetY; }

    /** Stops shaking. */
    public void reset() {
        timeLeft = 0.0;
        offsetX = 0.0;
        offsetY = 0.0;
    }
}
