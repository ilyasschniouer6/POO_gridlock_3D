package ma.estk.gridlock3d.ui;

import com.jme3.math.ColorRGBA;
import com.jme3.scene.Node;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.component.QuadBackgroundComponent;
import com.simsilica.lemur.component.SpringGridLayout;
import ma.estk.gridlock3d.model.GameListener;
import ma.estk.gridlock3d.model.GameSession;
import ma.estk.gridlock3d.model.Level;
import ma.estk.gridlock3d.model.Move;

import java.util.Objects;

/**
 * HUD affiché pendant un stage (T5.1) : nom du niveau, coups joués, optimal BFS,
 * chronomètre et boutons Pause / Recommencer / Indice.
 * Couche {@code ui} : aucune règle de jeu, observe uniquement {@link GameSession}.
 */
public class Hud extends Node implements GameListener {

    private final GameSession session;
    private final Container bar;
    private final Label levelLabel;
    private final Label movesLabel;
    private final Label optimalLabel;
    private final Label timerLabel;
    private final Label controlsHint;

    private float screenWidth;
    private float screenHeight;

    /**
     * Crée le HUD lié à une session de jeu et aux actions des boutons.
     *
     * @param session      session de jeu observée (non nulle)
     * @param screenWidth  largeur de la fenêtre
     * @param screenHeight hauteur de la fenêtre
     * @param onPause      action du bouton Pause (peut être {@code null})
     * @param onRestart    action du bouton Recommencer (peut être {@code null})
     * @param onHint       action du bouton Indice (peut être {@code null})
     */
    public Hud(GameSession session, float screenWidth, float screenHeight,
               Runnable onPause, Runnable onRestart, Runnable onHint) {
        super("Hud");
        this.session = Objects.requireNonNull(session, "session");
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;

        this.bar = new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.None, FillMode.None));
        this.bar.setBackground(new QuadBackgroundComponent(UiStyles.PANEL_BG));
        this.bar.setInsets(new Insets3f(8, 16, 8, 16));

        Level level = session.getLevel();
        String title = String.format("Niveau %02d — %s", level.getId(), level.getName());
        this.levelLabel = MenuPanel.createSubtitle(title, 16f, UiStyles.TEXT_PRIMARY);
        this.movesLabel = MenuPanel.createSubtitle("Coups : 0", 16f, UiStyles.TEXT_PRIMARY);
        String optimalText = level.getOptimalMoves() > 0
                ? "Optimal : " + level.getOptimalMoves()
                : "Optimal : —";
        this.optimalLabel = MenuPanel.createSubtitle(optimalText, 16f, UiStyles.TEXT_GOLD);
        this.timerLabel = MenuPanel.createSubtitle("Temps : 00:00", 16f, UiStyles.TEXT_SECONDARY);

        bar.addChild(levelLabel);
        bar.addChild(movesLabel);
        bar.addChild(optimalLabel);
        bar.addChild(timerLabel);

        if (onHint != null) {
            Button hintBtn = MenuPanel.createButton("Indice (H)", UiStyles.ACCENT_AMBER, 14f, onHint);
            bar.addChild(hintBtn);
        }
        if (onRestart != null) {
            Button restartBtn = MenuPanel.createButton("Recommencer (R)", UiStyles.NEUTRAL_BTN, 14f, onRestart);
            bar.addChild(restartBtn);
        }
        if (onPause != null) {
            Button pauseBtn = MenuPanel.createButton("Pause (Échap)", UiStyles.ACCENT_BLUE, 14f, onPause);
            bar.addChild(pauseBtn);
        }

        attachChild(bar);

        this.controlsHint = MenuPanel.createSubtitle(
                "Clic gauche : choisir · Flèches/ZQSD : conduire · Clic droit : caméra · V : vue dessus · H : indice · Ctrl+Z : annuler",
                12f, new ColorRGBA(0.92f, 0.95f, 1.0f, 0.80f));
        attachChild(controlsHint);

        layout();
        this.session.addListener(this);
        refresh();
    }

    /**
     * Met à jour le chronomètre et le compteur de coups depuis {@link GameSession}.
     *
     * @param tpf temps écoulé depuis la dernière frame (non utilisé, lecture directe de la session)
     */
    public void update(float tpf) {
        refresh();
    }

    /**
     * Force le rafraîchissement immédiat des compteurs du HUD.
     */
    public void refresh() {
        movesLabel.setText("Coups : " + session.getMoveCount());
        timerLabel.setText("Temps : " + UiStyles.formatTime(session.getElapsedMs()));
    }

    /**
     * Repositionne le HUD en cas de redimensionnement de la fenêtre.
     *
     * @param width  nouvelle largeur
     * @param height nouvelle hauteur
     */
    public void resize(float width, float height) {
        this.screenWidth = width;
        this.screenHeight = height;
        layout();
    }

    private void layout() {
        float barX = Math.max(8f, (screenWidth - bar.getPreferredSize().x) * 0.5f);
        bar.setLocalTranslation(barX, screenHeight - 10f, 5f);

        float hintX = Math.max(8f, (screenWidth - controlsHint.getPreferredSize().x) * 0.5f);
        controlsHint.setLocalTranslation(hintX, 26f, 5f);
    }

    /**
     * Désinscrit le HUD de la session de jeu pour éviter les fuites mémoire.
     */
    public void dispose() {
        session.removeListener(this);
        detachAllChildren();
    }

    @Override
    public void onMoveExecuted(Move move, int moveCount) {
        movesLabel.setText("Coups : " + moveCount);
    }

    @Override
    public void onMoveUndone(Move undoneMove, int moveCount) {
        movesLabel.setText("Coups : " + moveCount);
    }

    @Override
    public void onSessionReset() {
        refresh();
    }
}
