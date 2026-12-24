package ma.estk.gridlock3d.scene;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Box;
import ma.estk.gridlock3d.util.Constants;

/**
 * Nœud 3D représentant un véhicule sur le plateau, avec son modèle et son halo de sélection.
 * Couche : scène 3D (aucune règle métier).
 * Concepts POO : héritage ({@code extends Node}), composition ({@code modelRoot}, {@code selectionHalo}) et encapsulation.
 */
public class VehicleNode extends Node {

    private static final ColorRGBA HALO_COLOR = new ColorRGBA(0.15f, 0.85f, 1.0f, 1.0f);

    // POO : encapsulation — attributs privés accessibles uniquement via les getters
    private final String vehicleId;
    private final int length;
    private final boolean horizontal;
    private final boolean target;
    private final Node modelRoot;
    private final Geometry selectionHalo;

    /**
     * Construit un nœud de véhicule prêt à être placé sur {@link BoardNode}.
     *
     * @param vehicleId    identifiant unique du véhicule (ex. "R", "A")
     * @param length       nombre de cases occupées (2 ou 3)
     * @param horizontal   {@code true} si orienté Est-Ouest, {@code false} si Nord-Sud
     * @param target       {@code true} s'il s'agit de la voiture cible rouge
     * @param visualModel  maillage ou modèle 3D du véhicule (centré, avant vers +Z)
     * @param assetManager gestionnaire d'assets pour créer le matériau du halo
     */
    public VehicleNode(String vehicleId, int length, boolean horizontal, boolean target,
                       Spatial visualModel, AssetManager assetManager) {
        super("Vehicle_" + vehicleId);
        this.vehicleId = vehicleId;
        this.length = length;
        this.horizontal = horizontal;
        this.target = target;
        this.modelRoot = new Node("ModelRoot_" + vehicleId);
        this.modelRoot.attachChild(visualModel);
        attachChild(this.modelRoot);

        this.selectionHalo = buildSelectionHalo(assetManager);
        this.selectionHalo.setCullHint(CullHint.Always);
        attachChild(this.selectionHalo);
    }

    private Geometry buildSelectionHalo(AssetManager assetManager) {
        float halfWidth = (Constants.CELL * 0.44f);
        float halfLen = (length * Constants.CELL - Constants.VEHICLE_MARGIN) * 0.52f;
        Geometry halo = new Geometry("Halo_" + vehicleId, new Box(halfWidth, 0.025f, halfLen));
        Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setColor("Color", HALO_COLOR);
        halo.setMaterial(mat);
        halo.setLocalTranslation(0f, 0.03f, 0f);
        return halo;
    }

    /**
     * Active ou masque le halo visuel sous le véhicule sélectionné.
     *
     * @param selected {@code true} pour afficher le halo, {@code false} pour le masquer
     */
    public void setSelected(boolean selected) {
        selectionHalo.setCullHint(selected ? CullHint.Inherit : CullHint.Always);
    }

    /** @return identifiant du véhicule */
    public String getVehicleId() {
        return vehicleId;
    }

    /** @return longueur du véhicule en cases (2 ou 3) */
    public int getLength() {
        return length;
    }

    /** @return {@code true} si le véhicule est horizontal */
    public boolean isHorizontal() {
        return horizontal;
    }

    /** @return {@code true} s'il s'agit de la voiture cible rouge */
    public boolean isTarget() {
        return target;
    }

    /** @return sous-nœud contenant le visuel 3D (utile pour inclinaison/effets) */
    public Node getModelRoot() {
        return modelRoot;
    }
}
