package ma.estk.gridlock3d.scene;

import com.jme3.asset.AssetManager;
import com.jme3.effect.ParticleEmitter;
import com.jme3.effect.ParticleMesh;
import com.jme3.light.SpotLight;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import ma.estk.gridlock3d.util.Constants;

/**
 * Effets visuels légers (fumée d'échappement, projecteur {@link SpotLight} sur le véhicule actif,
 * rebond de suspension), désactivables en qualité {@link Quality#LOW}.
 * Couche : scène 3D (aucun import de {@code model/}).
 * Concept POO : encapsulation d'effets indépendants de la logique du jeu.
 */
public class Effects {

    private final AssetManager assetManager;
    private final boolean enabled;

    private SpotLight selectionSpot;
    private ParticleEmitter exhaustEmitter;
    private VehicleNode activeVehicle;
    private float bounceTimer = 0f;

    /**
     * Crée le gestionnaire d'effets selon le niveau de qualité choisi.
     *
     * @param assetManager gestionnaire d'assets jME
     * @param quality      préréglage graphique (effets désactivés en qualité {@link Quality#LOW})
     */
    public Effects(AssetManager assetManager, Quality quality) {
        this.assetManager = assetManager;
        this.enabled = (quality != Quality.LOW);
    }

    /**
     * Initialise le projecteur et l'émetteur de fumée d'échappement sur le nœud de scène.
     *
     * @param stageNode nœud racine du stage
     */
    public void attach(Node stageNode) {
        if (!enabled) {
            return;
        }
        setupSpotLight(stageNode);
        setupExhaustEmitter(stageNode);
    }

    private void setupSpotLight(Node stageNode) {
        this.selectionSpot = new SpotLight();
        selectionSpot.setColor(ColorRGBA.White.mult(1.3f));
        selectionSpot.setSpotRange(16f);
        selectionSpot.setSpotInnerAngle(10f * FastMath.DEG_TO_RAD);
        selectionSpot.setSpotOuterAngle(22f * FastMath.DEG_TO_RAD);
        selectionSpot.setDirection(new Vector3f(0f, -1f, 0f));
        selectionSpot.setPosition(new Vector3f(0f, 8f, 0f));
        stageNode.addLight(selectionSpot);
    }

    private void setupExhaustEmitter(Node stageNode) {
        this.exhaustEmitter = new ParticleEmitter("ExhaustSmoke", ParticleMesh.Type.Triangle, 24);
        Material mat = new Material(assetManager, "Common/MatDefs/Misc/Particle.j3md");
        try {
            mat.setTexture("Texture", assetManager.loadTexture(Constants.FX_SMOKE_TEX));
        } catch (Exception ignored) {
            // Repli discret si smoke.png absent
        }
        exhaustEmitter.setMaterial(mat);
        exhaustEmitter.setStartColor(new ColorRGBA(0.75f, 0.75f, 0.75f, 0.45f));
        exhaustEmitter.setEndColor(new ColorRGBA(0.85f, 0.85f, 0.85f, 0.0f));
        exhaustEmitter.setStartSize(0.16f);
        exhaustEmitter.setEndSize(0.55f);
        exhaustEmitter.setLowLife(0.45f);
        exhaustEmitter.setHighLife(0.85f);
        exhaustEmitter.getParticleInfluencer().setInitialVelocity(new Vector3f(0f, 0.65f, 0f));
        exhaustEmitter.setGravity(0f, 0.2f, 0f);
        exhaustEmitter.setParticlesPerSec(0f);
        stageNode.attachChild(exhaustEmitter);
    }

    /**
     * Cible les effets (projecteur + fumée) sur le véhicule nouvellement sélectionné.
     *
     * @param vehicle véhicule sélectionné (ou {@code null})
     */
    public void onVehicleSelected(VehicleNode vehicle) {
        this.activeVehicle = vehicle;
        if (!enabled || exhaustEmitter == null) {
            return;
        }
        exhaustEmitter.setParticlesPerSec(vehicle != null ? 5f : 0f);
    }

    /**
     * Déclenche un léger rebond de suspension sur le véhicule actif à l'arrêt.
     */
    public void triggerSuspensionBounce() {
        if (enabled && activeVehicle != null) {
            this.bounceTimer = 0.28f;
        }
    }

    /**
     * Met à jour la position du {@link SpotLight}, des particules et du rebond de suspension.
     *
     * @param tpf temps écoulé depuis la dernière frame
     */
    public void update(float tpf) {
        if (!enabled || activeVehicle == null) {
            return;
        }
        Vector3f pos = activeVehicle.getLocalTranslation();
        if (selectionSpot != null) {
            selectionSpot.setPosition(new Vector3f(pos.x, 7.5f, pos.z));
            selectionSpot.setDirection(new Vector3f(0f, -1f, 0f));
        }
        if (exhaustEmitter != null) {
            exhaustEmitter.setLocalTranslation(pos.x, 0.28f, pos.z);
        }
        updateBounce(tpf);
    }

    private void updateBounce(float tpf) {
        if (bounceTimer <= 0f) {
            return;
        }
        bounceTimer = Math.max(0f, bounceTimer - tpf);
        float pitchAngle = (bounceTimer > 0f) ? FastMath.sin(bounceTimer * 35f) * 0.03f : 0f;
        Spatial root = activeVehicle.getModelRoot();
        root.setLocalRotation(new com.jme3.math.Quaternion().fromAngleAxis(pitchAngle, Vector3f.UNIT_X));
    }

    /**
     * Retire proprement le projecteur et l'émetteur de particules du stage.
     *
     * @param stageNode nœud racine du stage
     */
    public void cleanup(Node stageNode) {
        if (stageNode == null) {
            return;
        }
        if (selectionSpot != null) {
            stageNode.removeLight(selectionSpot);
            selectionSpot = null;
        }
        if (exhaustEmitter != null) {
            exhaustEmitter.killAllParticles();
            stageNode.detachChild(exhaustEmitter);
            exhaustEmitter = null;
        }
        activeVehicle = null;
    }
}
