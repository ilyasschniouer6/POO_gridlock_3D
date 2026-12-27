package ma.estk.gridlock3d.scene;

import com.jme3.asset.AssetManager;
import com.jme3.bounding.BoundingBox;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Quad;
import com.jme3.scene.shape.Sphere;
import com.jme3.texture.Texture;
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
            normalizeMaterialsToLighting(model, true);
            model.updateGeometricState();
            BoundingBox box = (BoundingBox) model.getWorldBound();
            float dimZ = Math.max(0.01f, box.getZExtent() * 2.0f);
            float scale = targetWorldLen / dimZ;
            model.setLocalScale(scale);
            model.updateGeometricState();
            BoundingBox scaledBounds = (BoundingBox) model.getWorldBound();

            Node wrapper = new Node("CarProto_" + path);
            wrapper.attachChild(model);
            attachVehicleLights(wrapper, scaledBounds);
            return wrapper;
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Modèle véhicule introuvable ou invalide : " + path, ex);
            ColorRGBA color = target ? new ColorRGBA(0.88f, 0.14f, 0.14f, 1f) : ColorRGBA.Gray;
            return createFallbackBox(path + "_placeholder", Constants.CELL * 0.7f,
                    Constants.VEHICLE_HEIGHT, targetWorldLen, color);
        }
    }

    /**
     * Convertit les matériaux PBR glTF en {@code Lighting.j3md} sans {@code NormalMap} cassée
     * ni dépendance à une {@code LightProbe} : restitue les couleurs vives des voitures et
     * élimine les buissons/arbres noirs dans jME3.
     */
    private void normalizeMaterialsToLighting(Spatial spatial, boolean glossyCar) {
        if (spatial instanceof Geometry geom && geom.getMaterial() != null) {
            Material src = geom.getMaterial();
            String defName = src.getMaterialDef() != null ? src.getMaterialDef().getName() : "";
            if (defName.contains("PBR")) {
                Material lit = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
                if (src.getParam("BaseColorMap") != null) {
                    lit.setTexture("DiffuseMap", (Texture) src.getParam("BaseColorMap").getValue());
                }
                lit.setBoolean("UseMaterialColors", true);
                ColorRGBA base = (src.getParam("BaseColor") != null && src.getParam("BaseColor").getValue() instanceof ColorRGBA c)
                        ? c.clone()
                        : ColorRGBA.White.clone();
                lit.setColor("Diffuse", base);
                lit.setColor("Ambient", base.mult(glossyCar ? 0.92f : 0.88f));
                lit.setColor("Specular", glossyCar
                        ? new ColorRGBA(0.38f, 0.38f, 0.38f, 1.0f)
                        : new ColorRGBA(0.06f, 0.06f, 0.06f, 1.0f));
                lit.setFloat("Shininess", glossyCar ? 24.0f : 4.0f);
                lit.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);

                if (src.getParam("AlphaDiscardThreshold") != null) {
                    Object thresh = src.getParam("AlphaDiscardThreshold").getValue();
                    if (thresh instanceof Float f && f > 0f) {
                        lit.setFloat("AlphaDiscardThreshold", f);
                    }
                } else if (!glossyCar && src.getAdditionalRenderState().getBlendMode() == RenderState.BlendMode.Alpha) {
                    // Découpe alpha nette pour le feuillage (pas de problème de tri transparent ni de feuilles noires)
                    lit.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Off);
                    lit.setFloat("AlphaDiscardThreshold", 0.40f);
                }
                geom.setMaterial(lit);
            }
        } else if (spatial instanceof Node node) {
            for (Spatial child : node.getChildren()) {
                normalizeMaterialsToLighting(child, glossyCar);
            }
        }
    }

    private void attachVehicleLights(Node wrapper, BoundingBox bounds) {
        float xOff = bounds.getXExtent() * 0.64f;
        float yOff = Math.max(0.28f, bounds.getYExtent() * 0.60f);
        float zFront = bounds.getZExtent() * 0.99f;

        // Optiques discrètes encastrées (verre fumé éteint au repos)
        ColorRGBA headOff = new ColorRGBA(0.18f, 0.20f, 0.24f, 1f);
        ColorRGBA tailOff = new ColorRGBA(0.26f, 0.04f, 0.04f, 1f);

        Node headlights = new Node("Headlights");
        headlights.attachChild(createLightLens("HeadL", new Vector3f(-xOff, yOff, zFront), 0.085f, headOff));
        headlights.attachChild(createLightLens("HeadR", new Vector3f(xOff, yOff, zFront), 0.085f, headOff));
        wrapper.attachChild(headlights);

        // Halos radiaux adoucis + projection douce au sol (zéro cône rigide / zéro bord carré)
        Node headlightBeams = new Node("HeadlightBeams");
        headlightBeams.attachChild(createGlowDisc("HeadGlowL", new Vector3f(-xOff, yOff, zFront + 0.06f),
                0.54f, new ColorRGBA(0.68f, 0.62f, 0.42f, 1f)));
        headlightBeams.attachChild(createGlowDisc("HeadGlowR", new Vector3f(xOff, yOff, zFront + 0.06f),
                0.54f, new ColorRGBA(0.68f, 0.62f, 0.42f, 1f)));
        headlightBeams.attachChild(createFeatheredRoadBeam("GroundPool",
                new Vector3f(0f, 0.045f, zFront), bounds.getXExtent() * 3.1f, 4.3f));
        headlightBeams.attachChild(createAirGlowRibbon("BeamL",
                new Vector3f(0f, yOff - 0.10f, zFront), bounds.getXExtent() * 2.5f, 3.0f, 0.10f));
        headlightBeams.setCullHint(Spatial.CullHint.Always);
        wrapper.attachChild(headlightBeams);

        Node brakeLights = new Node("BrakeLights");
        brakeLights.attachChild(createLightLens("BrakeL", new Vector3f(-xOff, yOff, -zFront), 0.080f, tailOff));
        brakeLights.attachChild(createLightLens("BrakeR", new Vector3f(xOff, yOff, -zFront), 0.080f, tailOff));
        wrapper.attachChild(brakeLights);

        Node brakeGlows = new Node("BrakeGlows");
        brakeGlows.attachChild(createGlowDisc("TailGlowL", new Vector3f(-xOff, yOff, -zFront - 0.05f),
                0.42f, new ColorRGBA(0.45f, 0.05f, 0.03f, 1f)));
        brakeGlows.attachChild(createGlowDisc("TailGlowR", new Vector3f(xOff, yOff, -zFront - 0.05f),
                0.42f, new ColorRGBA(0.45f, 0.05f, 0.03f, 1f)));
        brakeGlows.setCullHint(Spatial.CullHint.Always);
        wrapper.attachChild(brakeGlows);
    }

    private Geometry createLightLens(String name, Vector3f pos, float radius, ColorRGBA color) {
        Geometry bulb = new Geometry(name, new Sphere(12, 12, radius));
        bulb.setLocalScale(1.15f, 0.72f, 0.50f);
        Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setColor("Color", color.clone());
        bulb.setMaterial(mat);
        bulb.setLocalTranslation(pos);
        return bulb;
    }

    private Geometry createGlowDisc(String name, Vector3f pos, float size, ColorRGBA tint) {
        Quad quad = new Quad(size, size);
        Geometry disc = new Geometry(name, quad);
        Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        try {
            Texture glowTex = assetManager.loadTexture(Constants.FX_LIGHT_GLOW_TEX);
            mat.setTexture("ColorMap", glowTex);
        } catch (Exception ignored) {
            // Repli discret si light_glow.png absent
        }
        mat.setColor("Color", tint.clone());
        mat.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Additive);
        mat.getAdditionalRenderState().setDepthWrite(false);
        mat.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);
        disc.setMaterial(mat);
        disc.setQueueBucket(RenderQueue.Bucket.Transparent);
        disc.setLocalTranslation(pos.x - size * 0.5f, pos.y - size * 0.5f, pos.z);
        return disc;
    }

    private Geometry createFeatheredRoadBeam(String name, Vector3f frontCenter, float width, float length) {
        Quad quad = new Quad(width, length);
        Geometry pool = new Geometry(name, quad);
        Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        try {
            Texture fanTex = assetManager.loadTexture(Constants.FX_BEAM_FAN_TEX);
            mat.setTexture("ColorMap", fanTex);
        } catch (Exception ignored) {
            // Repli discret si beam_fan.png absent
        }
        mat.setColor("Color", new ColorRGBA(0.50f, 0.44f, 0.28f, 1.0f));
        mat.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Additive);
        mat.getAdditionalRenderState().setDepthWrite(false);
        mat.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);
        pool.setMaterial(mat);
        pool.setQueueBucket(RenderQueue.Bucket.Transparent);
        // -PI/2 autour de X : base de la texture (v=0, phares) collée à z=frontCenter.z, pointe étendue vers +Z
        pool.setLocalRotation(new Quaternion().fromAngleAxis(-FastMath.HALF_PI, Vector3f.UNIT_X));
        pool.setLocalTranslation(-width * 0.5f, frontCenter.y, frontCenter.z + length);
        return pool;
    }

    private Geometry createAirGlowRibbon(String name, Vector3f frontCenter, float width, float length, float tiltDown) {
        Quad quad = new Quad(width, length);
        Geometry ribbon = new Geometry(name, quad);
        Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        try {
            Texture fanTex = assetManager.loadTexture(Constants.FX_BEAM_FAN_TEX);
            mat.setTexture("ColorMap", fanTex);
        } catch (Exception ignored) {
            // Repli discret si beam_fan.png absent
        }
        mat.setColor("Color", new ColorRGBA(0.24f, 0.21f, 0.13f, 1.0f));
        mat.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Additive);
        mat.getAdditionalRenderState().setDepthWrite(false);
        mat.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);
        ribbon.setMaterial(mat);
        ribbon.setQueueBucket(RenderQueue.Bucket.Transparent);
        ribbon.setLocalRotation(new Quaternion().fromAngleAxis(-FastMath.HALF_PI + tiltDown, Vector3f.UNIT_X));
        ribbon.setLocalTranslation(-width * 0.5f, frontCenter.y - FastMath.sin(tiltDown) * length * 0.25f, frontCenter.z + length);
        return ribbon;
    }

    private Spatial tryLoadAndScaleByHeight(String assetPath, float targetHeight) {
        try {
            Spatial model = assetManager.loadModel(assetPath);
            normalizeMaterialsToLighting(model, false);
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
            normalizeMaterialsToLighting(model, false);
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
