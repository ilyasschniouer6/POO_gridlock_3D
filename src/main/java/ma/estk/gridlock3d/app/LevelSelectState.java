package ma.estk.gridlock3d.app;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.component.IconComponent;
import com.simsilica.lemur.component.SpringGridLayout;
import ma.estk.gridlock3d.Main;
import ma.estk.gridlock3d.model.Level;
import ma.estk.gridlock3d.model.World;
import ma.estk.gridlock3d.scene.BasicLights;
import ma.estk.gridlock3d.scene.BoardNode;
import ma.estk.gridlock3d.scene.GardenTheme;
import ma.estk.gridlock3d.scene.ModelCatalog;
import ma.estk.gridlock3d.scene.Quality;
import ma.estk.gridlock3d.scene.Sky;
import ma.estk.gridlock3d.scene.Theme;
import ma.estk.gridlock3d.scene.TownTheme;
import ma.estk.gridlock3d.ui.MenuPanel;
import ma.estk.gridlock3d.ui.UiStyles;
import ma.estk.gridlock3d.util.Constants;

import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

/**
 * Grille de sélection des niveaux d'un monde (T6.2, T6.3) :
 * affiche les étoiles obtenues et un cadenas sur les niveaux verrouillés
 * (déblocage géré par {@code ProgressDao}).
 * Couche {@code app} : aucune règle de jeu dupliquée.
 */
public class LevelSelectState extends BaseAppState {

    private static final String LOCK_ICON_PATH = Constants.UI_DIR + "lock.png";
    private static final int COLUMNS = 5;

    private final Main main;
    private final World world;
    private final Node bgRoot = new Node("LevelSelectBg");

    private ModelCatalog catalog;
    private Theme theme;
    private Sky sky;
    private BasicLights lights;
    private Container panel;

    /**
     * Crée la grille de sélection des niveaux pour un monde donné.
     *
     * @param main  instance principale de Gridlock 3D
     * @param world monde affiché ({@link World#GARDEN} ou {@link World#TOWN})
     */
    public LevelSelectState(Main main, World world) {
        this.main = Objects.requireNonNull(main, "main");
        this.world = Objects.requireNonNull(world, "world");
    }

    @Override
    protected void initialize(Application app) {
        this.catalog = new ModelCatalog(app.getAssetManager());
        this.theme = (world == World.TOWN) ? new TownTheme(catalog) : new GardenTheme(catalog);
        this.theme.apply(bgRoot, app.getAssetManager(), app.getViewPort(), world.getFirstLevelId(), Quality.LOW);

        this.sky = new Sky();
        this.sky.attach(bgRoot, app.getAssetManager(), app.getViewPort(), world == World.TOWN, theme.horizonColor());

        this.lights = new BasicLights();
        this.lights.attach(bgRoot, theme.sunColor());

        bgRoot.attachChild(new BoardNode(app.getAssetManager()));
        main.getCamera().setLocation(new Vector3f(-16f, 14f, 18f));
        main.getCamera().lookAt(Vector3f.ZERO, Vector3f.UNIT_Y);

        boolean hasLockIcon = canLoadTexture(app, LOCK_ICON_PATH);
        List<Level> levels = main.getLevelRepository().getLevelsByWorld(world);

        this.panel = MenuPanel.createCard(24, 34, MenuPanel.CARD_BG);
        panel.addChild(MenuPanel.createTitle(world.getDisplayName().toUpperCase(), 26f));

        if (levels.isEmpty()) {
            panel.addChild(MenuPanel.createSubtitle(
                    "Aucun fichier .lvl trouvé pour ce monde (assets/Levels/).",
                    15f, UiStyles.ACCENT_AMBER));
        } else {
            Container grid = new Container(new SpringGridLayout(Axis.Y, Axis.X, FillMode.None, FillMode.None));
            grid.setInsets(new Insets3f(10, 6, 10, 6));

            int idx = 0;
            for (Level level : levels) {
                int row = idx / COLUMNS;
                int col = idx % COLUMNS;
                grid.addChild(buildLevelCard(level, hasLockIcon), row, col);
                idx++;
            }
            panel.addChild(grid);
        }

        Container footer = new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.None, FillMode.None));
        footer.setInsets(new Insets3f(10, 4, 4, 4));
        footer.addChild(MenuPanel.createButton("Mondes", MenuPanel.NEUTRAL_BTN, 15f, () -> {
            main.getSoundManager().playClick();
            main.switchScreenWithFade(new WorldSelectState(main));
        }));
        footer.addChild(MenuPanel.createButton("Menu principal", MenuPanel.NEUTRAL_BTN, 15f, () -> {
            main.getSoundManager().playClick();
            main.switchScreenWithFade(new MenuState(main));
        }));
        panel.addChild(footer);

        MenuPanel.centerOnScreen(panel, app.getCamera().getWidth(), app.getCamera().getHeight());
    }

    private Container buildLevelCard(Level level, boolean hasLockIcon) {
        boolean unlocked = false;
        int stars = 0;
        try {
            unlocked = main.getProgressDao().isUnlocked(level.getId());
            stars = main.getProgressDao().getStars(level.getId());
        } catch (SQLException ignored) {
            unlocked = (level.getId() == 1);
        }

        Container card = MenuPanel.createCard(10, 14, MenuPanel.PANEL_BG);
        card.addChild(MenuPanel.createTitle(String.format("%02d", level.getId()), 20f));

        String starsText = unlocked ? formatStars(stars) : "Verrouillé";
        card.addChild(MenuPanel.createSubtitle(
                starsText, 13f, unlocked ? UiStyles.TEXT_GOLD : UiStyles.TEXT_SECONDARY));

        final boolean canPlay = unlocked;
        Button btn = MenuPanel.createButton(
                canPlay ? "Jouer" : "",
                canPlay ? MenuPanel.ACCENT_GREEN : MenuPanel.NEUTRAL_BTN,
                13f,
                () -> {
                    if (canPlay) {
                        main.getSoundManager().playClick();
                        main.playLevel(level);
                    } else {
                        main.getSoundManager().playBump();
                    }
                });
        if (!canPlay && hasLockIcon) {
            IconComponent lock = new IconComponent(LOCK_ICON_PATH, 1f, 0, 0, 0.01f, false);
            lock.setIconSize(new Vector2f(22f, 22f));
            btn.setIcon(lock);
        } else if (!canPlay) {
            btn.setText("Bloqué");
        }
        card.addChild(btn);
        return card;
    }

    private static String formatStars(int stars) {
        StringBuilder sb = new StringBuilder(3);
        for (int i = 0; i < 3; i++) {
            sb.append(i < stars ? '★' : '☆');
        }
        return sb.toString();
    }

    private static boolean canLoadTexture(Application app, String path) {
        try {
            return app.getAssetManager().loadTexture(path) != null;
        } catch (Exception ignored) {
            return false;
        }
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
