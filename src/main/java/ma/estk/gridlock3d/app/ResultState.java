package ma.estk.gridlock3d.app;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import ma.estk.gridlock3d.db.ProgressDao;
import ma.estk.gridlock3d.model.Level;
import ma.estk.gridlock3d.model.StarRating;
import ma.estk.gridlock3d.ui.MenuPanel;
import ma.estk.gridlock3d.ui.ResultPanel;

import java.sql.SQLException;
import java.util.Objects;
import java.util.logging.Logger;

/**
 * Écran de fin de niveau (T5.4, T5.5) : affiche le {@link ResultPanel},
 * enregistre le résultat dans SQLite via {@link ProgressDao#saveResult(int, int, long, int)}
 * et propose les boutons Précédent / Rejouer / Suivant / Menu.
 * Couche {@code app} : aucune règle de jeu dupliquée.
 */
public class ResultState extends BaseAppState {

    private static final Logger LOGGER = Logger.getLogger(ResultState.class.getName());

    private final Level level;
    private final int moveCount;
    private final long elapsedMs;
    private final int stars;
    private final ProgressDao progressDao;
    private final boolean persistResult;
    private final Runnable onStarRevealed;
    private final Runnable onPrevious;
    private final Runnable onReplay;
    private final Runnable onNext;
    private final Runnable onMenu;

    private SimpleApplication app;
    private ResultPanel resultPanel;
    private boolean saved = false;

    /**
     * Crée un écran de résultat complet (calcule les étoiles via {@link StarRating}).
     *
     * @param level          niveau terminé
     * @param moveCount      nombre de coups effectués
     * @param elapsedMs      temps réalisé en millisecondes
     * @param progressDao    DAO SQLite pour enregistrer la progression (peut être {@code null})
     * @param persistResult  {@code false} pour ne pas sauvegarder (ex. test d'un niveau éditeur)
     * @param onStarRevealed callback audio à chaque étoile révélée (optionnel)
     * @param onPrevious     action du bouton Précédent (optionnel)
     * @param onReplay       action du bouton Rejouer
     * @param onNext         action du bouton Suivant (optionnel)
     * @param onMenu         action du bouton Menu (optionnel)
     */
    public ResultState(Level level, int moveCount, long elapsedMs,
                       ProgressDao progressDao, boolean persistResult,
                       Runnable onStarRevealed, Runnable onPrevious,
                       Runnable onReplay, Runnable onNext, Runnable onMenu) {
        this.level = Objects.requireNonNull(level, "level");
        this.moveCount = moveCount;
        this.elapsedMs = elapsedMs;
        this.stars = StarRating.computeStars(elapsedMs, level);
        this.progressDao = progressDao;
        this.persistResult = persistResult;
        this.onStarRevealed = onStarRevealed;
        this.onPrevious = onPrevious;
        this.onReplay = onReplay;
        this.onNext = onNext;
        this.onMenu = onMenu;
    }

    @Override
    protected void initialize(Application application) {
        this.app = (SimpleApplication) application;
        saveProgressIfNeeded();

        this.resultPanel = new ResultPanel(
                app.getAssetManager(),
                level,
                moveCount,
                elapsedMs,
                stars,
                onStarRevealed,
                onPrevious,
                onReplay,
                onNext,
                onMenu
        );
        MenuPanel.centerOnScreen(resultPanel, app.getCamera().getWidth(), app.getCamera().getHeight());
    }

    private void saveProgressIfNeeded() {
        if (!persistResult || saved || progressDao == null) {
            return;
        }
        try {
            progressDao.saveResult(level.getId(), stars, elapsedMs, moveCount);
            saved = true;
        } catch (SQLException e) {
            LOGGER.warning("Impossible de sauvegarder la progression du niveau "
                    + level.getId() + " : " + e.getMessage());
        }
    }

    /** @return le nombre d'étoiles calculé pour cette partie */
    public int getStars() {
        return stars;
    }

    @Override
    public void update(float tpf) {
        if (resultPanel != null) {
            resultPanel.update(tpf);
        }
    }

    @Override
    protected void onEnable() {
        if (app != null && resultPanel != null) {
            app.getGuiNode().attachChild(resultPanel);
        }
    }

    @Override
    protected void onDisable() {
        if (app != null && resultPanel != null) {
            app.getGuiNode().detachChild(resultPanel);
        }
    }

    @Override
    protected void cleanup(Application application) {
        if (resultPanel != null) {
            resultPanel.removeFromParent();
            resultPanel = null;
        }
    }
}
