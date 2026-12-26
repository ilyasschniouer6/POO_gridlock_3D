package ma.estk.gridlock3d.app;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.simsilica.lemur.Container;
import ma.estk.gridlock3d.ui.MenuPanel;

/**
 * Écran de pause en surimpression pendant un stage (T5.6) :
 * boutons Reprendre, Recommencer et Retour au menu.
 * Couche {@code app} : aucune règle de jeu.
 */
public class PauseState extends BaseAppState {

    private final Runnable onResume;
    private final Runnable onRestart;
    private final Runnable onMenu;

    private SimpleApplication app;
    private Container panel;

    /**
     * Crée le menu de pause.
     *
     * @param onResume  action du bouton Reprendre
     * @param onRestart action du bouton Recommencer
     * @param onMenu    action du bouton Retour au menu
     */
    public PauseState(Runnable onResume, Runnable onRestart, Runnable onMenu) {
        this.onResume = onResume;
        this.onRestart = onRestart;
        this.onMenu = onMenu;
    }

    @Override
    protected void initialize(Application application) {
        this.app = (SimpleApplication) application;
        this.panel = MenuPanel.createCard(24, 42, MenuPanel.CARD_BG);
        panel.addChild(MenuPanel.createTitle("PAUSE", 28f));
        panel.addChild(MenuPanel.createButton("Reprendre", MenuPanel.ACCENT_GREEN, 16f, onResume));
        panel.addChild(MenuPanel.createButton("Recommencer", MenuPanel.ACCENT_AMBER, 16f, onRestart));
        panel.addChild(MenuPanel.createButton("Retour au menu", MenuPanel.NEUTRAL_BTN, 16f, onMenu));

        MenuPanel.centerOnScreen(panel, app.getCamera().getWidth(), app.getCamera().getHeight());
    }

    @Override
    protected void onEnable() {
        if (app != null && panel != null) {
            app.getGuiNode().attachChild(panel);
        }
    }

    @Override
    protected void onDisable() {
        if (app != null && panel != null) {
            app.getGuiNode().detachChild(panel);
        }
    }

    @Override
    protected void cleanup(Application application) {
        if (panel != null) {
            panel.removeFromParent();
            panel = null;
        }
    }
}
