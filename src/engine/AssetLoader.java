package engine;

import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;
import javafx.scene.image.PixelWriter;
import javafx.scene.paint.Color;
import javafx.scene.image.WritableImage;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import engine.EffectSystem.EffectType;

/** Loads PNGs from the classpath (/assets) or from an "assets" folder next to the project. */
public final class AssetLoader {

    /** Static helper, no instances. */
    private AssetLoader() {
    }

    /** Returns the image, or null if it can't be found anywhere. */
    public static Image loadImage(String fileName) {
        InputStream is = AssetLoader.class.getResourceAsStream("/assets/" + fileName);
        if (is != null) {
            return new Image(is);
        }
        is = AssetLoader.class.getResourceAsStream("/" + fileName);
        if (is != null) {
            return new Image(is);
        }
        File f = new File("assets/" + fileName);
        if (f.exists()) {
            return new Image(f.toURI().toString());
        }
        return null;
    }

    /** Loads an image pre-scaled to this size (smooth, keeps proportions). */
    public static Image loadImageScaled(String fileName, double width, double height) {
        InputStream is = AssetLoader.class.getResourceAsStream("/assets/" + fileName);
        if (is != null) {
            return new Image(is, width, height, true, true);
        }
        is = AssetLoader.class.getResourceAsStream("/" + fileName);
        if (is != null) {
            return new Image(is, width, height, true, true);
        }
        File f = new File("assets/" + fileName);
        if (f.exists()) {
            return new Image(f.toURI().toString(), width, height, true, true);
        }
        return null;
    }

    /**
     * Loads the ship pictures at 2x their on-screen size so they stay sharp when the window
     * is scaled up. Missing ones are skipped (ships then fall back to plain shapes).
     */
    public static void loadSkins(SkinLibrary skins) {
        List<String> missing = new ArrayList<>();
        for (SkinLibrary.Skin skin : SkinLibrary.Skin.values()) {
            Image image = loadImageScaled(skin.file, skin.drawWidth * 2, skin.drawHeight * 2);
            if (image != null) {
                skins.register(skin, image);
            } else {
                missing.add(skin.file);
            }
        }
        if (!missing.isEmpty()) {
            System.out.println("[AssetLoader] Missing ship pictures (simple shapes are used): " + missing);
        }
    }

    /** Loads every sheet in EffectType, prints the ones that are missing. */
    public static void loadEffectSprites(EffectSystem effects) {
        List<String> missing = new ArrayList<>();
        for (EffectType type : EffectType.values()) {
            Image image = loadImage(type.spritePath);
            if (image == null && type == EffectType.SMITE_ELECTRIC) {
                // no smite-electric.png? make a blue copy of smite.png so it still looks right
                Image plain = loadImage(EffectType.SMITE.spritePath);
                if (plain != null) {
                    System.out.println("[AssetLoader] smite-electric.png not found, using a blue copy of smite.png");
                    image = recolor(type, plain);
                }
            }
            if (image != null) {
                effects.registerSprite(type, withoutHumanoid(type, image));
            } else {
                missing.add(type.spritePath);
            }
        }
        if (!missing.isEmpty()) {
            System.out.println("[AssetLoader] Missing sprite sheets (fallback shapes are used): " + missing);
        }
    }

    /**
     * Fallback only: blue copy of smite.png (yellow/orange pixels turned blue, white and gray stay).
     * Only used when the real smite-electric.png is missing.
     */
    private static Image recolor(EffectType type, Image source) {
        if (type != EffectType.SMITE_ELECTRIC || source.getPixelReader() == null) {
            return source;
        }
        int w = (int) source.getWidth();
        int h = (int) source.getHeight();
        PixelReader reader = source.getPixelReader();
        WritableImage result = new WritableImage(w, h);
        PixelWriter writer = result.getPixelWriter();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                Color c = reader.getColor(x, y);
                if (c.getOpacity() <= 0.0) {
                    continue;
                }
                if (c.getSaturation() > 0.12) {
                    double hue = (c.getHue() + 170.0) % 360.0;      // yellow (55) -> blue (225)
                    c = Color.hsb(hue, Math.min(1.0, c.getSaturation() * 1.05), c.getBrightness(), c.getOpacity());
                }
                writer.setColor(x, y, c);
            }
        }
        return result;
    }

    /**
     * scanner.png and life-steal-*.png have a little human outline in them (made for a character,
     * not a spaceship). This wipes it from every frame so only the brackets / orbs are left.
     * Rectangles are in frame pixels (x0, y0, x1, y1).
     */
    private static Image withoutHumanoid(EffectType type, Image source) {
        int[][] areas = switch (type) {
            // the silhouette inside the brackets + its base line
            case SCANNER -> new int[][]{{28, 18, 54, 57}, {35, 56, 48, 62}};
            // silhouette at the target end
            case LIFE_STEAL_OWN, LIFE_STEAL_ELECTRIC -> new int[][]{{20, 46, 52, 95}};
            default -> null;
        };
        if (areas == null || source.getPixelReader() == null) {
            return source;
        }
        int w = (int) source.getWidth();
        int h = (int) source.getHeight();
        WritableImage copy = new WritableImage(source.getPixelReader(), w, h);
        PixelWriter writer = copy.getPixelWriter();
        for (int frame = 0; frame < type.totalFrames; frame++) {
            int originX = (frame % type.columns) * type.frameWidth;
            int originY = (frame / type.columns) * type.frameHeight;
            for (int[] area : areas) {
                for (int y = area[1]; y <= area[3]; y++) {
                    for (int x = area[0]; x <= area[2]; x++) {
                        if (originX + x < w && originY + y < h) {
                            writer.setArgb(originX + x, originY + y, 0);
                        }
                    }
                }
            }
        }
        return copy;
    }
}
