package ma.estk.gridlock3d;

import com.jme3.app.SimpleApplication;
import com.jme3.system.AppSettings;
import ma.estk.gridlock3d.app.GameState;
import ma.estk.gridlock3d.util.Constants;

/**
 * Point d'entrée de l'application Gridlock 3D : ouvre la fenêtre et affiche {@link GameState}.
 * Couche : lancement de l'application (membre C pour aperçu de la scène 3D).
 * Concept POO : héritage ({@code extends SimpleApplication}) et redéfinition de méthode.
 */
public class Main extends SimpleApplication {

    /**
     * Démarre la fenêtre jMonkeyEngine avec les réglages définis dans {@link Constants}.
     *
     * @param args arguments éventuels de la ligne de commande
     */
    public static void main(String[] args) {
        Main app = new Main();
        AppSettings settings = new AppSettings(true);
        settings.setTitle(Constants.WINDOW_TITLE);
        settings.setResolution(Constants.WINDOW_WIDTH, Constants.WINDOW_HEIGHT);
        settings.setSamples(Constants.MSAA_SAMPLES);
        settings.setResizable(true);
        app.setSettings(settings);
        app.setShowSettings(false);
        app.start();
    }

    // POO : polymorphisme — SimpleApplication appelle automatiquement simpleInitApp() au démarrage
    @Override
    public void simpleInitApp() {
        flyCam.setEnabled(false);
        inputManager.setCursorVisible(true);
        setDisplayFps(Constants.DEBUG_MODE);
        setDisplayStatView(Constants.DEBUG_MODE);
        // TODO(B) : Membre B remplacera cet attachement direct par MenuState et Database.init()
        stateManager.attach(new GameState());
    }
}
