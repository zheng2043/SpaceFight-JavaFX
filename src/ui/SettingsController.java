package ui;

import engine.GameSettings;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;

/** Controls settings_dialog.fxml. Changes apply live and are written to disk on close. */
public class SettingsController {

    @FXML private Slider masterSlider;
    @FXML private Slider bgmSlider;
    @FXML private Slider sfxSlider;
    @FXML private Slider particleSlider;
    @FXML private Label masterValue;
    @FXML private Label bgmValue;
    @FXML private Label sfxValue;
    @FXML private Label particleValue;
    @FXML private CheckBox muteCheck;
    @FXML private CheckBox shakeCheck;
    @FXML private CheckBox fullscreenCheck;

    private GameSettings settings;
    private Runnable onClose;

    /** Hooks up the slider/checkbox listeners once when the FXML loads. */
    @FXML
    public void initialize() {
        masterSlider.valueProperty().addListener((obs, o, v) -> {
            masterValue.setText(String.valueOf(v.intValue()));
            if (settings != null) {
                settings.setMasterVolume(v.doubleValue() / 100);
            }
        });
        bgmSlider.valueProperty().addListener((obs, o, v) -> {
            bgmValue.setText(String.valueOf(v.intValue()));
            if (settings != null) {
                settings.setBgmVolume(v.doubleValue() / 100);
            }
        });
        sfxSlider.valueProperty().addListener((obs, o, v) -> {
            sfxValue.setText(String.valueOf(v.intValue()));
            if (settings != null) {
                settings.setSfxVolume(v.doubleValue() / 100);
            }
        });
        particleSlider.valueProperty().addListener((obs, o, v) -> {
            particleValue.setText(String.valueOf(v.intValue()));
            if (settings != null) {
                settings.setParticleIntensity(v.doubleValue() / 100);
            }
        });
        muteCheck.selectedProperty().addListener((obs, o, v) -> {
            if (settings != null) {
                settings.setMuted(v);
            }
        });
        shakeCheck.selectedProperty().addListener((obs, o, v) -> {
            if (settings != null) {
                settings.setScreenShakeEnabled(v);
            }
        });
        fullscreenCheck.selectedProperty().addListener((obs, o, v) -> {
            if (settings != null) {
                settings.setFullscreen(v);
            }
        });
    }

    /** Connects the dialog to the settings it edits and shows the current values. */
    public void bind(GameSettings settings, Runnable onClose) {
        this.settings = null; // pause the live listeners while loading values
        this.onClose = onClose;
        masterSlider.setValue(settings.getMasterVolume() * 100);
        bgmSlider.setValue(settings.getBgmVolume() * 100);
        sfxSlider.setValue(settings.getSfxVolume() * 100);
        particleSlider.setValue(settings.getParticleIntensity() * 100);
        muteCheck.setSelected(settings.isMuted());
        shakeCheck.setSelected(settings.isScreenShakeEnabled());
        fullscreenCheck.setSelected(settings.isFullscreen());
        this.settings = settings;
    }

    /** Saves to disk and closes. */
    @FXML
    private void onClose() {
        settings.save();
        onClose.run();
    }
}
