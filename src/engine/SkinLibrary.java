package engine;

import java.util.EnumMap;
import java.util.Map;

import engine.EffectSystem.EffectType;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

/**
 * The ship pictures (players, enemies, boss) and the spots on them that matter for effects:
 * where the guns are (muzzle flashes) and where the engines are (exhaust flames).
 * Pictures were cut out of the 2048 px artwork and scaled to 512 px, the coordinates
 * below are in those 512 px pictures.
 */
public class SkinLibrary {

    /** How a ship is drawn right now. */
    public enum Flash { NONE, WHITE, RED }

    /** Every ship picture with its size, gun points and engine points. */
    public enum Skin {
        // file, picture size, width on screen, muzzle points, engine points, flame sprite, flame scale
        PLAYER_STANDARD("ship-standard.png", 499, 512, 60,
                new double[][]{{193, 16}, {298, 16}},
                new double[][]{{186, 498}, {310, 498}}, EffectType.FIREBALL_ICE, 0.34),
        PLAYER_LASER("ship-laser.png", 512, 485, 64,
                new double[][]{{256, 22}},
                new double[][]{{189, 461}, {255, 472}, {321, 461}}, EffectType.FIREBALL_ICE, 0.30),
        PLAYER_ARTILLERY("ship-artillery.png", 512, 398, 70,
                new double[][]{{152, 52}, {372, 52}},
                new double[][]{{150, 378}, {203, 388}, {307, 388}, {358, 378}}, EffectType.FIREBALL_GOLD, 0.30),

        // Enemies face down. First muzzle is always the middle one.
        ENEMY_SHOOTER("enemy-shooter.png", 512, 447, 58,
                new double[][]{{203, 444}, {308, 444}}, new double[0][], null, 0),
        ENEMY_LASER("enemy-laser.png", 512, 481, 64,
                new double[][]{{256, 455}}, new double[0][], null, 0),
        ENEMY_ELITE("enemy-elite.png", 512, 411, 92,
                new double[][]{{256, 372}, {125, 296}, {386, 296}}, new double[0][], null, 0),
        ENEMY_BOSS("enemy-boss.png", 512, 481, 230,
                new double[][]{{256, 366}, {78, 340}, {435, 340}}, new double[0][], null, 0);

        public final String file;
        public final int sourceWidth;
        public final int sourceHeight;
        public final double drawWidth;
        public final double drawHeight;
        public final EffectType flameSprite;
        public final double flameScale;
        private final double[][] muzzles;   // local offsets from the ship center, in game pixels
        private final double[][] engines;

        Skin(String file, int sourceWidth, int sourceHeight, double drawWidth,
             double[][] muzzlePixels, double[][] enginePixels, EffectType flameSprite, double flameScale) {
            this.file = file;
            this.sourceWidth = sourceWidth;
            this.sourceHeight = sourceHeight;
            this.drawWidth = drawWidth;
            this.drawHeight = drawWidth * sourceHeight / sourceWidth;
            this.flameSprite = flameSprite;
            this.flameScale = flameScale;
            this.muzzles = toLocal(muzzlePixels);
            this.engines = toLocal(enginePixels);
        }

        /** Converts picture pixels to offsets from the ship center. */
        private double[][] toLocal(double[][] pixels) {
            double scale = drawWidth / sourceWidth;
            double[][] result = new double[pixels.length][2];
            for (int i = 0; i < pixels.length; i++) {
                result[i][0] = (pixels[i][0] - sourceWidth / 2.0) * scale;
                result[i][1] = (pixels[i][1] - sourceHeight / 2.0) * scale;
            }
            return result;
        }

        /** Gun positions as offsets from the ship center (game pixels). */
        public double[][] muzzleOffsets() { return muzzles; }

        /** Engine nozzle positions as offsets from the ship center (game pixels). */
        public double[][] engineOffsets() { return engines; }
    }

    private final Map<Skin, Image> normal = new EnumMap<>(Skin.class);
    private final Map<Skin, Image> white = new EnumMap<>(Skin.class);
    private final Map<Skin, Image> red = new EnumMap<>(Skin.class);
    private final Map<Skin, Image> twin = new EnumMap<>(Skin.class);   // hue-shifted copy for P2 when both fly the same ship

    /** Registers a loaded picture and makes the white + red hit-flash copies. */
    public void register(Skin skin, Image image) {
        normal.put(skin, image);
        white.put(skin, tinted(image, Color.WHITE, 0.8));
        red.put(skin, tinted(image, Color.web("#ff2d2d"), 0.7));
        twin.put(skin, hueShifted(image, 81.0));
    }

    /** Is this picture loaded? */
    public boolean has(Skin skin) {
        return normal.containsKey(skin);
    }

    /** Draws the ship centered on (0, 0). False if the picture is missing (draw a fallback). */
    public boolean draw(GraphicsContext gc, Skin skin, Flash flash) {
        return draw(gc, skin, flash, false);
    }

    /**
     * Same, but twin = true uses the pre-shifted colors (P2 with the same ship as P1).
     * It's baked into a picture on purpose: a live ColorAdjust on the canvas made the ship flicker.
     */
    public boolean draw(GraphicsContext gc, Skin skin, Flash flash, boolean twinColors) {
        Image image = switch (flash) {
            case WHITE -> white.get(skin);
            case RED -> red.get(skin);
            default -> twinColors ? twin.get(skin) : normal.get(skin);
        };
        if (image == null) {
            return false;
        }
        gc.drawImage(image, -skin.drawWidth / 2.0, -skin.drawHeight / 2.0, skin.drawWidth, skin.drawHeight);
        return true;
    }

    /** Blends every visible pixel toward a color, keeps the transparency. */
    private static Image tinted(Image source, Color color, double amount) {
        int w = (int) source.getWidth();
        int h = (int) source.getHeight();
        PixelReader reader = source.getPixelReader();
        if (reader == null) {
            return source;
        }
        WritableImage result = new WritableImage(w, h);
        PixelWriter writer = result.getPixelWriter();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                Color c = reader.getColor(x, y);
                if (c.getOpacity() <= 0.0) {
                    continue;
                }
                writer.setColor(x, y, new Color(
                        c.getRed() + (color.getRed() - c.getRed()) * amount,
                        c.getGreen() + (color.getGreen() - c.getGreen()) * amount,
                        c.getBlue() + (color.getBlue() - c.getBlue()) * amount,
                        c.getOpacity()));
            }
        }
        return result;
    }

    /** Rotates the hue of every pixel by the given degrees, keeps the transparency. */
    private static Image hueShifted(Image source, double degrees) {
        int w = (int) source.getWidth();
        int h = (int) source.getHeight();
        PixelReader reader = source.getPixelReader();
        if (reader == null) {
            return source;
        }
        WritableImage result = new WritableImage(w, h);
        PixelWriter writer = result.getPixelWriter();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                Color c = reader.getColor(x, y);
                if (c.getOpacity() <= 0.0) {
                    continue;
                }
                writer.setColor(x, y, c.deriveColor(degrees, 1.0, 1.0, 1.0));
            }
        }
        return result;
    }
}
