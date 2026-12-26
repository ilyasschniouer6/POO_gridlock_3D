package ma.estk.gridlock3d.ui;

import com.jme3.asset.AssetManager;
import com.jme3.math.ColorRGBA;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.component.QuadBackgroundComponent;
import com.simsilica.lemur.style.Attributes;
import com.simsilica.lemur.style.Styles;

/**
 * Palette de couleurs et styles Lemur partagés par tous les écrans de Gridlock 3D.
 * Couche {@code ui} : aucune règle de jeu.
 */
public final class UiStyles {

    public static final ColorRGBA CARD_BG = new ColorRGBA(0.08f, 0.11f, 0.17f, 0.90f);
    public static final ColorRGBA PANEL_BG = new ColorRGBA(0.07f, 0.10f, 0.15f, 0.84f);
    public static final ColorRGBA OVERLAY_BG = new ColorRGBA(0.02f, 0.04f, 0.08f, 0.65f);

    public static final ColorRGBA ACCENT_GREEN = new ColorRGBA(0.18f, 0.68f, 0.38f, 0.95f);
    public static final ColorRGBA ACCENT_BLUE = new ColorRGBA(0.20f, 0.50f, 0.86f, 0.95f);
    public static final ColorRGBA ACCENT_AMBER = new ColorRGBA(0.88f, 0.58f, 0.14f, 0.95f);
    public static final ColorRGBA ACCENT_RED = new ColorRGBA(0.80f, 0.22f, 0.22f, 0.95f);
    public static final ColorRGBA NEUTRAL_BTN = new ColorRGBA(0.26f, 0.31f, 0.39f, 0.92f);

    public static final ColorRGBA TEXT_PRIMARY = new ColorRGBA(0.96f, 0.97f, 0.99f, 1.0f);
    public static final ColorRGBA TEXT_SECONDARY = new ColorRGBA(0.76f, 0.83f, 0.92f, 1.0f);
    public static final ColorRGBA TEXT_GOLD = new ColorRGBA(1.0f, 0.82f, 0.24f, 1.0f);

    private UiStyles() {
    }

    /**
     * Applique les styles Lemur globaux de l'application (à appeler après {@code GuiGlobals.initialize}).
     *
     * @param assetManager gestionnaire d'assets jME
     */
    public static void applyDefaultStyles(AssetManager assetManager) {
        if (GuiGlobals.getInstance() == null) {
            return;
        }
        Styles styles = GuiGlobals.getInstance().getStyles();

        Attributes labelAttrs = styles.getSelector("label", "glass");
        labelAttrs.set("color", TEXT_PRIMARY);

        Attributes buttonAttrs = styles.getSelector("button", "glass");
        buttonAttrs.set("color", TEXT_PRIMARY);
        buttonAttrs.set("background", new QuadBackgroundComponent(NEUTRAL_BTN));
        buttonAttrs.set("insets", new Insets3f(6, 12, 6, 12));

        Attributes containerAttrs = styles.getSelector("container", "glass");
        containerAttrs.set("background", new QuadBackgroundComponent(CARD_BG));
    }

    /**
     * Formate une durée en millisecondes au format {@code MM:SS}.
     *
     * @param elapsedMs durée en millisecondes
     * @return chaîne formatée {@code MM:SS}
     */
    public static String formatTime(long elapsedMs) {
        long totalSeconds = Math.max(0L, elapsedMs / 1000L);
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        return String.format("%02d:%02d", minutes, seconds);
    }
}
