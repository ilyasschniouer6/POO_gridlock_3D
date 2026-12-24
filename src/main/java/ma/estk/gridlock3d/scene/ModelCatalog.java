package ma.estk.gridlock3d.scene;

import com.jme3.asset.AssetManager;
import com.jme3.bounding.BoundingBox;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Sphere;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import ma.estk.gridlock3d.util.Constants;

/**
 * Catalogue et cache des modèles 3D (.glb) : charge une seule fois, normalise à la taille cible
 * via {@link BoundingBox} et fournit un clone ou une boîte de secours en cas d'erreur.
 * Couche : scène 3D (aucun import de {@code model/}).
 * Concepts POO : collections/génériques ({@code Map<String, Spatial>}) et gestion d'erreurs robuste.
 */
public class ModelCatalog {

    private static final Logger LOGGER = Logger.getLogger(ModelCatalog.class.getName());
    private static final String[] CAR_MODELS = {
        "car_01.glb", "car_02.glb", "car_03.glb", "car_04.glb", "car_05.glb",
        "car_06.glb", "car_07.glb", "car_08.glb", "car_09.glb", "car_10.glb"
    };
    private static final String[] TRUCK_MODELS = {
        "truck_01.glb", "truck_02.glb", "truck_03.glb", "truck_04.glb"
    };

    private final AssetManager assetManager;
    // POO : collections et génériques — cache des modèles déjà chargés en mémoire
    private final Map<String, Spatial> cache = new HashMap<>();

    /**
     * Crée le catalogue de modèles lié au gestionnaire d'assets jME.
     *
     * @param assetManager gestionnaire d'assets jME
     */
    public ModelCatalog(AssetManager assetManager) {
        this.assetManager = assetManager;
    }

    /**
     * Charge un modèle décoratif et le normalise pour atteindre la hauteur cible demandée.
     *
     * @param assetPath    chemin relatif dans {@code assets/}
     * @param targetHeight hauteur finale désirée en unités jME
     * @return clone prêt à être placé (ou boîte de secours si erreur)
     */
    public Spatial loadNormalizedByHeight(String assetPath, float targetHeight) {
        String key = assetPath + "#h" + targetHeight;
        Spatial prototype = cache.get(key);
        if (prototype == null) {
            prototype = tryLoadAndScaleByHeight(assetPath, targetHeight);
            cache.put(key, prototype);
        }
        return prototype.clone();
    }

    /**
     * Charge un modèle décoratif avec un facteur d'échelle fixe (ex. 0.01 pour modèles en cm).
     *
     * @param assetPath    chemin relatif dans {@code assets/}
     * @param uniformScale facteur d'échelle uniforme
     * @return clone prêt à être placé
     */
    public Spatial loadWithScale(String assetPath, float uniformScale) {
        String key = assetPath + "#s" + uniformScale;
        Spatial prototype = cache.get(key);
        if (prototype == null) {
            prototype = tryLoadRaw(assetPath, uniformScale);
            cache.put(key, prototype);
        }
        return prototype.clone();
    }

    /**
     * Charge le modèle .glb d'un véhicule, ajuste sa longueur selon 2 ou 3 cases et ajoute
     * les sphères émissives de phares avant (+Z) et feux stop arrière (-Z).
     *
     * @param vehicleId identifiant du véhicule pour choisir une silhouette variée
     * @param length    nombre de cases (2 ou 3)
     * @param target    {@code true} pour charger obligatoirement {@code car_red.glb}
     * @return nœud 3D complet du véhicule
     */
    public Spatial loadVehicle(String vehicleId, int length, boolean target) {
        String file = pickVehicleFile(vehicleId, length, target);
        String key = Constants.MODEL_DIR + file + "#L" + length;
        Spatial prototype = cache.get(key);
        if (prototype == null) {
            prototype = buildVehiclePrototype(Constants.MODEL_DIR + file, length, target);
            cache.put(key, prototype);
        }
        return prototype.clone();
    }

    private String pickVehicleFile(String vehicleId, int length, boolean target) {
        if (target) {
            return "car_red.glb";
        }
        int idx = Math.abs(vehicleId.hashCode());
        if (length >= 3) {
            return TRUCK_MODELS[idx % TRUCK_MODELS.length];
        }
        return CAR_MODELS[idx % CAR_MODELS.length];
    }

    private Spatial buildVehiclePrototype(String path, int length, boolean target) {
        float targetWorldLen = (length * Constants.CELL - Constants.VEHICLE_MARGIN) * 0.90f;
        try {
            // POO : gestion d'erreurs — try/catch autour du chargement glTF
            Spatial model = assetManager.loadModel(path);
            model.updateGeometricState();
            BoundingBox box = (BoundingBox) model.getWorldBound();
            float dimZ = Math.max(0.01f, box.getZExtent() * 2.0f);
            float scale = targetWorldLen / dimZ;
            model.setLocalScale(scale);
            model.updateGeometricState();

            Node wrapper = new Node("CarProto_" + path);
            wrapper.attachChild(model);
            attachVehicleLights(wrapper, (BoundingBox) model.getWorldBound());
            return wrapper;
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Modèle véhicule introuvable ou invalide : " + path, ex);
            ColorRGBA color = target ? new ColorRGBA(0.88f, 0.14f, 0.14f, 1f) : ColorRGBA.Gray;
            return createFallbackBox(path + "_placeholder", Constants.CELL * 0.7f,
                    Constants.VEHICLE_HEIGHT, targetWorldLen, color);
        }
    }

    private void attachVehicleLights(Node wrapper, BoundingBox bounds) {
        float xOff = bounds.getXExtent() * 0.68f;
        float yOff = Math.max(0.25f, bounds.getYExtent() * 0.65f);
        float zFront = bounds.getZExtent() * 0.96f;

        Node headlights = new Node("Headlights");
        headlights.attachChild(createLightSphere("HeadL", new Vector3f(-xOff, yOff, zFront), ColorRGBA.Yellow));
        headlights.attachChild(createLightSphere("HeadR", new Vector3f(xOff, yOff, zFront), ColorRGBA.Yellow));
        wrapper.attachChild(headlights);

        Node brakeLights = new Node("BrakeLights");
        brakeLights.attachChild(createLightSphere("BrakeL", new Vector3f(-xOff, yOff, -zFront), ColorRGBA.Red));
        brakeLights.attachChild(createLightSphere("BrakeR", new Vector3f(xOff, yOff, -zFront), ColorRGBA.Red));
        wrapper.attachChild(brakeLights);
    }

    private Geometry createLightSphere(String name, Vector3f pos, ColorRGBA color) {
        Geometry bulb = new Geometry(name, new Sphere(8, 8, 0.09f));
        Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setColor("Color", color);
        bulb.setMaterial(mat);
        bulb.setLocalTranslation(pos);
        return bulb;
    }

    private Spatial tryLoadAndScaleByHeight(String assetPath, float targetHeight) {
        try {
            Spatial model = assetManager.loadModel(assetPath);
            model.updateGeometricState();
            BoundingBox box = (BoundingBox) model.getWorldBound();
            float currentHeight = Math.max(0.01f, box.getYExtent() * 2.0f);
            return centerAndGround(model, targetHeight / currentHeight);
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Modèle décor manquant : " + assetPath, ex);
            return createFallbackBox(assetPath + "_placeholder",
                    targetHeight * 0.5f, targetHeight, targetHeight * 0.5f, ColorRGBA.Brown);
        }
    }

    private Spatial tryLoadRaw(String assetPath, float uniformScale) {
        try {
            Spatial model = assetManager.loadModel(assetPath);
            return centerAndGround(model, uniformScale);
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Modèle décor manquant : " + assetPath, ex);
            return createFallbackBox(assetPath + "_placeholder", 1.5f, 2.0f, 1.5f, ColorRGBA.DarkGray);
        }
    }

    private Node centerAndGround(Spatial model, float uniformScale) {
        model.setLocalScale(uniformScale);
        model.updateGeometricState();
        BoundingBox box = (BoundingBox) model.getWorldBound();
        Vector3f center = box.getCenter();
        float minY = center.y - box.getYExtent();
        model.setLocalTranslation(-center.x, -minY, -center.z);
        Node wrapper = new Node(model.getName() + "_Centered");
        wrapper.attachChild(model);
        return wrapper;
    }

    private Geometry createFallbackBox(String name, float sizeX, float sizeY, float sizeZ, ColorRGBA color) {
        Geometry box = new Geometry(name, new Box(sizeX / 2f, sizeY / 2f, sizeZ / 2f));
        Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setColor("Color", color);
        box.setMaterial(mat);
        box.setLocalTranslation(0f, sizeY / 2f, 0f);
        return box;
    }

    /** Vide le cache interne des prototypes chargés. */
    public void clear() {
        cache.clear();
    }
}
