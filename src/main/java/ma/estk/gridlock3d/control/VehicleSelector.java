package ma.estk.gridlock3d.control;

import com.jme3.collision.CollisionResult;
import com.jme3.collision.CollisionResults;
import com.jme3.input.InputManager;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.math.Ray;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import java.util.function.Consumer;
import ma.estk.gridlock3d.scene.VehicleNode;

/**
 * Sélectionne un véhicule en 3D par lancer de rayon au clic gauche, gère le halo et déclenche
 * le démarrage du chronomètre au premier clic.
 * Couche : contrôleur 3D.
 * Concepts POO : encapsulation et délégation par callback ({@code Consumer<VehicleNode>}).
 */
public class VehicleSelector implements ActionListener {

    private static final String MAP_SELECT = "VehicleLeftClickSelect";

    private final Camera camera;
    private final InputManager inputManager;
    private final Node vehiclesRoot;
    private final Consumer<VehicleNode> onVehicleSelected;

    // POO : encapsulation — le véhicule actif et l'état du premier clic restent privés
    private VehicleNode selectedNode;
    private boolean enabled = true;
    private boolean firstClickFired = false;
    private Runnable onFirstSelection;

    /**
     * Crée le sélecteur par picking 3D sur le nœud contenant les véhicules.
     *
     * @param camera            caméra active pour projeter le rayon
     * @param inputManager      gestionnaire d'entrées jME
     * @param vehiclesRoot      nœud parent des {@link VehicleNode}
     * @param onVehicleSelected callback appelé lorsqu'un véhicule est sélectionné
     */
    public VehicleSelector(Camera camera, InputManager inputManager, Node vehiclesRoot,
                           Consumer<VehicleNode> onVehicleSelected) {
        this.camera = camera;
        this.inputManager = inputManager;
        this.vehiclesRoot = vehiclesRoot;
        this.onVehicleSelected = onVehicleSelected;
        registerInput();
    }

    private void registerInput() {
        inputManager.addMapping(MAP_SELECT, new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        inputManager.addListener(this, MAP_SELECT);
    }

    /**
     * Définit l'action exécutée une seule fois au tout premier clic sur un véhicule (ex. startTimer).
     *
     * @param onFirstSelection action à exécuter au premier clic valide
     */
    public void setOnFirstSelection(Runnable onFirstSelection) {
        this.onFirstSelection = onFirstSelection;
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        if (!enabled || !isPressed || !MAP_SELECT.equals(name)) {
            return;
        }
        VehicleNode hit = pickVehicleAtCursor();
        if (hit != null) {
            select(hit);
        }
    }

    private VehicleNode pickVehicleAtCursor() {
        Vector2f cursor = inputManager.getCursorPosition();
        Vector3f origin = camera.getWorldCoordinates(cursor, 0f);
        Vector3f farPoint = camera.getWorldCoordinates(cursor, 1f);
        Vector3f direction = farPoint.subtractLocal(origin).normalizeLocal();
        Ray ray = new Ray(origin, direction);

        CollisionResults results = new CollisionResults();
        vehiclesRoot.collideWith(ray, results);
        if (results.size() == 0) {
            return null;
        }
        CollisionResult closest = results.getClosestCollision();
        return findParentVehicleNode(closest.getGeometry());
    }

    private VehicleNode findParentVehicleNode(Spatial spatial) {
        Spatial current = spatial;
        while (current != null) {
            if (current instanceof VehicleNode vehicleNode) {
                return vehicleNode;
            }
            current = current.getParent();
        }
        return null;
    }

    /**
     * Sélectionne explicitement un véhicule, retire le halo du précédent et notifie l'écouteur.
     *
     * @param node nouveau véhicule sélectionné (ou {@code null} pour tout désélectionner)
     */
    public void select(VehicleNode node) {
        if (selectedNode != null) {
            selectedNode.setSelected(false);
        }
        selectedNode = node;
        if (selectedNode != null) {
            selectedNode.setSelected(true);
            if (!firstClickFired) {
                firstClickFired = true;
                if (onFirstSelection != null) {
                    onFirstSelection.run();
                }
            }
        }
        if (onVehicleSelected != null) {
            onVehicleSelected.accept(selectedNode);
        }
    }

    /** @return véhicule actuellement sélectionné, ou {@code null} si aucun */
    public VehicleNode getSelectedNode() {
        return selectedNode;
    }

    /**
     * Active ou désactive le picking (ex. pendant la cinématique ou l'introduction).
     *
     * @param enabled {@code true} pour autoriser la sélection
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * Désenregistre le mapping de clic gauche et libère la référence.
     */
    public void cleanup() {
        if (inputManager.hasMapping(MAP_SELECT)) {
            inputManager.deleteMapping(MAP_SELECT);
        }
        inputManager.removeListener(this);
        selectedNode = null;
    }
}
