package application;

import java.io.IOException;
import java.net.URL;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import engine.AssetLoader;
import engine.AudioManager;
import engine.Balance;
import engine.EffectSystem;
import engine.GameSession;
import engine.GameSettings;
import engine.InputManager;
import engine.MenuBackdrop;
import engine.PlayerProfile;
import engine.SkinLibrary;
import engine.GameStorage;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import model.GameRecords.GameResult;
import model.GameRecords.LeaderboardEntry;
import model.PlayerShip;
import model.GameRecords.SaveSlot;
import model.ShipType;
import model.Skill;
import ui.GameOverController;
import ui.HudController;
import ui.LeaderboardController;
import ui.LoadSlotsController;
import ui.RulesController;
import ui.MainMenuController;
import ui.PauseController;
import ui.SettingsController;
import ui.ShipSelectController;
import ui.SkillPickController;

/**
 * The glue for the whole app. Loads every FXML screen, owns the canvas + game loop,
 * and switches between menu, ship select, battle, pause and results.
 */
public class AppController implements MainMenuController.MenuActionListener {

    /** Where the app is right now. */
    private enum AppState { MENU, SHIP_SELECT, PLAYING, PAUSED, SKILL_PICK, GAME_OVER }

    /** A loaded FXML screen plus its controller, just so I can pass them around together. */
    private record Screen<T>(Parent root, T controller) {
    }

    // services shared by everything
    private final EffectSystem effects = new EffectSystem();
    private final SkinLibrary skins = new SkinLibrary();
    private final GameSettings settings = GameSettings.load();
    private final PlayerProfile profile = PlayerProfile.load();
    private final GameStorage storage = new GameStorage();
    private final InputManager input = new InputManager();
    private final AudioManager audio = new AudioManager(settings);

    // canvas stuff
    private final Canvas canvas = new Canvas(Balance.WORLD_WIDTH, Balance.WORLD_HEIGHT);
    private final GraphicsContext gc = canvas.getGraphicsContext2D();
    private MenuBackdrop backdrop;

    // the FXML screens (later ones are drawn on top)
    private Screen<MainMenuController> menu;
    private Screen<ShipSelectController> shipSelect;
    private Screen<HudController> hud;
    private Screen<PauseController> pause;
    private Screen<SettingsController> settingsScreen;
    private Screen<LeaderboardController> leaderboardScreen;
    private Screen<LoadSlotsController> loadSlots;
    private Screen<RulesController> rules;
    private Screen<SkillPickController> skillPick;
    private Screen<GameOverController> gameOver;
    private final List<Node> overlays = new ArrayList<>();

    // current state
    private AppState state = AppState.MENU;
    private GameSession session;
    private boolean pendingCoop = false;
    private boolean settingsOpen = false;
    private boolean leaderboardOpen = false;
    private Stage stage;
    private StackPane gameRoot;     // always 960x640, gets scaled to fit the window
    private GameResult lastResult;
    private long lastNanoTime = 0L;

    /** Sets up assets, screens, the scaled game root, key handling, then shows the menu. */
    public AppController(Stage stage) throws IOException {
        gc.setImageSmoothing(false);
        AssetLoader.loadEffectSprites(effects);
        AssetLoader.loadSkins(skins);
        backdrop = new MenuBackdrop(effects);
        backdrop.spawnBlackHoleIfNeeded();

        this.stage = stage;
        loadScreens();

        // Game always runs at 960x640. gameRoot holds the canvas and all overlays at that size,
        // and the whole thing is scaled (with black bars) to whatever the window is.
        gameRoot = new StackPane(canvas);
        for (Node n : overlays) {
            gameRoot.getChildren().add(n);
        }
        gameRoot.setMinSize(Balance.WORLD_WIDTH, Balance.WORLD_HEIGHT);
        gameRoot.setPrefSize(Balance.WORLD_WIDTH, Balance.WORLD_HEIGHT);
        gameRoot.setMaxSize(Balance.WORLD_WIDTH, Balance.WORLD_HEIGHT);

        StackPane window = new StackPane(gameRoot);
        window.setStyle("-fx-background-color: black;");
        Scene scene = new Scene(window, Balance.WORLD_WIDTH, Balance.WORLD_HEIGHT, Color.BLACK);
        scene.widthProperty().addListener((obs, o, v) -> fitToWindow(scene));
        scene.heightProperty().addListener((obs, o, v) -> fitToWindow(scene));

        URL css = getClass().getResource("application.css");
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        }
        input.attach(scene);
        scene.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                onEscapePressed();
            } else if (e.getCode() == KeyCode.F11) {
                settings.setFullscreen(!stage.isFullScreen());
                settings.save();
                applyWindowSettings();
            }
        });

        showMenu();
        startGameLoop();

        stage.setTitle("SpaceFX");
        stage.setScene(scene);
        stage.setResizable(true);
        stage.setMinWidth(640);
        stage.setMinHeight(460);
        stage.setFullScreenExitHint("Press F11 to leave fullscreen");
        stage.setFullScreenExitKeyCombination(KeyCombination.NO_MATCH); // Esc must stay the pause key
        stage.show();
        applyWindowSettings();
    }

    /** Scales the 960x640 area to fit the window, keeps the aspect ratio. */
    private void fitToWindow(Scene scene) {
        double scale = Math.min(scene.getWidth() / Balance.WORLD_WIDTH, scene.getHeight() / Balance.WORLD_HEIGHT);
        if (scale > 0) {
            gameRoot.setScaleX(scale);
            gameRoot.setScaleY(scale);
        }
    }

    /** Applies the saved fullscreen setting. */
    private void applyWindowSettings() {
        stage.setFullScreen(settings.isFullscreen());
    }

    // -------------------------------------------------------------- loading

    /** Loads one FXML from /ui and returns it with its controller. */
    private <T> Screen<T> load(String fxmlName) throws IOException {
        URL url = getClass().getResource("/ui/" + fxmlName);
        if (url == null) {
            throw new IllegalStateException("Cannot find /ui/" + fxmlName);
        }
        FXMLLoader loader = new FXMLLoader(url);
        Parent root = loader.load();
        overlays.add(root);
        return new Screen<>(root, loader.getController());
    }

    /** Loads every screen once at startup and wires up the callbacks. */
    private void loadScreens() throws IOException {
        // order matters, later screens sit on top of earlier ones
        hud = load("hud_overlay.fxml");

        menu = load("main_menu.fxml");
        menu.controller().setActionListener(this);

        shipSelect = load("ship_select.fxml");
        shipSelect.controller().setCallbacks(this::startSelectedShip, this::showMenu);

        leaderboardScreen = load("leaderboard_view.fxml");
        leaderboardScreen.controller().setOnClose(this::closeLeaderboard);

        loadSlots = load("load_slots.fxml");
        loadSlots.controller().setListener(new LoadSlotsController.Listener() {
            @Override
            public void onSlotChosen(int slotIndex) {
                SaveSlot save = storage.readSave(slotIndex);
                setShown(loadSlots.root(), false);
                if (save != null) {
                    startGame(save.shipType, null, false, save);
                }
            }

            @Override
            public void onBack() {
                setShown(loadSlots.root(), false);
            }
        });

        rules = load("rules_view.fxml");
        rules.controller().init(effects, skins, () -> setShown(rules.root(), false));

        pause = load("pause_overlay.fxml");
        pause.controller().setListener(new PauseListener());

        skillPick = load("skill_pick_overlay.fxml");

        gameOver = load("game_over_overlay.fxml");
        gameOver.controller().setListener(new GameOverListener());

        settingsScreen = load("settings_dialog.fxml");
    }

    // ---------------------------------------------------------- game loop

    /** 60 fps-ish loop. dt is capped so a lag spike doesn't teleport everything. */
    private void startGameLoop() {
        new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (lastNanoTime == 0L) {
                    lastNanoTime = now;
                    return;
                }
                double dt = Math.min(0.05, (now - lastNanoTime) / 1_000_000_000.0);
                lastNanoTime = now;
                updateFrame(dt);
                renderFrame();
                input.endFrame();
            }
        }.start();
    }

    /** Update step: battle if we're in one, otherwise just the menu background. */
    private void updateFrame(double dt) {
        updateMusic(dt);
        boolean inBattle = state == AppState.PLAYING || state == AppState.SKILL_PICK || state == AppState.GAME_OVER;
        if (inBattle && session != null) {
            session.update(dt);
            hud.controller().update(session, dt);
        } else if (state != AppState.PAUSED) {
            backdrop.update(dt);
        }
    }

    /** Picks the music for whatever is on screen and runs the fades. Called every frame. */
    private void updateMusic(double dt) {
        if (session == null || state == AppState.MENU || state == AppState.SHIP_SELECT) {
            audio.playMusic(AudioManager.Track.MENU);
        } else {
            audio.playMusic(session.wantedMusic());
        }
        audio.setDucked(state == AppState.PAUSED);
        audio.update(dt);
    }

    /** Draws the battle, or the menu backdrop when there's no session. */
    private void renderFrame() {
        if (session != null && state != AppState.MENU && state != AppState.SHIP_SELECT) {
            session.render(gc);
        } else {
            backdrop.render(gc);
        }
    }

    // ------------------------------------------------------ screen helpers

    /** Shows only the given overlays and hides all the others. */
    private void show(Node... visible) {
        for (Node n : overlays) {
            boolean show = false;
            for (Node v : visible) {
                show |= (n == v);
            }
            n.setVisible(show);
            n.setManaged(show);
        }
    }

    /** Show/hide one node (managed too, so it doesn't take up layout space). */
    private void setShown(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }

    /** Back to the main menu, throws away the current session. */
    private void showMenu() {
        session = null;
        state = AppState.MENU;
        settingsOpen = false;
        leaderboardOpen = false;
        effects.clear();
        backdrop.spawnBlackHoleIfNeeded();
        menu.controller().setHasSaveData(storage.hasAnySave());
        show(menu.root());
    }

    /** Opens ship select (coop = 2 players). */
    private void openShipSelect(boolean coop) {
        pendingCoop = coop;
        shipSelect.controller().setCoop(coop);
        shipSelect.controller().setUnlockStates(profile.isLaserUnlocked(), profile.isArtilleryUnlocked());
        state = AppState.SHIP_SELECT;
        show(shipSelect.root());
    }

    /** Ship select -> start the game with the chosen ship. */
    private void startSelectedShip(ShipType type, ShipType partner) {
        startGame(type, partner, pendingCoop, null);
    }

    /** Creates a fresh session (or loads a save) and switches to the HUD. */
    private void startGame(ShipType type, ShipType partner, boolean coop, SaveSlot save) {
        input.clear();
        session = new GameSession(effects, skins, settings, audio, input, profile, type, partner, coop, save, new SessionListener(coop, type));
        hud.controller().reset(session.getScore());
        state = AppState.PLAYING;
        show(hud.root());
        canvas.getParent().requestFocus();
    }

    // ----------------------------------------------------- MenuActionListener

    @Override
    public void onContinueGame() {
        // let the player pick the slot (empty slots are greyed out)
        loadSlots.controller().open(slotSummaries());
        setShown(loadSlots.root(), true);
    }

    @Override
    public void onOpenRules() {
        rules.controller().open();
        setShown(rules.root(), true);
    }

    /** One summary per slot, null for empty slots. */
    private String[] slotSummaries() {
        String[] texts = new String[GameStorage.SLOT_COUNT];
        for (int i = 0; i < texts.length; i++) {
            SaveSlot slot = storage.readSave(i);
            texts[i] = slot == null ? null : slot.summary();
        }
        return texts;
    }

    @Override
    public void onStartSinglePlayer() {
        openShipSelect(false);
    }

    @Override
    public void onStartLocalMultiplayer() {
        openShipSelect(true);
    }

    @Override
    public void onOpenSettings() {
        openSettings(this::closeSettings);
    }

    @Override
    public void onOpenLeaderboard() {
        leaderboardScreen.controller().show(storage.loadLeaderboard());
        leaderboardOpen = true;
        setShown(leaderboardScreen.root(), true);
    }

    @Override
    public void onExitGame() {
        Platform.exit();
    }

    /** Hides the leaderboard. */
    private void closeLeaderboard() {
        leaderboardOpen = false;
        setShown(leaderboardScreen.root(), false);
    }

    /** Hides settings and re-applies window options. */
    private void closeSettings() {
        setShown(settingsScreen.root(), false);
        applyWindowSettings();
    }

    /** Shows the settings dialog; afterClose runs when it gets closed. */
    private void openSettings(Runnable afterClose) {
        settingsOpen = true;
        settingsScreen.controller().bind(settings, () -> {
            settingsOpen = false;
            afterClose.run();
        });
        setShown(settingsScreen.root(), true);
    }

    // ----------------------------------------------------------- pause menu

    /** Esc toggles pause, but only while playing. */
    private void onEscapePressed() {
        if (settingsOpen || leaderboardOpen) {
            return;
        }
        if (state == AppState.PLAYING) {
            openPause();
        } else if (state == AppState.PAUSED) {
            resumeFromPause();
        }
    }

    /** Pauses and opens the pause menu (saving only works in single player combat). */
    private void openPause() {
        state = AppState.PAUSED;
        String hint = session.isCoop()
                ? "Saving is only available in single player."
                : "Saving is not available during a boss fight.";
        pause.controller().open(session.canSave(), slotTexts(), hint);
        setShown(pause.root(), true);
    }

    /** Closes the pause menu and goes back to the game. */
    private void resumeFromPause() {
        setShown(pause.root(), false);
        input.clear();
        state = AppState.PLAYING;
    }

    /** Text for the three save slot buttons. */
    private String[] slotTexts() {
        String[] texts = new String[GameStorage.SLOT_COUNT];
        for (int i = 0; i < texts.length; i++) {
            SaveSlot slot = storage.readSave(i);
            texts[i] = slot == null ? "EMPTY" : slot.summary();
        }
        return texts;
    }

    /** Reacts to the pause menu buttons. */
    private final class PauseListener implements PauseController.Listener {
        @Override
        public void onResume() {
            resumeFromPause();
        }

        @Override
        public void onSaveToSlot(int slotIndex) {
            SaveSlot data = session.createSave();
            if (data == null) {
                pause.controller().showMessage("Cannot save right now.");
            } else {
                storage.writeSave(slotIndex, data);
                pause.controller().open(true, slotTexts(), "");
                pause.controller().showMessage("Saved to slot " + (slotIndex + 1) + ".");
            }
            pause.controller().showMainPanel();
        }

        @Override
        public void onOpenSettings() {
            openSettings(AppController.this::closeSettings);
        }

        @Override
        public void onQuitToMenu() {
            showMenu();
        }

        @Override
        public void onExitApp() {
            Platform.exit();
        }
    }

    // --------------------------------------------------- session callbacks

    /** Gets events from the game session (damage, skill pick, game over) and updates the UI. */
    private final class SessionListener implements GameSession.Listener {
        private final boolean coop;
        private final ShipType type;

        /** Remembers if it's coop and which ship we picked. */
        SessionListener(boolean coop, ShipType type) {
            this.coop = coop;
            this.type = type;
        }

        @Override
        public void onPlayerDamaged(PlayerShip player) {
            if (player.getPlayerIndex() == 0) {
                hud.controller().playPlayerHit();
            } else {
                hud.controller().playP2Hit();
            }
        }

        @Override
        public void onBossDamaged() {
            hud.controller().playBossHit();
        }

        @Override
        public void onSkillPickRequested(PlayerShip player, List<Skill> offers) {
            state = AppState.SKILL_PICK;
            skillPick.controller().show(player, offers, coop, (chosen, replaceSlot) -> {
                setShown(skillPick.root(), false);
                state = AppState.PLAYING;
                session.chooseSkill(chosen, replaceSlot); // might open the next player's pick right away
            });
            setShown(skillPick.root(), true);
        }

        @Override
        public void onGameOver(GameResult result) {
            lastResult = result;
            List<LeaderboardEntry> entries = storage.loadLeaderboard();
            boolean newHigh = result.score() > 0 && (entries.isEmpty() || result.score() > entries.get(0).score());
            gameOver.controller().show(result, newHigh);
            state = AppState.GAME_OVER;
            show(gameOver.root());
        }
    }

    // -------------------------------------------------------- result screen

    /** Reacts to the retry / main menu buttons on the result screen. */
    private final class GameOverListener implements GameOverController.Listener {
        @Override
        public void onRetry(String pilotName) {
            recordScore(pilotName);
            startGame(lastResult.shipType(), lastResult.partnerShip(), lastResult.coop(), null);
        }

        @Override
        public void onMainMenu(String pilotName) {
            recordScore(pilotName);
            showMenu();
        }
    }

    /** Adds the finished run to the leaderboard (skips score 0). */
    private void recordScore(String pilotName) {
        if (lastResult != null && lastResult.score() > 0) {
            storage.addLeaderboardEntry(new LeaderboardEntry(pilotName, lastResult.score(), lastResult.level(),
                    lastResult.shipType().displayName + (lastResult.partnerShip() != null ? " + " + lastResult.partnerShip().displayName : ""), LocalDate.now().toString()));
        }
    }
}
