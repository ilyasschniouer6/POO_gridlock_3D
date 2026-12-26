package ma.estk.gridlock3d.ui;

import com.jme3.asset.AssetManager;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.component.QuadBackgroundComponent;
import com.simsilica.lemur.component.SpringGridLayout;
import ma.estk.gridlock3d.model.Level;

import java.util.Objects;

/**
 * Panneau de résultat affiché après la cinématique de sortie (T5.3) :
 * étoiles animées, temps réalisé, nombre de coups, coup optimal BFS et boutons
 * Précédent / Rejouer / Suivant.
 * Couche {@code ui} : aucune règle de jeu.
 */
public class ResultPanel extends Container {

    private final StarsAnimation starsAnimation;

    /**
     * Crée le panneau de résultat complet.
     *
     * @param assetManager   gestionnaire d'assets jME
     * @param level          niveau terminé
     * @param moveCount      nombre de coups joués
     * @param elapsedMs      temps réalisé en millisecondes
     * @param stars          étoiles calculées par {@code StarRating} (1 à 3)
     * @param onStarRevealed callback audio exécuté à chaque étoile révélée (optionnel)
     * @param onPrevious     action du bouton Précédent (optionnel ; masqué si {@code null})
     * @param onReplay       action du bouton Rejouer
     * @param onNext         action du bouton Suivant (optionnel ; masqué si {@code null})
     * @param onMenu         action du bouton Menu (optionnel)
     */
    public ResultPanel(AssetManager assetManager, Level level, int moveCount, long elapsedMs, int stars,
                       Runnable onStarRevealed, Runnable onPrevious, Runnable onReplay,
                       Runnable onNext, Runnable onMenu) {
        super(new SpringGridLayout(Axis.Y, Axis.X, FillMode.None, FillMode.Even));
        Objects.requireNonNull(level, "level");

        setBackground(new QuadBackgroundComponent(UiStyles.CARD_BG));
        setInsets(new Insets3f(26, 40, 26, 40));

        addChild(MenuPanel.createTitle("NIVEAU RÉUSSI !", 30f));
        addChild(MenuPanel.createSubtitle(
                String.format("Niveau %02d — %s", level.getId(), level.getName()),
                17f, UiStyles.TEXT_SECONDARY));

        this.starsAnimation = new StarsAnimation(assetManager, stars, onStarRevealed);
        addChild(starsAnimation);

        addChild(MenuPanel.createSubtitle(
                "Temps : " + UiStyles.formatTime(elapsedMs)
                        + "  (★★★ ≤ " + level.getStar3Sec() + " s · ★★ ≤ " + level.getStar2Sec() + " s)",
                16f, UiStyles.TEXT_PRIMARY));

        String optimalText = level.getOptimalMoves() > 0
                ? String.valueOf(level.getOptimalMoves())
                : "—";
        addChild(MenuPanel.createSubtitle(
                "Coups : " + moveCount + "  |  Optimal (BFS) : " + optimalText,
                16f, UiStyles.TEXT_GOLD));

        Container actions = new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.None, FillMode.None));
        actions.setInsets(new Insets3f(14, 4, 6, 4));

        if (onPrevious != null) {
            actions.addChild(MenuPanel.createButton("Précédent", MenuPanel.NEUTRAL_BTN, 15f, onPrevious));
        }
        actions.addChild(MenuPanel.createButton("Rejouer", MenuPanel.ACCENT_BLUE, 15f, onReplay));
        if (onNext != null) {
            actions.addChild(MenuPanel.createButton("Suivant", MenuPanel.ACCENT_GREEN, 15f, onNext));
        }
        addChild(actions);

        if (onMenu != null) {
            addChild(MenuPanel.createButton("Retour au menu", MenuPanel.NEUTRAL_BTN, 14f, onMenu));
        }
    }

    /**
     * Fait progresser l'animation d'apparition des étoiles.
     *
     * @param tpf temps écoulé depuis la dernière frame
     */
    public void update(float tpf) {
        starsAnimation.update(tpf);
    }

    /** @return le composant d'animation des étoiles */
    public StarsAnimation getStarsAnimation() {
        return starsAnimation;
    }
}
