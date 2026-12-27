package ma.estk.gridlock3d.scene;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import java.util.ArrayList;
import java.util.List;
import ma.estk.gridlock3d.util.Constants;

/**
 * Nœud 3D représentant un véhicule sur le plateau.
 * Sans halo bleu artificiel : au repos le véhicule est éteint, et dès sa sélection ses phares
 * avant, ses faisceaux lumineux et ses feux arrière s'allument de façon réaliste.
 * Couche : scène 3D (aucune règle métier).
 * Concepts POO : héritage ({@code extends Node}), composition ({@code modelRoot}) et encapsulation.
 */
public class VehicleNode extends Node {

    private static final ColorRGBA HEADLIGHT_OFF = new ColorRGBA(0.18f, 0.20f, 0.24f, 1.0f);
    private static final ColorRGBA HEADLIGHT_ON = new ColorRGBA(1.0f, 0.99f, 0.88f, 1.0f);
    private static final ColorRGBA TAILLIGHT_OFF = new ColorRGBA(0.26f, 0.04f, 0.04f, 1.0f);
    private static final ColorRGBA TAILLIGHT_ON = new ColorRGBA(1.0f, 0.14f, 0.10f, 1.0f);
    private static final ColorRGBA BRAKELIGHT_BRIGHT = new ColorRGBA(1.0f, 0.28f, 0.12f, 1.0f);

    // POO : encapsulation — attributs privés accessibles uniquement via les getters et méthodes d'état
    private final String vehicleId;
    private final int length;
    private final boolean horizontal;
    private final boolean target;
    private final Node modelRoot;

    private final List<Material> headlightMaterials = new ArrayList<>();
    private final List<Material> brakeMaterials = new ArrayList<>();
    private final List<Material> beamMaterials = new ArrayList<>();
    private final List<Material> headGlowMaterials = new ArrayList<>();
    private final List<Material> poolMaterials = new ArrayList<>();
    private final List<Material> tailGlowMaterials = new ArrayList<>();
    private final List<Spatial> beamSpatials = new ArrayList<>();
    private final Vector3f frontLocalPos;
    private final Vector3f rearLocalPos;

    private boolean engineOn = false;
    private boolean braking = false;

    /**
     * Construit un nœud de véhicule éteint prêt à être placé sur {@link BoardNode}.
     * Important : n'appelle JAMAIS {@code updateGeometricState()} sur l'enfant déjà attaché
     * afin de préserver la propagation des transformations et rotations jME3.
     *
     * @param vehicleId    identifiant unique du véhicule (ex. "R", "A")
     * @param length       nombre de cases occupées (2 ou 3)
     * @param horizontal   {@code true} si orienté Est-Ouest, {@code false} si Nord-Sud
     * @param target       {@code true} s'il s'agit de la voiture cible rouge
     * @param visualModel  maillage ou modèle 3D du véhicule (centré, avant vers +Z)
     * @param assetManager gestionnaire d'assets (conservé pour compatibilité constructeur)
     */
    public VehicleNode(String vehicleId, int length, boolean horizontal, boolean target,
                       Spatial visualModel, AssetManager assetManager) {
        super("Vehicle_" + vehicleId);
        this.vehicleId = vehicleId;
        this.length = length;
        this.horizontal = horizontal;
        this.target = target;

        float approxHalfLen = (length * Constants.CELL - Constants.VEHICLE_MARGIN) * 0.45f;
        this.frontLocalPos = new Vector3f(0f, 0.50f, approxHalfLen);
        this.rearLocalPos = new Vector3f(0f, 0.30f, -approxHalfLen * 1.04f);

        this.modelRoot = new Node("ModelRoot_" + vehicleId);
        this.modelRoot.attachChild(visualModel);
        attachChild(this.modelRoot);

        cloneLightMaterials(visualModel);
        applyLightState(0f);
    }

    private void cloneLightMaterials(Spatial visualModel) {
        if (visualModel instanceof Node root) {
            collectClonedMaterials(root.getChild("Headlights"), headlightMaterials);
            collectClonedMaterials(root.getChild("BrakeLights"), brakeMaterials);
            Spatial beamsNode = root.getChild("HeadlightBeams");
            if (beamsNode instanceof Node bNode) {
                beamSpatials.add(beamsNode);
                for (Spatial child : bNode.getChildren()) {
                    if (child.getName() != null && child.getName().startsWith("HeadGlow")) {
                        collectClonedMaterials(child, headGlowMaterials);
                    } else if ("GroundPool".equals(child.getName())) {
                        collectClonedMaterials(child, poolMaterials);
                    } else {
                        collectClonedMaterials(child, beamMaterials);
                    }
                }
            }
            Spatial brakeGlows = root.getChild("BrakeGlows");
            if (brakeGlows != null) {
                beamSpatials.add(brakeGlows);
                collectClonedMaterials(brakeGlows, tailGlowMaterials);
            }
        }
    }

    private void collectClonedMaterials(Spatial container, List<Material> outMaterials) {
        if (container == null) {
            return;
        }
        if (container instanceof Geometry geom && geom.getMaterial() != null) {
            // Clonage obligatoire pour que chaque voiture contrôle ses propres phares indépendamment
            Material unique = geom.getMaterial().clone();
            geom.setMaterial(unique);
            outMaterials.add(unique);
        } else if (container instanceof Node node) {
            for (Spatial child : node.getChildren()) {
                collectClonedMaterials(child, outMaterials);
            }
        }
    }

    /**
     * Allume ou éteint les phares avant, les faisceaux et les feux arrière selon la sélection du véhicule.
     *
     * @param selected {@code true} pour démarrer/allumer la voiture, {@code false} pour l'éteindre
     */
    public void setSelected(boolean selected) {
        this.engineOn = selected;
        if (!selected) {
            this.braking = false;
        }
        applyLightState(selected ? 1.0f : 0.0f);
    }

    /**
     * Ajuste l'intensité progressive d'allumage (ex. flash d'allumage moteur dans {@link Effects}).
     *
     * @param intensity facteur compris entre {@code 0.0f} (éteint) et {@code 1.0f} (pleinement allumé)
     */
    public void setLightIntensity(float intensity) {
        float clamped = Math.max(0f, Math.min(1f, intensity));
        applyLightState(clamped);
    }

    /**
     * Intensifie les feux arrière rouges pendant la phase de freinage.
     *
     * @param braking {@code true} lorsque le véhicule freine
     */
    public void setBraking(boolean braking) {
        this.braking = braking;
        applyLightState(engineOn ? 1.0f : 0.0f);
    }

    private void applyLightState(float intensity) {
        ColorRGBA headColor = new ColorRGBA().interpolateLocal(HEADLIGHT_OFF, HEADLIGHT_ON, intensity);
        ColorRGBA tailGoal = braking ? BRAKELIGHT_BRIGHT : TAILLIGHT_ON;
        ColorRGBA tailColor = new ColorRGBA().interpolateLocal(TAILLIGHT_OFF, tailGoal, intensity);
        // En mode Additive (GL_ONE, GL_ONE), la luminosité se contrôle par les composantes RGB (pas alpha)
        ColorRGBA beamColor = new ColorRGBA(0.24f * intensity, 0.21f * intensity, 0.13f * intensity, 1.0f);
        ColorRGBA headGlowColor = new ColorRGBA(0.72f * intensity, 0.65f * intensity, 0.44f * intensity, 1.0f);
        ColorRGBA poolColor = new ColorRGBA(0.55f * intensity, 0.48f * intensity, 0.30f * intensity, 1.0f);
        ColorRGBA tailGlowColor = braking
                ? new ColorRGBA(0.80f * intensity, 0.12f * intensity, 0.06f * intensity, 1.0f)
                : new ColorRGBA(0.46f * intensity, 0.06f * intensity, 0.03f * intensity, 1.0f);

        for (Material mat : headlightMaterials) {
            mat.setColor("Color", headColor);
        }
        for (Material mat : brakeMaterials) {
            mat.setColor("Color", tailColor);
        }
        for (Material mat : beamMaterials) {
            mat.setColor("Color", beamColor);
        }
        for (Material mat : headGlowMaterials) {
            mat.setColor("Color", headGlowColor);
        }
        for (Material mat : poolMaterials) {
            mat.setColor("Color", poolColor);
        }
        for (Material mat : tailGlowMaterials) {
            mat.setColor("Color", tailGlowColor);
        }
        boolean showBeams = intensity > 0.05f;
        for (Spatial beam : beamSpatials) {
            beam.setCullHint(showBeams ? CullHint.Inherit : CullHint.Always);
        }
    }

    /** @return position locale approximative des phares avant (pour les {@code SpotLight}) */
    public Vector3f getFrontLocalPos() {
        return frontLocalPos.clone();
    }

    /** @return position locale approximative du pot d'échappement arrière (pour la fumée) */
    public Vector3f getRearLocalPos() {
        return rearLocalPos.clone();
    }

    /** @return {@code true} si les phares/le moteur visuel du véhicule sont allumés */
    public boolean isEngineOn() {
        return engineOn;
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
