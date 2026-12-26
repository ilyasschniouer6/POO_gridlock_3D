package ma.estk.gridlock3d.ui;

import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.HAlignment;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.VAlignment;
import com.simsilica.lemur.component.QuadBackgroundComponent;
import com.simsilica.lemur.component.SpringGridLayout;

/**
 * Fabrique utilitaire de panneaux, titres, sous-titres et boutons Lemur.
 * Signatures alignées sur les appels existants de {@code SettingsState} et {@code EditorState}.
 * Couche {@code ui} : aucune règle de jeu.
 */
public final class MenuPanel {

    public static final ColorRGBA CARD_BG = UiStyles.CARD_BG;
    public static final ColorRGBA PANEL_BG = UiStyles.PANEL_BG;
    public static final ColorRGBA ACCENT_GREEN = UiStyles.ACCENT_GREEN;
    public static final ColorRGBA ACCENT_BLUE = UiStyles.ACCENT_BLUE;
    public static final ColorRGBA ACCENT_AMBER = UiStyles.ACCENT_AMBER;
    public static final ColorRGBA ACCENT_RED = UiStyles.ACCENT_RED;
    public static final ColorRGBA NEUTRAL_BTN = UiStyles.NEUTRAL_BTN;

    private MenuPanel() {
    }

    /**
     * Crée un panneau vertical stylé avec marge intérieure et couleur de fond.
     *
     * @param verticalPadding   marge verticale interne
     * @param horizontalPadding marge horizontale interne
     * @param backgroundColor   couleur de fond du panneau
     * @return conteneur Lemur configuré
     */
    public static Container createCard(float verticalPadding, float horizontalPadding, ColorRGBA backgroundColor) {
        Container card = new Container(new SpringGridLayout(Axis.Y, Axis.X, FillMode.None, FillMode.Even));
        card.setBackground(new QuadBackgroundComponent(backgroundColor));
        card.setInsets(new Insets3f(verticalPadding, horizontalPadding, verticalPadding, horizontalPadding));
        return card;
    }

    /**
     * Crée un titre centré avec une taille de police donnée.
     *
     * @param text     texte affiché
     * @param fontSize taille de police
     * @return label titre
     */
    public static Label createTitle(String text, float fontSize) {
        Label label = new Label(text);
        label.setFontSize(fontSize);
        label.setColor(UiStyles.TEXT_PRIMARY);
        label.setTextHAlignment(HAlignment.Center);
        label.setInsets(new Insets3f(4, 6, 10, 6));
        return label;
    }

    /**
     * Crée un sous-titre ou texte informatif avec couleur personnalisée.
     *
     * @param text     texte affiché
     * @param fontSize taille de police
     * @param color    couleur du texte
     * @return label sous-titre
     */
    public static Label createSubtitle(String text, float fontSize, ColorRGBA color) {
        Label label = new Label(text);
        label.setFontSize(fontSize);
        label.setColor(color);
        label.setTextHAlignment(HAlignment.Center);
        label.setInsets(new Insets3f(3, 4, 3, 4));
        return label;
    }

    /**
     * Crée un bouton Lemur coloré et branché sur une action.
     *
     * @param text     libellé du bouton
     * @param color    couleur de fond
     * @param fontSize taille de police
     * @param onClick  action exécutée au clic (peut être {@code null})
     * @return bouton Lemur prêt à être attaché
     */
    public static Button createButton(String text, ColorRGBA color, float fontSize, Runnable onClick) {
        Button button = new Button(text);
        button.setFontSize(fontSize);
        button.setColor(UiStyles.TEXT_PRIMARY);
        button.setTextHAlignment(HAlignment.Center);
        button.setTextVAlignment(VAlignment.Center);
        button.setBackground(new QuadBackgroundComponent(color));
        button.setInsets(new Insets3f(8, 16, 8, 16));
        if (onClick != null) {
            button.addClickCommands(source -> onClick.run());
        }
        return button;
    }

    /**
     * Centre un panneau Lemur à l'écran (en tenant compte de son ancrage haut-gauche).
     *
     * @param panel        panneau à positionner
     * @param screenWidth  largeur de la fenêtre en pixels
     * @param screenHeight hauteur de la fenêtre en pixels
     */
    public static void centerOnScreen(Container panel, float screenWidth, float screenHeight) {
        Vector3f pref = panel.getPreferredSize();
        float x = (screenWidth - pref.x) * 0.5f;
        float y = (screenHeight + pref.y) * 0.5f;
        panel.setLocalTranslation(Math.max(0f, x), Math.min(screenHeight, y), 10f);
    }
}
