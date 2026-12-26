package ma.estk.gridlock3d.control;

import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.math.FastMath;
import ma.estk.gridlock3d.model.Direction;

/**
 * Traduit les touches fléchées et ZQSD/WASD en {@link Direction} sur la grille selon l'angle
 * de la caméra (arrondi au quadrant de 90°). Ignore {@code Ctrl+Z} (réservé à Annuler).
 * Couche : contrôleur 3D.
 * Concepts POO : composition ({@link CameraController}, {@link KeyLayout}) et encapsulation.
 */
public class InputMapper implements ActionListener {

    public static final String SELECT_CLICK = "EditorSelectClick";

    private static final String MAP_UP = "DriveScreenUp";
    private static final String MAP_DOWN = "DriveScreenDown";
    private static final String MAP_LEFT = "DriveScreenLeft";
    private static final String MAP_RIGHT = "DriveScreenRight";
    private static final String MAP_CTRL_L = "DriveModifierLCtrl";
    private static final String MAP_CTRL_R = "DriveModifierRCtrl";

    /** Récepteur des ordres d'appui et de relâchement directionnels. */
    public interface DriveInputListener {
        void onDirectionPressed(Direction direction);
        void onDirectionReleased();
    }

    private final InputManager inputManager;
    private final CameraController cameraController;
    private final KeyLayout keyLayout;
    private final DriveInputListener listener;

    private boolean ctrlHeld = false;
    private boolean enabled = true;
    private String activeMapping = null;

    /**
     * Crée le traducteur d'entrées clavier en directions de grille.
     *
     * @param inputManager     gestionnaire d'entrées jME
     * @param cameraController contrôleur caméra fournissant {@code getYaw()}
     * @param keyLayout        disposition clavier active (ex. {@link KeyLayout#AUTO})
     * @param listener         cible notifiée lors des appuis/relâchements
     */
    public InputMapper(InputManager inputManager, CameraController cameraController,
                       KeyLayout keyLayout, DriveInputListener listener) {
        this.inputManager = inputManager;
        this.cameraController = cameraController;
        this.keyLayout = keyLayout;
        this.listener = listener;
        registerMappings();
    }

    /**
     * Enregistre le mapping de clic gauche utilisé par l'éditeur de niveaux.
     *
     * @param inputManager gestionnaire d'entrées jME
     */
    public static void registerMappings(InputManager inputManager) {
        if (!inputManager.hasMapping(SELECT_CLICK)) {
            inputManager.addMapping(SELECT_CLICK,
                    new com.jme3.input.controls.MouseButtonTrigger(com.jme3.input.MouseInput.BUTTON_LEFT));
        }
    }

    private void registerMappings() {
        addDirectionMapping(MAP_UP, KeyInput.KEY_UP, keyLayout.getUpKeys());
        addDirectionMapping(MAP_DOWN, KeyInput.KEY_DOWN, keyLayout.getDownKeys());
        addDirectionMapping(MAP_LEFT, KeyInput.KEY_LEFT, keyLayout.getLeftKeys());
        addDirectionMapping(MAP_RIGHT, KeyInput.KEY_RIGHT, keyLayout.getRightKeys());
        inputManager.addMapping(MAP_CTRL_L, new KeyTrigger(KeyInput.KEY_LCONTROL));
        inputManager.addMapping(MAP_CTRL_R, new KeyTrigger(KeyInput.KEY_RCONTROL));
        inputManager.addListener(this, MAP_UP, MAP_DOWN, MAP_LEFT, MAP_RIGHT, MAP_CTRL_L, MAP_CTRL_R);
    }

    private void addDirectionMapping(String mapping, int arrowKey, int[] layoutKeys) {
        inputManager.addMapping(mapping, new KeyTrigger(arrowKey));
        for (int key : layoutKeys) {
            inputManager.addMapping(mapping, new KeyTrigger(key));
        }
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        if (MAP_CTRL_L.equals(name) || MAP_CTRL_R.equals(name)) {
            ctrlHeld = isPressed;
            return;
        }
        if (!enabled || (isPressed && ctrlHeld)) {
            return;
        }
        if (isPressed && activeMapping == null) {
            activeMapping = name;
            Direction dir = toBoardDirection(name, cameraController.getYaw());
            if (dir != null && listener != null) {
                listener.onDirectionPressed(dir);
            }
        } else if (!isPressed && name.equals(activeMapping)) {
            activeMapping = null;
            if (listener != null) {
                listener.onDirectionReleased();
            }
        }
    }

    /**
     * Convertit une direction écran (haut/bas/gauche/droite) en {@link Direction} sur la grille
     * en arrondissant l'angle {@code yaw} de la caméra au quadrant de 90° le plus proche.
     *
     * @param mapping nom du mapping écran déclenché
     * @param yawRad  angle horizontal courant de la caméra en radians
     * @return direction logique correspondante sur le plateau
     */
    public Direction toBoardDirection(String mapping, float yawRad) {
        int quadrant = Math.round(yawRad / FastMath.HALF_PI);
        float snappedYaw = quadrant * FastMath.HALF_PI;
        float sin = FastMath.sin(snappedYaw);
        float cos = FastMath.cos(snappedYaw);

        float worldDx;
        float worldDz;
        switch (mapping) {
            case MAP_UP -> { worldDx = -sin; worldDz = -cos; }
            case MAP_DOWN -> { worldDx = sin; worldDz = cos; }
            case MAP_RIGHT -> { worldDx = cos; worldDz = -sin; }
            case MAP_LEFT -> { worldDx = -cos; worldDz = sin; }
            default -> { return null; }
        }
        return (Math.abs(worldDx) > Math.abs(worldDz))
                ? (worldDx > 0f ? Direction.RIGHT : Direction.LEFT)
                : (worldDz > 0f ? Direction.DOWN : Direction.UP);
    }

    /**
     * Active ou désactive l'écoute des touches de conduite.
     *
     * @param enabled {@code true} pour autoriser la conduite au clavier
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled && activeMapping != null) {
            activeMapping = null;
            if (listener != null) {
                listener.onDirectionReleased();
            }
        }
    }

    /**
     * Supprime tous les mappings clavier enregistrés par {@link InputMapper}.
     */
    public void cleanup() {
        String[] mappings = {MAP_UP, MAP_DOWN, MAP_LEFT, MAP_RIGHT, MAP_CTRL_L, MAP_CTRL_R};
        for (String mapping : mappings) {
            if (inputManager.hasMapping(mapping)) {
                inputManager.deleteMapping(mapping);
            }
        }
        inputManager.removeListener(this);
    }
}
