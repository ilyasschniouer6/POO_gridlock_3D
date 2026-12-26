package ma.estk.gridlock3d.app;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.DefaultRangedValueModel;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.Slider;
import com.simsilica.lemur.component.QuadBackgroundComponent;
import com.simsilica.lemur.component.SpringGridLayout;
import com.simsilica.lemur.core.VersionedReference;
import ma.estk.gridlock3d.Main;
import ma.estk.gridlock3d.db.SettingsDao;
import ma.estk.gridlock3d.scene.BasicLights;
import ma.estk.gridlock3d.scene.BoardNode;
import ma.estk.gridlock3d.scene.GardenTheme;
import ma.estk.gridlock3d.scene.ModelCatalog;
import ma.estk.gridlock3d.scene.Quality;
import ma.estk.gridlock3d.ui.MenuPanel;
import ma.estk.gridlock3d.util.Constants;

import java.sql.SQLException;

/**
 * Écran Paramètres : volumes musique/effets, ombres, anti-aliasing, mode de touches,
 * et réinitialisation de la progression SQLite (T6.4, T7.7).
 */
public class SettingsState extends BaseAppState {

    private final Main main;
    private final Node bgRoot = new Node("SettingsBg");
    private ModelCatalog catalog;
    private GardenTheme theme;
    private BasicLights lights;

    private Container panel;
    private Slider musicSlider;
    private Slider sfxSlider;
    private VersionedReference<Double> musicRef;
    private VersionedReference<Double> sfxRef;

    private Label musicValueLabel;
    private Label sfxValueLabel;
    private Button shadowsBtn;
    private Button aaBtn;
    private Button keyModeBtn;
    private Button resetBtn;
    private Label feedbackLabel;

    private boolean shadowsEnabled = true;
    private boolean aaEnabled = true;
    private String keyMode = Constants.KEY_MODE_CAMERA;
    private boolean confirmReset = false;

    public SettingsState(Main main) {
        this.main = main;
    }

    @Override
    protected void initialize(Application app) {
        this.catalog = new ModelCatalog(app.getAssetManager());
        this.theme = new GardenTheme(catalog);
        this.theme.apply(bgRoot, app.getAssetManager(), app.getViewPort(), 1L, Quality.LOW);
        this.lights = new BasicLights();
        this.lights.attach(bgRoot, theme.sunColor());
        bgRoot.attachChild(new BoardNode(app.getAssetManager()));
        main.getCamera().setLocation(new Vector3f(-16f, 14f, 18f));
        main.getCamera().lookAt(Vector3f.ZERO, Vector3f.UNIT_Y);

        SettingsDao dao = main.getSettingsDao();
        float musicVol = 0.65f;
        float sfxVol = 0.85f;
        try {
            musicVol = dao.getMusicVolume();
            sfxVol = dao.getSfxVolume();
            shadowsEnabled = dao.isShadowsEnabled();
            aaEnabled = dao.isAntiAliasingEnabled();
            keyMode = dao.getKeyMode();
        } catch (SQLException ignored) {
        }

        panel = MenuPanel.createCard(24, 36, MenuPanel.CARD_BG);
        panel.addChild(MenuPanel.createTitle("PARAMETRES", 28f));

        // Musique
        musicValueLabel = MenuPanel.createSubtitle(
                "Volume musique : " + Math.round(musicVol * 100) + "%", 15f, ColorRGBA.White);
        panel.addChild(musicValueLabel);
        musicSlider = new Slider(new DefaultRangedValueModel(0.0, 1.0, musicVol), Axis.X);
        musicSlider.setPreferredSize(new Vector3f(300f, 22f, 1f));
        musicRef = musicSlider.getModel().createReference();
        panel.addChild(musicSlider);

        // Effets
        sfxValueLabel = MenuPanel.createSubtitle(
                "Volume effets (SFX) : " + Math.round(sfxVol * 100) + "%", 15f, ColorRGBA.White);
        panel.addChild(sfxValueLabel);
        sfxSlider = new Slider(new DefaultRangedValueModel(0.0, 1.0, sfxVol), Axis.X);
        sfxSlider.setPreferredSize(new Vector3f(300f, 22f, 1f));
        sfxRef = sfxSlider.getModel().createReference();
        panel.addChild(sfxSlider);

        // Qualité graphique
        shadowsBtn = MenuPanel.createButton("", MenuPanel.ACCENT_BLUE, 15f, this::toggleShadows);
        aaBtn = MenuPanel.createButton("", MenuPanel.ACCENT_BLUE, 15f, this::toggleAA);
        keyModeBtn = MenuPanel.createButton("", MenuPanel.ACCENT_AMBER, 15f, this::toggleKeyMode);

        panel.addChild(shadowsBtn);
        panel.addChild(aaBtn);
        panel.addChild(keyModeBtn);

        resetBtn = MenuPanel.createButton("Effacer la progression", MenuPanel.ACCENT_RED, 15f, this::handleResetProgress);
        panel.addChild(resetBtn);

        feedbackLabel = MenuPanel.createSubtitle("", 13f, new ColorRGBA(0.65f, 0.96f, 0.72f, 1f));
        panel.addChild(feedbackLabel);

        Container footer = new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.None, FillMode.None));
        footer.setInsets(new Insets3f(10, 4, 4, 4));
        footer.addChild(MenuPanel.createButton("Retour au menu", MenuPanel.NEUTRAL_BTN, 16f, () -> {
            main.getSoundManager().playClick();
            main.switchScreen(new MenuState(main));
        }));
        panel.addChild(footer);

        refreshButtons();
        MenuPanel.centerOnScreen(panel, app.getCamera().getWidth(), app.getCamera().getHeight());
    }

    private void toggleShadows() {
        main.getSoundManager().playClick();
        shadowsEnabled = !shadowsEnabled;
        try {
            main.getSettingsDao().setShadowsEnabled(shadowsEnabled);
        } catch (SQLException ignored) {
        }
        main.getLighting().setQuality(shadowsEnabled, aaEnabled);
        refreshButtons();
    }

    private void toggleAA() {
        main.getSoundManager().playClick();
        aaEnabled = !aaEnabled;
        try {
            main.getSettingsDao().setAntiAliasingEnabled(aaEnabled);
        } catch (SQLException ignored) {
        }
        main.getLighting().setQuality(shadowsEnabled, aaEnabled);
        refreshButtons();
    }

    private void toggleKeyMode() {
        main.getSoundManager().playClick();
        keyMode = Constants.KEY_MODE_CAMERA.equals(keyMode)
                ? Constants.KEY_MODE_VEHICLE_AXIS
                : Constants.KEY_MODE_CAMERA;
        try {
            main.getSettingsDao().setKeyMode(keyMode);
        } catch (SQLException ignored) {
        }
        refreshButtons();
    }

    private void handleResetProgress() {
        main.getSoundManager().playClick();
        if (!confirmReset) {
            confirmReset = true;
            resetBtn.setText("Confirmer l'effacement ?");
            feedbackLabel.setText("Cliquez a nouveau pour confirmer.");
            feedbackLabel.setColor(new ColorRGBA(1.0f, 0.65f, 0.35f, 1f));
            return;
        }
        try {
            main.getProgressDao().resetAll();
            confirmReset = false;
            resetBtn.setText("Effacer la progression");
            feedbackLabel.setText("Progression SQLite effacee.");
            feedbackLabel.setColor(new ColorRGBA(0.55f, 0.95f, 0.65f, 1f));
        } catch (SQLException e) {
            feedbackLabel.setText("Erreur : " + e.getMessage());
        }
    }

    private void refreshButtons() {
        shadowsBtn.setText("Ombres 3D : " + (shadowsEnabled ? "Activees" : "Desactivees"));
        shadowsBtn.setBackground(new QuadBackgroundComponent(
                shadowsEnabled ? MenuPanel.ACCENT_GREEN : MenuPanel.NEUTRAL_BTN));

        aaBtn.setText("Anti-aliasing (FXAA) : " + (aaEnabled ? "Active" : "Desactive"));
        aaBtn.setBackground(new QuadBackgroundComponent(
                aaEnabled ? MenuPanel.ACCENT_GREEN : MenuPanel.NEUTRAL_BTN));

        String modeLabel = Constants.KEY_MODE_CAMERA.equals(keyMode)
                ? "Selon l'angle camera"
                : "Haut avance / Bas recule";
        keyModeBtn.setText("Mode fleches : " + modeLabel);
    }

    @Override
    public void update(float tpf) {
        if (musicRef.update()) {
            float val = (float) musicSlider.getModel().getValue();
            musicValueLabel.setText("Volume musique : " + Math.round(val * 100) + "%");
            main.getSoundManager().setMusicVolume(val);
            try {
                main.getSettingsDao().setMusicVolume(val);
            } catch (SQLException ignored) {
            }
        }
        if (sfxRef.update()) {
            float val = (float) sfxSlider.getModel().getValue();
            sfxValueLabel.setText("Volume effets (SFX) : " + Math.round(val * 100) + "%");
            main.getSoundManager().setSfxVolume(val);
            try {
                main.getSettingsDao().setSfxVolume(val);
            } catch (SQLException ignored) {
            }
        }
    }

    @Override
    protected void onEnable() {
        main.getRootNode().attachChild(bgRoot);
        main.getGuiNode().attachChild(panel);
    }

    @Override
    protected void onDisable() {
        main.getRootNode().detachChild(bgRoot);
        main.getGuiNode().detachChild(panel);
    }

    @Override
    protected void cleanup(Application app) {
        if (lights != null) lights.cleanup(bgRoot);
        if (theme != null) theme.cleanup(bgRoot);
        if (catalog != null) catalog.clear();
        bgRoot.detachAllChildren();
    }
}
