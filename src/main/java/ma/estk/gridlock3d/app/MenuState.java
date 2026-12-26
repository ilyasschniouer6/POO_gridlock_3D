package ma.estk.gridlock3d.app;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.component.IconComponent;
import ma.estk.gridlock3d.Main;
import ma.estk.gridlock3d.scene.BasicLights;
import ma.estk.gridlock3d.scene.BoardNode;
import ma.estk.gridlock3d.scene.GardenTheme;
import ma.estk.gridlock3d.scene.ModelCatalog;
import ma.estk.gridlock3d.scene.Quality;
import ma.estk.gridlock3d.scene.Sky;
import ma.estk.gridlock3d.ui.MenuPanel;
import ma.estk.gridlock3d.ui.UiStyles;
import ma.estk.gridlock3d.util.Constants;

import java.util.Objects;

/**
 * Menu principal (T6.1) : boutons Jouer, Éditeur, Paramètres et Quitter
 * affichés devant un fond 3D animé (caméra orbitant autour du parking Jardin).
 * Couche {@code app} : aucune règle de jeu.
 */
public class MenuState extends BaseAppState {

    private static final String LOGO_PATH = Constants.UI_DIR + "logo.png";
    private static final float ORBIT_RADIUS = 24f;
    private static final float ORBIT_HEIGHT = 12f;
    private static final float ORBIT_SPEED_RAD = 0.14f;

    private final Main main;
    private final Node bgRoot = new Node("MenuBgRoot");

    private ModelCatalog catalog;
    private GardenTheme theme;
    private Sky sky;
    private BasicLights lights;
    private Container panel;
    private float orbitAngle = 0.6f;

    /**
     * Crée le menu principal rattaché à l'application.
     *
     * @param main instance principale de Gridlock 3D
     */
    public MenuState(Main main) {
        this.main = Objects.requireNonNull(main, "main");
    }

    @Override
    protected void initialize(Application app) {
        this.catalog = new ModelCatalog(app.getAssetManager());
        this.theme = new GardenTheme(catalog);
        this.theme.apply(bgRoot, app.getAssetManager(), app.getViewPort(), 1L, Quality.MEDIUM);

        this.sky = new Sky();
        this.sky.attach(bgRoot, app.getAssetManager(), app.getViewPort(), false, theme.horizonColor());

        this.lights = new BasicLights();
        this.lights.attach(bgRoot, theme.sunColor());

        bgRoot.attachChild(new BoardNode(app.getAssetManager()));
        updateCamera();

        buildUi(app);
    }

    private void buildUi(Application app) {
        this.panel = MenuPanel.createCard(26, 44, MenuPanel.CARD_BG);

        try {
            app.getAssetManager().loadTexture(LOGO_PATH);
            Label logo = new Label("");
            IconComponent icon = new IconComponent(LOGO_PATH, 1f, 0, 0, 0.01f, false);
            icon.setIconSize(new Vector2f(320f, 92f));
            logo.setIcon(icon);
            panel.addChild(logo);
        } catch (Exception ignored) {
            panel.addChild(MenuPanel.createTitle(Constants.WINDOW_TITLE.toUpperCase(), 34f));
        }

        panel.addChild(MenuPanel.createSubtitle("Jeu de puzzle 3D — ESTK", 14f, UiStyles.TEXT_SECONDARY));

        panel.addChild(MenuPanel.createButton("Jouer", MenuPanel.ACCENT_GREEN, 18f, () -> {
            main.getSoundManager().playClick();
            main.switchScreenWithFade(new WorldSelectState(main));
        }));

        panel.addChild(MenuPanel.createButton("Éditeur de niveaux", MenuPanel.ACCENT_BLUE, 16f, () -> {
            main.getSoundManager().playClick();
            main.switchScreenWithFade(new EditorState(main));
        }));

        panel.addChild(MenuPanel.createButton("Paramètres", MenuPanel.ACCENT_AMBER, 16f, () -> {
            main.getSoundManager().playClick();
            main.switchScreenWithFade(new SettingsState(main));
        }));

        panel.addChild(MenuPanel.createButton("Quitter", MenuPanel.ACCENT_RED, 16f, () -> {
            main.getSoundManager().playClick();
            main.stop();
        }));

        MenuPanel.centerOnScreen(panel, app.getCamera().getWidth(), app.getCamera().getHeight());
    }

    @Override
    public void update(float tpf) {
        orbitAngle += ORBIT_SPEED_RAD * tpf;
        updateCamera();
    }

    private void updateCamera() {
        float x = FastMath.cos(orbitAngle) * ORBIT_RADIUS;
        float z = FastMath.sin(orbitAngle) * ORBIT_RADIUS;
        main.getCamera().setLocation(new Vector3f(x, ORBIT_HEIGHT, z));
        main.getCamera().lookAt(Vector3f.ZERO, Vector3f.UNIT_Y);
    }

    @Override
    protected void onEnable() {
        main.getSoundManager().playMenuMusic();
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
        if (lights != null) {
            lights.cleanup(bgRoot);
        }
        if (sky != null) {
            sky.cleanup(bgRoot);
        }
        if (theme != null) {
            theme.cleanup(bgRoot);
        }
        if (catalog != null) {
            catalog.clear();
        }
        bgRoot.detachAllChildren();
    }
}
