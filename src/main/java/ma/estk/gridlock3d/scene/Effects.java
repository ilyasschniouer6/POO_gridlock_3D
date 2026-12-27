package ma.estk.gridlock3d.scene;

import com.jme3.asset.AssetManager;
import com.jme3.effect.ParticleEmitter;
import com.jme3.effect.ParticleMesh;
import com.jme3.light.SpotLight;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import ma.estk.gridlock3d.util.Constants;

/**
 * Effets visuels réalistes sur le véhicule actif : phares projetés ({@link SpotLight} vers l'avant),
 * séquence d'allumage moteur (vibration + flash des phares), fumée d'échappement à l'arrière et
 * léger rebond de suspension à l'arrêt. Désactivables en qualité {@link Quality#LOW}.
 * Couche : scène 3D (aucun import de {@code model/}).
 * Concept POO : encapsulation d'effets indépendants de la logique du jeu.
 */
public class Effects {

    private static final float IGNITION_DURATION = 0.36f;

    private final AssetManager assetManager;
    private final boolean enabled;

    private SpotLight headlightSpotL;
    private SpotLight headlightSpotR;
    private ParticleEmitter exhaustEmitter;
    private VehicleNode activeVehicle;
    private float bounceTimer = 0f;
    private float ignitionTimer = 0f;

    /**
     * Crée le gestionnaire d'effets selon le niveau de qualité choisi.
     *
     * @param assetManager gestionnaire d'assets jME
     * @param quality      préréglage graphique (effets complets dès {@link Quality#MEDIUM})
     */
    public Effects(AssetManager assetManager, Quality quality) {
        this.assetManager = assetManager;
        this.enabled = (quality != Quality.LOW);
    }

    /**
     * Initialise les deux projecteurs de phares avant et la fumée d'échappement arrière.
     *
     * @param stageNode nœud racine du stage
     */
    public void attach(Node stageNode) {
        if (!enabled) {
            return;
        }
        this.headlightSpotL = createHeadlightSpot();
        this.headlightSpotR = createHeadlightSpot();
        stageNode.addLight(headlightSpotL);
        stageNode.addLight(headlightSpotR);
        setupExhaustEmitter(stageNode);
    }

    private SpotLight createHeadlightSpot() {
        SpotLight spot = new SpotLight();
        // Éteint au départ (couleur noire = aucune lumière projetée)
        spot.setColor(ColorRGBA.Black);
        spot.setSpotRange(18f);
        spot.setSpotInnerAngle(16f * FastMath.DEG_TO_RAD);
        spot.setSpotOuterAngle(32f * FastMath.DEG_TO_RAD);
        spot.setDirection(new Vector3f(0f, -0.18f, 1f).normalizeLocal());
        spot.setPosition(new Vector3f(0f, -50f, 0f));
        return spot;
    }

    private void setupExhaustEmitter(Node stageNode) {
        this.exhaustEmitter = new ParticleEmitter("ExhaustSmoke", ParticleMesh.Type.Triangle, 40);
        Material mat = new Material(assetManager, "Common/MatDefs/Misc/Particle.j3md");
        try {
            mat.setTexture("Texture", assetManager.loadTexture(Constants.FX_SMOKE_TEX));
        } catch (Exception ignored) {
            // Repli discret si smoke.png absent
        }
        exhaustEmitter.setMaterial(mat);
        exhaustEmitter.setImagesX(1);
        exhaustEmitter.setImagesY(1);
        exhaustEmitter.setInWorldSpace(true);
        exhaustEmitter.setStartColor(new ColorRGBA(0.86f, 0.87f, 0.90f, 0.52f));
        exhaustEmitter.setEndColor(new ColorRGBA(0.92f, 0.93f, 0.96f, 0.0f));
        exhaustEmitter.setStartSize(0.14f);
        exhaustEmitter.setEndSize(0.76f);
        exhaustEmitter.setLowLife(0.55f);
        exhaustEmitter.setHighLife(1.05f);
        exhaustEmitter.setRotateSpeed(1.35f);
        exhaustEmitter.setRandomAngle(true);
        exhaustEmitter.getParticleInfluencer().setInitialVelocity(new Vector3f(0f, 0.45f, -0.95f));
        exhaustEmitter.getParticleInfluencer().setVelocityVariation(0.28f);
        exhaustEmitter.setGravity(0f, -0.35f, 0f);
        exhaustEmitter.setParticlesPerSec(0f);
        stageNode.attachChild(exhaustEmitter);
    }

    /**
     * Déclenche la mise en route visuelle du véhicule sélectionné (flash phares, vibration moteur, fumée).
     *
     * @param vehicle véhicule sélectionné (ou {@code null} pour tout couper)
     */
    public void onVehicleSelected(VehicleNode vehicle) {
        if (this.activeVehicle != null && this.activeVehicle != vehicle) {
            this.activeVehicle.getModelRoot().setLocalRotation(Quaternion.IDENTITY);
        }
        this.activeVehicle = vehicle;
        this.ignitionTimer = (vehicle != null) ? IGNITION_DURATION : 0f;
        this.bounceTimer = (vehicle != null) ? 0.24f : 0f;

        if (!enabled) {
            if (vehicle != null) {
                vehicle.setLightIntensity(1f);
            }
            return;
        }
        if (exhaustEmitter != null) {
            exhaustEmitter.setParticlesPerSec(vehicle != null ? 16f : 0f);
        }
        if (vehicle == null) {
            turnOffHeadlightSpots();
        }
    }

    private void turnOffHeadlightSpots() {
        if (headlightSpotL != null) {
            headlightSpotL.setColor(ColorRGBA.Black);
        }
        if (headlightSpotR != null) {
            headlightSpotR.setColor(ColorRGBA.Black);
        }
    }

    /**
     * Déclenche un léger rebond de suspension sur le véhicule actif à l'arrêt.
     */
    public void triggerSuspensionBounce() {
        if (enabled && activeVehicle != null) {
            this.bounceTimer = 0.26f;
        }
    }

    /**
     * Met à jour les phares projetés, l'animation d'allumage, la fumée arrière et la suspension.
     *
     * @param tpf temps écoulé depuis la dernière frame
     */
    public void update(float tpf) {
        if (activeVehicle == null) {
            return;
        }
        float intensity = updateIgnition(tpf);
        activeVehicle.setLightIntensity(intensity);

        if (!enabled) {
            return;
        }
        if (exhaustEmitter != null) {
            // Bouffée dense au démarrage, puis ralenti réaliste doux ensuite
            exhaustEmitter.setParticlesPerSec(ignitionTimer > 0f ? 18f : 7f);
        }
        updateHeadlightSpots(intensity);
        updateRearExhaust();
        updateBounce(tpf);
    }

    private float updateIgnition(float tpf) {
        if (ignitionTimer <= 0f) {
            return 1.0f;
        }
        ignitionTimer = Math.max(0f, ignitionTimer - tpf);
        float progress = 1.0f - (ignitionTimer / IGNITION_DURATION);
        // Légère impulsion réaliste à l'allumage : 0.3 -> 1.0 -> 0.72 -> 1.0
        if (progress < 0.30f) {
            return 0.35f + (progress / 0.30f) * 0.65f;
        }
        if (progress < 0.50f) {
            return 0.72f;
        }
        return FastMath.clamp(0.72f + ((progress - 0.50f) / 0.50f) * 0.28f, 0f, 1f);
    }

    private void updateHeadlightSpots(float intensity) {
        if (headlightSpotL == null || headlightSpotR == null) {
            return;
        }
        Quaternion rot = activeVehicle.getLocalRotation();
        Vector3f basePos = activeVehicle.getLocalTranslation();
        Vector3f front = activeVehicle.getFrontLocalPos();
        Vector3f forward = rot.mult(Vector3f.UNIT_Z).normalizeLocal();
        Vector3f beamDir = new Vector3f(forward.x, -0.18f, forward.z).normalizeLocal();

        Vector3f leftWorld = basePos.add(rot.mult(new Vector3f(-0.42f, front.y, front.z)));
        Vector3f rightWorld = basePos.add(rot.mult(new Vector3f(0.42f, front.y, front.z)));
        ColorRGBA glow = new ColorRGBA(1.0f, 0.97f, 0.82f, 1f).mult(5.5f * intensity);

        headlightSpotL.setPosition(leftWorld);
        headlightSpotL.setDirection(beamDir);
        headlightSpotL.setColor(glow);

        headlightSpotR.setPosition(rightWorld);
        headlightSpotR.setDirection(beamDir);
        headlightSpotR.setColor(glow);
    }

    private void updateRearExhaust() {
        if (exhaustEmitter == null) {
            return;
        }
        Quaternion rot = activeVehicle.getLocalRotation();
        Vector3f basePos = activeVehicle.getLocalTranslation();
        Vector3f rear = activeVehicle.getRearLocalPos();
        Vector3f exhaustPos = basePos.add(rot.mult(new Vector3f(0.28f, rear.y, rear.z)));
        Vector3f backwardVel = rot.mult(new Vector3f(0f, 0.35f, -0.95f));

        exhaustEmitter.setLocalTranslation(exhaustPos);
        exhaustEmitter.getParticleInfluencer().setInitialVelocity(backwardVel);
    }

    private void updateBounce(float tpf) {
        if (bounceTimer <= 0f) {
            return;
        }
        bounceTimer = Math.max(0f, bounceTimer - tpf);
        float pitchAngle = (bounceTimer > 0f) ? FastMath.sin(bounceTimer * 38f) * 0.025f : 0f;
        activeVehicle.getModelRoot().setLocalRotation(
                new Quaternion().fromAngleAxis(pitchAngle, Vector3f.UNIT_X));
    }

    /**
     * Retire proprement les phares projetés et l'émetteur de particules du stage.
     *
     * @param stageNode nœud racine du stage
     */
    public void cleanup(Node stageNode) {
        if (stageNode == null) {
            return;
        }
        if (headlightSpotL != null) {
            stageNode.removeLight(headlightSpotL);
            headlightSpotL = null;
        }
        if (headlightSpotR != null) {
            stageNode.removeLight(headlightSpotR);
            headlightSpotR = null;
        }
        if (exhaustEmitter != null) {
            exhaustEmitter.killAllParticles();
            stageNode.detachChild(exhaustEmitter);
            exhaustEmitter = null;
        }
        activeVehicle = null;
    }
}
