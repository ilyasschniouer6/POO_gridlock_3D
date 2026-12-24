package ma.estk.gridlock3d.scene;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Box;
import ma.estk.gridlock3d.model.Orientation;
import ma.estk.gridlock3d.model.Vehicle;
import ma.estk.gridlock3d.util.Constants;

/**
 * Fabrique de {@link VehicleNode} s'appuyant sur {@link ModelCatalog} pour charger les vrais
 * modèles {@code .glb} (ou basculer automatiquement vers des boîtes de secours si besoin).
 * Couche : scène 3D.
 * Concept POO : patron Fabrique et composition avec {@link ModelCatalog}.
 */
public class VehicleFactory {

    private static final ColorRGBA TARGET_COLOR = new ColorRGBA(0.88f, 0.14f, 0.14f, 1.0f);

    private final AssetManager assetManager;
    private final ModelCatalog catalog;
    private final boolean useRealModels;

    /**
     * Crée la fabrique configurée par défaut pour charger les modèles {@code .glb} réels (T7.1).
     *
     * @param assetManager gestionnaire d'assets jME
     */
    public VehicleFactory(AssetManager assetManager) {
        this(assetManager, new ModelCatalog(assetManager), true);
    }

    /**
     * Crée la fabrique en choisissant explicitement entre modèles réels et boîtes prototypes.
     *
     * @param assetManager  gestionnaire d'assets jME
     * @param catalog       catalogue partagé de modèles 3D
     * @param useRealModels {@code true} pour charger les {@code .glb}, {@code false} pour boîtes
     */
    public VehicleFactory(AssetManager assetManager, ModelCatalog catalog, boolean useRealModels) {
        this.assetManager = assetManager;
        this.catalog = catalog;
        this.useRealModels = useRealModels;
    }

    /**
     * Crée et positionne un {@link VehicleNode} pour un véhicule issu du modèle logique.
     *
     * @param vehicle véhicule logique
     * @return nœud 3D prêt à être attaché à la scène
     */
    // POO : patron Fabrique — crée le bon visuel (voiture cible, berline ou camion) selon Vehicle
    public VehicleNode create(Vehicle vehicle) {
        String id = String.valueOf(vehicle.getId());
        boolean horizontal = vehicle.getOrientation() == Orientation.HORIZONTAL;
        int length = vehicle.getLength();
        boolean target = vehicle.isTarget();

        Spatial visual = useRealModels
                ? catalog.loadVehicle(id, length, target)
                : createBoxFallback(id, length, target);

        VehicleNode node = new VehicleNode(id, length, horizontal, target,
                visual, assetManager);
        Vector3f worldPos = BoardNode.vehicleCenter(vehicle.getRow(), vehicle.getCol(), length, horizontal);
        node.setLocalTranslation(worldPos);
        if (horizontal) {
            node.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_Y));
        }
        return node;
    }

    private Spatial createBoxFallback(String id, int length, boolean target) {
        float halfWidth = Constants.CELL * 0.38f;
        float height = (length >= 3) ? Constants.VEHICLE_HEIGHT * 1.35f : Constants.VEHICLE_HEIGHT;
        float halfLength = (length * Constants.CELL - Constants.VEHICLE_MARGIN) / 2.0f;
        Geometry box = new Geometry("Box_" + id, new Box(halfWidth, height / 2f, halfLength));
        Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setColor("Color", target ? TARGET_COLOR : ColorRGBA.Cyan);
        box.setMaterial(mat);
        box.setLocalTranslation(0f, height / 2f, 0f);
        return box;
    }
}
