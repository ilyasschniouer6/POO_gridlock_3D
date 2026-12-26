package ma.estk.gridlock3d.app;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.component.SpringGridLayout;
import ma.estk.gridlock3d.Main;
import ma.estk.gridlock3d.model.World;
import ma.estk.gridlock3d.scene.BasicLights;
import ma.estk.gridlock3d.scene.BoardNode;
import ma.estk.gridlock3d.scene.GardenTheme;
import ma.estk.gridlock3d.scene.ModelCatalog;
import ma.estk.gridlock3d.scene.Quality;
import ma.estk.gridlock3d.scene.Sky;
import ma.estk.gridlock3d.ui.MenuPanel;
import ma.estk.gridlock3d.ui.UiStyles;

import java.sql.SQLException;
import java.util.Objects;

/**
 * Écran de choix du monde (T6.2, T6.3) :
 * Jardin (niveaux 1–10) et Petite ville (niveaux 11–20, débloqué après le niveau 10).
 * Couche {@code app} : interroge {@code ProgressDao}, aucune règle dupliquée.
 */
public class WorldSelectState extends BaseAppState {

    private final Main main;
    private final Node bgRoot = new Node("WorldSelectBg");

    private ModelCatalog catalog;
    private GardenTheme theme;
    private Sky sky;
    private BasicLights lights;
    private Container panel;

    /**
     * Crée l'écran de sélection de monde.
     *
     * @param main instance principale de Gridlock 3D
     */
    public WorldSelectState(Main main) {
        this.main = Objects.requireNonNull(main, "main");
    }

    @Override
    protected void initialize(Application app) {
        this.catalog = new ModelCatalog(app.getAssetManager());
        this.theme = new GardenTheme(catalog);
        this.theme.apply(bgRoot, app.getAssetManager(), app.getViewPort(), 2L, Quality.LOW);

        this.sky = new Sky();
        this.sky.attach(bgRoot, app.getAssetManager(), app.getViewPort(), false, theme.horizonColor());

        this.lights = new BasicLights();
        this.lights.attach(bgRoot, theme.sunColor());

        bgRoot.attachChild(new BoardNode(app.getAssetManager()));
        main.getCamera().setLocation(new Vector3f(-16f, 14f, 18f));
        main.getCamera().lookAt(Vector3f.ZERO, Vector3f.UNIT_Y);

        int totalStars = 0;
        boolean townUnlocked = false;
        try {
            totalStars = main.getProgressDao().getTotalStars();
            townUnlocked = main.getProgressDao().isWorldUnlocked(World.TOWN);
        } catch (SQLException ignored) {
            // Repli sûr si la base n'est pas encore initialisée
        }

        this.panel = MenuPanel.createCard(26, 40, MenuPanel.CARD_BG);
        panel.addChild(MenuPanel.createTitle("CHOIX DU MONDE", 28f));
        panel.addChild(MenuPanel.createSubtitle(
                "Étoiles totales : " + totalStars + " / 60", 15f, UiStyles.TEXT_GOLD));

        Container worldsRow = new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.None, FillMode.None));
        worldsRow.setInsets(new Insets3f(12, 8, 12, 8));

        Container gardenCard = MenuPanel.createCard(18, 26, MenuPanel.PANEL_BG);
        gardenCard.addChild(MenuPanel.createTitle(World.GARDEN.getDisplayName(), 20f));
        gardenCard.addChild(MenuPanel.createSubtitle("Niveaux 1 à 10", 14f, UiStyles.TEXT_SECONDARY));
        gardenCard.addChild(MenuPanel.createButton("Ouvrir", MenuPanel.ACCENT_GREEN, 16f, () -> {
            main.getSoundManager().playClick();
            main.switchScreenWithFade(new LevelSelectState(main, World.GARDEN));
        }));
        worldsRow.addChild(gardenCard);

        Container townCard = MenuPanel.createCard(18, 26, MenuPanel.PANEL_BG);
        townCard.addChild(MenuPanel.createTitle(World.TOWN.getDisplayName(), 20f));
        townCard.addChild(MenuPanel.createSubtitle(
                townUnlocked ? "Niveaux 11 à 20" : "Verrouillé (finir niveau 10)",
                14f, townUnlocked ? UiStyles.TEXT_SECONDARY : UiStyles.ACCENT_AMBER));

        final boolean canOpenTown = townUnlocked;
        townCard.addChild(MenuPanel.createButton(
                canOpenTown ? "Ouvrir" : "Verrouillé",
                canOpenTown ? MenuPanel.ACCENT_BLUE : MenuPanel.NEUTRAL_BTN,
                16f,
                () -> {
                    if (canOpenTown) {
                        main.getSoundManager().playClick();
                        main.switchScreenWithFade(new LevelSelectState(main, World.TOWN));
                    } else {
                        main.getSoundManager().playBump();
                    }
                }));
        worldsRow.addChild(townCard);

        panel.addChild(worldsRow);

        panel.addChild(MenuPanel.createButton("Retour au menu", MenuPanel.NEUTRAL_BTN, 15f, () -> {
            main.getSoundManager().playClick();
            main.switchScreenWithFade(new MenuState(main));
        }));

        MenuPanel.centerOnScreen(panel, app.getCamera().getWidth(), app.getCamera().getHeight());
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
        if (lights != null) lights.cleanup(bgRoot);
        if (sky != null) sky.cleanup(bgRoot);
        if (theme != null) theme.cleanup(bgRoot);
        if (catalog != null) catalog.clear();
        bgRoot.detachAllChildren();
    }
}
