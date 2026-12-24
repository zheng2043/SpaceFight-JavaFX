package engine;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Scrolling pixel stars behind everything. Speed can be boosted for transitions. */
public class Starfield {

    /** One star. */
    private static final class Star {
        double x, y, speed;
        int size;
        double alpha;
    }

    private final Random random = new Random();
    private final List<Star> stars = new ArrayList<>();
    private double speedMultiplier = 1.0;

    /** Scatters this many stars. */
    public Starfield(int count) {
        for (int i = 0; i < count; i++) {
            Star s = new Star();
            s.size = random.nextInt(100) < 25 ? 4 : 2;
            s.speed = s.size == 4 ? 36 + random.nextDouble() * 24 : 15 + random.nextDouble() * 16;
            s.x = random.nextInt(Balance.WORLD_WIDTH);
            s.y = random.nextInt(Balance.WORLD_HEIGHT);
            s.alpha = 0.30 + random.nextDouble() * 0.55;
            stars.add(s);
        }
    }

    /** Scroll speed factor (cutscenes rush the stars). */
    public void setSpeedMultiplier(double multiplier) {
        this.speedMultiplier = multiplier;
    }

    /** Current speed factor. */
    public double getSpeedMultiplier() {
        return speedMultiplier;
    }

    /** Scrolls the stars, wraps them around. */
    public void update(double dt) {
        for (Star s : stars) {
            s.y += s.speed * speedMultiplier * dt;
            if (s.y > Balance.WORLD_HEIGHT) {
                s.y -= Balance.WORLD_HEIGHT + s.size;
                s.x = random.nextInt(Balance.WORLD_WIDTH);
            }
        }
    }

    /** brightness: 1.0 for menus, lower in battle so bullets stay readable */
    public void render(GraphicsContext gc, double brightness) {
        for (Star s : stars) {
            gc.setFill(Color.rgb(210, 224, 255, Math.min(1.0, s.alpha * brightness)));
            int px = ((int) s.x / 2) * 2;
            int py = ((int) s.y / 2) * 2;
            double stretch = Math.max(1.0, Math.min(6.0, speedMultiplier * 0.5)); // streaks when rushing
            gc.fillRect(px, py, s.size, s.size * stretch);
        }
    }
}
