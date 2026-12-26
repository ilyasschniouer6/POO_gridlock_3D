package ma.estk.gridlock3d;

import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.system.AppSettings;
import com.simsilica.lemur.GuiGlobals;
import ma.estk.gridlock3d.app.GameState;
import ma.estk.gridlock3d.app.LevelSelectState;
import ma.estk.gridlock3d.app.MenuState;
import ma.estk.gridlock3d.app.TransitionState;
import ma.estk.gridlock3d.audio.SoundManager;
import ma.estk.gridlock3d.db.CustomLevelDao;
import ma.estk.gridlock3d.db.Database;
import ma.estk.gridlock3d.db.LevelDao;
import ma.estk.gridlock3d.db.ProgressDao;
import ma.estk.gridlock3d.db.SettingsDao;
import ma.estk.gridlock3d.io.LevelRepository;
import ma.estk.gridlock3d.model.Level;
import ma.estk.gridlock3d.scene.Lighting;
import ma.estk.gridlock3d.scene.Quality;
import ma.estk.gridlock3d.ui.UiStyles;
import ma.estk.gridlock3d.util.Constants;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.logging.Logger;

/**
 * Point d'entrée principal de Gridlock 3D.
 * Initialise SQLite ({@link Database} et DAOs), synchronise la table {@code level}
 * depuis les fichiers {@code .lvl}, configure Lemur et démarre sur {@link MenuState}.
 */
public class Main extends SimpleApplication {

    private static final Logger LOGGER = Logger.getLogger(Main.class.getName());

    private Database database;
    private LevelDao levelDao;
    private ProgressDao progressDao;
    private SettingsDao settingsDao;
    private CustomLevelDao customLevelDao;
    private LevelRepository levelRepository;
    private SoundManager soundManager;
    private Lighting lighting;
    private BaseAppState currentScreen;

    /**
     * Point d'entrée JVM.
     *
     * @param args arguments de ligne de commande
     */
    public static void main(String[] args) {
        Main app = new Main();
        AppSettings settings = new AppSettings(true);
        settings.setTitle(Constants.WINDOW_TITLE);
        settings.setWidth(Constants.WINDOW_WIDTH);
        settings.setHeight(Constants.WINDOW_HEIGHT);
        settings.setSamples(Constants.MSAA_SAMPLES);
        settings.setVSync(true);
        app.setSettings(settings);
        app.setShowSettings(false);
        app.start();
    }

    @Override
    public void simpleInitApp() {
        flyCam.setEnabled(false);
        setDisplayStatView(false);
        setDisplayFps(Constants.DEBUG_MODE);

        initDatabase();

        GuiGlobals.initialize(this);
        UiStyles.applyDefaultStyles(assetManager);

        this.soundManager = new SoundManager(assetManager, rootNode);
        this.lighting = new Lighting(this);

        applySavedSettings();
        switchScreen(new MenuState(this));
    }

    private void initDatabase() {
        Path dbPath = Path.of(System.getProperty("user.home"), ".gridlock3d", "gridlock.db");
        this.database = new Database(dbPath);
        this.levelDao = new LevelDao(database);
        this.progressDao = new ProgressDao(database);
        this.settingsDao = new SettingsDao(database);
        this.customLevelDao = new CustomLevelDao(database);
        this.levelRepository = new LevelRepository();

        try {
            database.init();
            levelDao.syncFromRepository(levelRepository);
        } catch (SQLException e) {
            LOGGER.warning("Erreur lors de l'initialisation SQLite : " + e.getMessage());
        }
    }

    private void applySavedSettings() {
        try {
            soundManager.setMusicVolume(settingsDao.getMusicVolume());
            soundManager.setSfxVolume(settingsDao.getSfxVolume());
            lighting.setQuality(settingsDao.isShadowsEnabled(), settingsDao.isAntiAliasingEnabled());
        } catch (SQLException e) {
            LOGGER.warning("Impossible de charger les réglages : " + e.getMessage());
        }
    }

    /**
     * Remplace immédiatement l'écran actif par {@code nextState}.
     *
     * @param nextState nouvel état applicatif à attacher
     */
    public void switchScreen(BaseAppState nextState) {
        if (currentScreen != null) {
            stateManager.detach(currentScreen);
        }
        currentScreen = nextState;
        if (currentScreen != null) {
            stateManager.attach(currentScreen);
        }
    }

    /**
     * Remplace l'écran actif par {@code nextState} avec une transition en fondu au noir.
     *
     * @param nextState nouvel état applicatif à attacher
     */
    public void switchScreenWithFade(BaseAppState nextState) {
        stateManager.attach(new TransitionState(() -> switchScreen(nextState)));
    }

    /**
     * Lance un niveau officiel dans {@link GameState} avec redirection vers la sélection
     * des niveaux à la fin de la cinématique de sortie.
     *
     * @param level niveau à lancer
     */
    public void playLevel(Level level) {
        String levelPath = LevelRepository.getOfficialLevelResourcePath(level.getId());
        Quality quality = Quality.MEDIUM;
        try {
            quality = settingsDao.isShadowsEnabled() ? Quality.HIGH : Quality.LOW;
        } catch (SQLException ignored) {
        }
        switchScreenWithFade(new GameState(levelPath, quality, () -> {
            switchScreenWithFade(new LevelSelectState(this, level.getWorld()));
        }));
    }

    @Override
    public void simpleUpdate(float tpf) {
        if (soundManager != null) {
            soundManager.update(tpf);
        }
    }

    @Override
    public void destroy() {
        if (soundManager != null) {
            soundManager.cleanup();
        }
        if (lighting != null) {
            lighting.cleanup();
        }
        if (database != null) {
            try {
                database.close();
            } catch (SQLException ignored) {
            }
        }
        super.destroy();
    }

    /** @return la base de données SQLite */
    public Database getDatabase() {
        return database;
    }

    /** @return le DAO des niveaux officiels */
    public LevelDao getLevelDao() {
        return levelDao;
    }

    /** @return le DAO de progression */
    public ProgressDao getProgressDao() {
        return progressDao;
    }

    /** @return le DAO des réglages */
    public SettingsDao getSettingsDao() {
        return settingsDao;
    }

    /** @return le DAO des niveaux personnalisés */
    public CustomLevelDao getCustomLevelDao() {
        return customLevelDao;
    }

    /** @return le dépôt officiel des fichiers {@code .lvl} */
    public LevelRepository getLevelRepository() {
        return levelRepository;
    }

    /** @return le gestionnaire de son et musique */
    public SoundManager getSoundManager() {
        return soundManager;
    }

    /** @return le gestionnaire d'éclairage et post-traitement */
    public Lighting getLighting() {
        return lighting;
    }
}
