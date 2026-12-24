package ui;

import java.util.function.BiConsumer;

import engine.EffectSystem;
import engine.EffectSystem.EffectType;
import engine.SkinLibrary;
import engine.SkinLibrary.Flash;
import engine.SkinLibrary.Skin;
import javafx.animation.AnimationTimer;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import model.ShipType;
import model.Skill;

/**
 * Controls rules_view.fxml. The FXML only has the tab buttons, this class builds the five pages in code.
 * Pages are mostly pictures: key caps, the real ship / enemy sprites (animated with the same
 * sprite sheets the game uses) and short captions, so it isn't a wall of text.
 */
public class RulesController {

    private static final String FONT = "-fx-font-family: 'Consolas', 'Courier New', monospace;";

    @FXML private StackPane pageHolder;
    @FXML private Button tabControls;
    @FXML private Button tabShips;
    @FXML private Button tabEnemies;
    @FXML private Button tabItems;
    @FXML private Button tabStages;

    private EffectSystem effects;
    private SkinLibrary skins;
    private Runnable onClose;

    /** All the little canvases on the current page, redrawn every frame by the timer. */
    private final java.util.List<Picture> pictures = new java.util.ArrayList<>();
    private double clock = 0.0;
    private AnimationTimer timer;

    /** Draws one picture at time t into a canvas of the given size. */
    private record Picture(Canvas canvas, BiConsumer<GraphicsContext, Double> painter) {
    }

    /** Gives the controller the sprite libraries and what to do on BACK. */
    public void init(EffectSystem effects, SkinLibrary skins, Runnable onClose) {
        this.effects = effects;
        this.skins = skins;
        this.onClose = onClose;
        timer = new AnimationTimer() {
            private long last = 0L;

            @Override
            public void handle(long now) {
                if (last != 0L) {
                    clock += (now - last) / 1_000_000_000.0;
                }
                last = now;
                for (Picture p : pictures) {
                    GraphicsContext gc = p.canvas().getGraphicsContext2D();
                    gc.clearRect(0, 0, p.canvas().getWidth(), p.canvas().getHeight());
                    // save/restore, otherwise every frame's translate/scale piles up on the canvas
                    gc.save();
                    p.painter().accept(gc, clock);
                    gc.restore();
                }
            }
        };
    }

    /** Opens on the CONTROLS page and starts the sprite animation. */
    public void open() {
        showPage(0);
        timer.start();
    }

    // ------------------------------------------------------------------- tabs

    @FXML
    private void onTabControls() {
        showPage(0);
    }

    @FXML
    private void onTabShips() {
        showPage(1);
    }

    @FXML
    private void onTabEnemies() {
        showPage(2);
    }

    @FXML
    private void onTabItems() {
        showPage(3);
    }

    @FXML
    private void onTabStages() {
        showPage(4);
    }

    /** Back button: stop animating and close. */
    @FXML
    private void onBack() {
        timer.stop();
        onClose.run();
    }

    /** Builds and shows one page, and highlights its tab. */
    private void showPage(int index) {
        pictures.clear();
        Pane page = switch (index) {
            case 0 -> controlsPage();
            case 1 -> shipsPage();
            case 2 -> enemiesPage();
            case 3 -> itemsPage();
            default -> stagesPage();
        };
        pageHolder.getChildren().setAll(page);
        Button[] tabs = {tabControls, tabShips, tabEnemies, tabItems, tabStages};
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setStyle(i == index ? "-fx-background-color: #6b82ff; -fx-text-fill: white;" : "");
        }
    }

    // ------------------------------------------------------------------ pages

    /** Keys for both players, drawn as key caps. */
    private Pane controlsPage() {
        HBox players = new HBox(36,
                keyBlock("PLAYER 1", new String[]{"W", "A", "S", "D"}, "SPACE", "1  2  3", "move  /  fire  /  skills"),
                keyBlock("PLAYER 2  (co-op)", new String[]{"\u2191", "\u2190", "\u2193", "\u2192"}, "ENTER", ",  .  /", "move  /  fire  /  skills"));
        players.setAlignment(Pos.CENTER);

        HBox extra = new HBox(14, keyCap("ESC", 70), text("pause / save / settings", 14, "#c6d0f5"),
                keyCap("F11", 60), text("fullscreen", 14, "#c6d0f5"));
        extra.setAlignment(Pos.CENTER);

        VBox goal = new VBox(4,
                text("Shoot enemies to score points. Reach the score bar to call the boss.", 14, "#ffd479"),
                text("Kill the boss, pick a new skill and go on. Fly into pickups to collect them. Co-op: a dead partner comes back after each boss.", 12, "#98abff"));
        goal.setAlignment(Pos.CENTER);

        VBox page = new VBox(22, players, extra, goal);
        page.setAlignment(Pos.CENTER);
        return page;
    }

    /** The three ships with their real pictures. */
    private Pane shipsPage() {
        HBox row = new HBox(18);
        row.setFillHeight(false);
        row.setAlignment(Pos.CENTER);
        Skin[] shipSkins = {Skin.PLAYER_STANDARD, Skin.PLAYER_LASER, Skin.PLAYER_ARTILLERY};
        String[] extras = {"Unlocked from the start", "Unlock: clear stage 3 once", "Unlock: clear stage 3 with the Laser ship"};
        ShipType[] types = ShipType.values();
        for (int i = 0; i < types.length; i++) {
            Skin skin = shipSkins[i];
            Canvas pic = picture(170, 150, (gc, t) -> {
                gc.translate(85, 75 + Math.sin(t * 2.0) * 3);
                gc.scale(1.6, 1.6);
                skins.draw(gc, skin, Flash.NONE);
            });
            VBox card = card(pic, types[i].displayName, types[i].description, 12);
            card.getChildren().add(text(extras[i], 11, "#ffd479"));
            card.setPrefWidth(270);
            row.getChildren().add(card);
        }
        return row;
    }

    /** Every enemy type with an animated picture and a one-line hint. */
    private Pane enemiesPage() {
        FlowPane flow = new FlowPane(12, 12);
        flow.setAlignment(Pos.CENTER);
        flow.setPrefWrapLength(890);
        // stage 1
        flow.getChildren().add(enemyCard(skinPainter(Skin.ENEMY_SHOOTER, 1.0), "Grunt", "Falls alone or in an S-shaped snake. Shoots later on."));
        flow.getChildren().add(enemyCard(skinPainter(Skin.ENEMY_LASER, 1.0), "Laser ship", "Can't be shot. Red line = beam is coming, get out of the way."));
        flow.getChildren().add(enemyCard(skinPainter(Skin.ENEMY_ELITE, 1.0), "Elite ship", "Strafes and shoots, then rams you. Drops heart, star, shield."));
        // stage 2 + 3
        flow.getChildren().add(enemyCard(spritePainter(EffectType.BAT, 1.6), "Bat elite", "Stage 2/3 elite. Fires fans and splits off diving bat clones."));
        flow.getChildren().add(enemyCard(spritePainter(EffectType.EYEBALL, 1.1), "Eyeball", "Hovers and shoots bursts and rings. Replaces laser ships."));
        flow.getChildren().add(enemyCard(spritePainter(EffectType.GHOST, 1.1), "Ghost", "Fades in and out. Can only be hurt while solid."));
        flow.getChildren().add(enemyCard(spritePainter(EffectType.JELLYFISH, 1.1), "Jellyfish", "Slow rings of bullets, weave through the gaps."));
        flow.getChildren().add(enemyCard(spritePainter(EffectType.FLYING_SKULL_LAVA, 1.1), "Flying skull", "Shakes, then dashes at where you were. Move away!"));
        VBox page = new VBox(6, text("Stage 1: ships    |    Stage 2 + 3: haunted creatures", 12, "#98abff"), flow);
        page.setAlignment(Pos.TOP_CENTER);
        return page;
    }

    /** Pickups and the skill list. */
    private Pane itemsPage() {
        HBox pickups = new HBox(14,
                enemyCard(spritePainter(EffectType.HEART_PICKUP, 1.4), "Heart", "Heals you."),
                enemyCard(spritePainter(EffectType.POWER_STAR, 1.0), "Mana star", "Fills mana for skills."),
                enemyCard(spritePainter(EffectType.ARCANE_ORB, 0.8), "Shield", "More defense (random 10-30)."));
        pickups.setAlignment(Pos.CENTER);

        FlowPane skillsFlow = new FlowPane(8, 8);
        skillsFlow.setAlignment(Pos.CENTER);
        skillsFlow.setPrefWrapLength(860);
        for (Skill skill : Skill.values()) {
            String cost = skill.isPassive() ? "passive" : skill.getManaCost() + " mana";
            VBox box = new VBox(2, text(skill.getDisplayName() + "  (" + cost + ")", 12, "#ffffff"),
                    text(skill.getDescription(), 10, "#98abff"));
            box.setPadding(new Insets(6));
            box.setPrefWidth(205);
            box.setMinHeight(70);
            box.setStyle("-fx-background-color: rgba(28,32,59,0.88); -fx-border-color: #434c80; -fx-border-width: 1;");
            ((Label) box.getChildren().get(1)).setWrapText(true);
            skillsFlow.getChildren().add(box);
        }
        VBox page = new VBox(10, text("PICKUPS", 13, "#ffd479"), pickups,
                text("SKILLS  (after each boss you pick one of three; keys 1 / 2 / 3 cast them)", 13, "#ffd479"), skillsFlow);
        page.setAlignment(Pos.TOP_CENTER);
        return page;
    }

    /** Flow of one stage: kill stuff, fill the bar, beat the boss, repeat. */
    private Pane stagesPage() {
        HBox bosses = new HBox(14,
                bossCard(skinPainter(Skin.ENEMY_BOSS, 1.0), "STAGE 1", "Warlord", "Fans, aimed shots, a sweeping laser"),
                bossCard(spritePainter(EffectType.EYEBALL, 1.7), "STAGE 2", "Watcher", "Bullet rings, spirals, bat summons"),
                bossCard(spritePainter(EffectType.FLYING_SKULL_LAVA, 1.5), "STAGE 3", "Skull King", "Fire rain, spinning cross, dashes"));
        bosses.setAlignment(Pos.CENTER);

        HBox flow = new HBox(10, step("1  FIGHT", "shoot enemies for score"), arrow(),
                step("2  BOSS", "reach the score bar"), arrow(),
                step("3  REWARD", "stronger ship + new skill"), arrow(),
                step("4  NEXT STAGE", "harder, endless loop"));
        flow.setAlignment(Pos.CENTER);

        VBox page = new VBox(18, flow, bosses,
                text("Beat stage 3 to unlock the Laser Interceptor. After stage 3 the stages repeat, but tougher.", 12, "#ffd479"));
        page.setAlignment(Pos.CENTER);
        return page;
    }

    // ---------------------------------------------------------------- helpers

    /** One player's key block: arrows/WASD in a cross, fire bar, skill keys. */
    private VBox keyBlock(String title, String[] dirs, String fire, String skillKeys, String caption) {
        HBox top = new HBox(keyCap(dirs[0], 50));
        top.setAlignment(Pos.CENTER);
        HBox mid = new HBox(4, keyCap(dirs[1], 50), keyCap(dirs[2], 50), keyCap(dirs[3], 50));
        mid.setAlignment(Pos.CENTER);
        VBox cross = new VBox(4, top, mid);
        cross.setAlignment(Pos.CENTER);
        HBox fireRow = new HBox(8, keyCap(fire, 120), text("FIRE", 13, "#ffd479"));
        fireRow.setAlignment(Pos.CENTER);
        HBox skillRow = new HBox(8, keyCap(skillKeys, 120), text("SKILLS", 13, "#ffd479"));
        skillRow.setAlignment(Pos.CENTER);
        VBox box = new VBox(10, text(title, 16, "#ffffff"), cross, fireRow, skillRow, text(caption, 11, "#98abff"));
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(14));
        box.setPrefWidth(390);
        box.setStyle("-fx-background-color: rgba(28,32,59,0.88); -fx-border-color: #434c80; -fx-border-width: 2;");
        return box;
    }

    /** A key cap label. */
    private Label keyCap(String s, double width) {
        Label l = new Label(s);
        l.setMinSize(width, 40);
        l.setAlignment(Pos.CENTER);
        l.setStyle(FONT + "-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #eef2ff;"
                + "-fx-background-color: linear-gradient(#4a5aa8, #2a3470); -fx-border-color: #9ab0ff;"
                + "-fx-border-width: 2; -fx-background-radius: 4; -fx-border-radius: 4;");
        return l;
    }

    /** Plain label in the game's font. */
    private Label text(String s, int size, String color) {
        Label l = new Label(s);
        l.setWrapText(true);
        l.setStyle(FONT + "-fx-font-size: " + size + "px; -fx-text-fill: " + color + ";");
        return l;
    }

    /** Registers an animated canvas. */
    private Canvas picture(double w, double h, BiConsumer<GraphicsContext, Double> painter) {
        Canvas c = new Canvas(w, h);
        c.getGraphicsContext2D().setImageSmoothing(false);
        pictures.add(new Picture(c, painter));
        return c;
    }

    /** Vertical card: picture on top, name, wrapped description. */
    private VBox card(Canvas pic, String name, String desc, int descSize) {
        Label d = text(desc, descSize, "#c6d0f5");
        VBox box = new VBox(6, pic, text(name, 16, "#ffffff"), d);
        box.setAlignment(Pos.TOP_CENTER);
        box.setPadding(new Insets(10));
        box.setStyle("-fx-background-color: rgba(28,32,59,0.88); -fx-border-color: #434c80; -fx-border-width: 2;");
        return box;
    }

    /** Small horizontal card: picture left, text right. */
    private HBox enemyCard(BiConsumer<GraphicsContext, Double> painter, String name, String desc) {
        Canvas pic = picture(84, 84, painter);
        VBox texts = new VBox(3, text(name, 14, "#ffffff"), text(desc, 11, "#c6d0f5"));
        HBox.setHgrow(texts, Priority.ALWAYS);
        texts.setPrefWidth(160);
        HBox box = new HBox(8, pic, texts);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setPadding(new Insets(6));
        box.setPrefWidth(270);
        box.setMinHeight(96);
        box.setStyle("-fx-background-color: rgba(28,32,59,0.88); -fx-border-color: #434c80; -fx-border-width: 2;");
        return box;
    }

    /** Boss card: big picture, stage, name, one line. */
    private VBox bossCard(BiConsumer<GraphicsContext, Double> painter, String stage, String name, String desc) {
        Canvas pic = picture(150, 130, painter);
        VBox box = new VBox(4, text(stage, 11, "#ffd479"), pic, text(name, 16, "#ffffff"), text(desc, 11, "#c6d0f5"));
        box.setAlignment(Pos.TOP_CENTER);
        box.setPadding(new Insets(8));
        box.setPrefWidth(270);
        box.setStyle("-fx-background-color: rgba(28,32,59,0.88); -fx-border-color: #434c80; -fx-border-width: 2;");
        return box;
    }

    /** One box of the stage flow chart. */
    private VBox step(String title, String sub) {
        VBox box = new VBox(2, text(title, 14, "#ffffff"), text(sub, 10, "#98abff"));
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(8));
        box.setPrefWidth(160);
        box.setStyle("-fx-background-color: rgba(40,53,107,0.88); -fx-border-color: #6b82ff; -fx-border-width: 2;");
        return box;
    }

    /** Arrow between two flow boxes. */
    private Label arrow() {
        return text("\u25B6", 18, "#6b82ff");
    }

    /** Paints a ship / enemy picture scaled to fit its canvas (they all face down already). */
    private BiConsumer<GraphicsContext, Double> skinPainter(Skin skin, double scale) {
        return (gc, t) -> {
            double box = Math.min(gc.getCanvas().getWidth(), gc.getCanvas().getHeight()) - 8;
            double fit = box / Math.max(skin.drawWidth, skin.drawHeight);
            gc.translate(gc.getCanvas().getWidth() / 2, gc.getCanvas().getHeight() / 2 + Math.sin(t * 2.0) * 2);
            gc.scale(fit * scale, fit * scale);
            if (!skins.draw(gc, skin, Flash.NONE)) {
                gc.setFill(Color.web("#6b82ff"));
                gc.fillOval(-20, -20, 40, 40);
            }
        };
    }

    /** Paints a looping sprite sheet (critters, pickups). */
    private BiConsumer<GraphicsContext, Double> spritePainter(EffectType type, double scale) {
        return (gc, t) -> {
            double w = gc.getCanvas().getWidth();
            double h = gc.getCanvas().getHeight();
            // the pivot is the body center for these sheets, so (w/2, h/2) puts the body in the middle
            if (!effects.drawLooping(gc, type, t, w / 2, h / 2, scale, scale, 1.0)) {
                gc.setFill(Color.web("#6b82ff"));
                gc.fillOval(w / 2 - 14, h / 2 - 14, 28, 28);
            }
        };
    }
}
