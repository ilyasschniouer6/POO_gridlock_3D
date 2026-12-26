package ma.estk.gridlock3d.ui;

import com.jme3.asset.AssetManager;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector2f;
import com.jme3.texture.Texture;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.component.IconComponent;
import com.simsilica.lemur.component.SpringGridLayout;
import ma.estk.gridlock3d.util.Constants;

/**
 * Widget d'animation affichant les 3 étoiles une à une sur l'écran de résultat (T5.3).
 * Utilise {@code star.png} et {@code star_empty.png} depuis {@code Constants.UI_DIR},
 * avec un repli texte si les textures ne sont pas disponibles.
 * Couche {@code ui} : aucune règle de jeu.
 */
public class StarsAnimation extends Container {

    private static final int MAX_STARS = 3;
    private static final float REVEAL_INTERVAL_SEC = 0.45f;
    private static final String STAR_FILLED_PATH = Constants.UI_DIR + "star.png";
    private static final String STAR_EMPTY_PATH = Constants.UI_DIR + "star_empty.png";

    private final int earnedStars;
    private final Runnable onStarRevealed;
    private final Label[] starSlots = new Label[MAX_STARS];
    private final Texture filledTexture;
    private final Texture emptyTexture;

    private float elapsedSec = 0f;
    private int revealedCount = 0;

    /**
     * Crée une animation d'étoiles pour un résultat donné.
     *
     * @param assetManager   gestionnaire d'assets jME (peut être {@code null} en mode repli)
     * @param earnedStars    nombre d'étoiles obtenues (borné entre 0 et 3)
     * @param onStarRevealed action optionnelle exécutée à chaque étoile révélée (ex. son {@code star.wav})
     */
    public StarsAnimation(AssetManager assetManager, int earnedStars, Runnable onStarRevealed) {
        super(new SpringGridLayout(Axis.X, Axis.Y, FillMode.None, FillMode.None));
        this.earnedStars = Math.max(0, Math.min(MAX_STARS, earnedStars));
        this.onStarRevealed = onStarRevealed;
        this.filledTexture = loadTextureSafely(assetManager, STAR_FILLED_PATH);
        this.emptyTexture = loadTextureSafely(assetManager, STAR_EMPTY_PATH);

        setInsets(new Insets3f(8, 12, 8, 12));
        for (int i = 0; i < MAX_STARS; i++) {
            Label slot = new Label(emptyTexture != null ? "" : "☆");
            slot.setFontSize(34f);
            slot.setColor(UiStyles.TEXT_SECONDARY);
            slot.setInsets(new Insets3f(4, 10, 4, 10));
            if (emptyTexture != null) {
                IconComponent icon = new IconComponent(STAR_EMPTY_PATH, 0.45f, 0, 0, 0.01f, false);
                icon.setIconSize(new Vector2f(56f, 56f));
                slot.setIcon(icon);
            }
            starSlots[i] = slot;
            addChild(slot);
        }
    }

    /**
     * Fait progresser l'animation frame par frame et révèle les étoiles gagnées une par une.
     *
     * @param tpf temps écoulé depuis la dernière frame en secondes
     */
    public void update(float tpf) {
        if (revealedCount >= earnedStars) {
            return;
        }
        elapsedSec += tpf;
        int targetCount = Math.min(earnedStars, (int) (elapsedSec / REVEAL_INTERVAL_SEC));
        while (revealedCount < targetCount) {
            revealStar(revealedCount);
            revealedCount++;
            if (onStarRevealed != null) {
                onStarRevealed.run();
            }
        }
    }

    /**
     * Révèle immédiatement toutes les étoiles gagnées.
     */
    public void revealAllNow() {
        while (revealedCount < earnedStars) {
            revealStar(revealedCount);
            revealedCount++;
        }
    }

    /** @return {@code true} lorsque toutes les étoiles gagnées ont été révélées */
    public boolean isFinished() {
        return revealedCount >= earnedStars;
    }

    private void revealStar(int index) {
        Label slot = starSlots[index];
        if (filledTexture != null) {
            IconComponent icon = new IconComponent(STAR_FILLED_PATH, 0.45f, 0, 0, 0.01f, false);
            icon.setIconSize(new Vector2f(62f, 62f));
            slot.setIcon(icon);
            slot.setText("");
        } else {
            slot.setText("★");
            slot.setColor(new ColorRGBA(1.0f, 0.84f, 0.16f, 1.0f));
        }
    }

    private static Texture loadTextureSafely(AssetManager assetManager, String path) {
        if (assetManager == null) {
            return null;
        }
        try {
            return assetManager.loadTexture(path);
        } catch (Exception ignored) {
            return null;
        }
    }
}
