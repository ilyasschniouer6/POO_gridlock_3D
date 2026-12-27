package ma.estk.gridlock3d.cutscene;

import com.jme3.animation.LoopMode;
import com.jme3.app.SimpleApplication;
import com.jme3.cinematic.MotionPath;
import com.jme3.cinematic.events.MotionEvent;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.post.FilterPostProcessor;
import com.jme3.post.filters.FadeFilter;
import com.jme3.renderer.Camera;
import ma.estk.gridlock3d.scene.AmbientTraffic;
import ma.estk.gridlock3d.scene.VehicleNode;
import ma.estk.gridlock3d.util.Constants;

/**
 * Cinématique de victoire (R5) :
 * <ul>
 *   <li>En monde <b>Jardin</b> : la voiture cible sort tout droit par l'allée Est.</li>
 *   <li>En monde <b>Petite Ville</b> : la voiture cible sort par le portail Est, <b>s'arrête au bord
 *       du parking</b> (feux stop allumés), <b>attend que les deux voies du boulevard soient libres</b>
 *       via {@link AmbientTraffic#isEastMergeZoneClear(float)}, puis s'engage sur la voie d'asphalte
 *       droite ({@code x = 17,90 m}) sans collision avec le trafic ni avec les maisons.</li>
 * </ul>
 * Couche : cinématique (aucune règle de jeu).
 * Concepts POO : encapsulation d'état, machine à états ({@link Phase}) et délégation par {@link Runnable}.
 */
public class ExitCutscene {

    private enum Phase {
        GARDEN_EXIT,
        APPROACHING_EDGE,
        WAITING_FOR_TRAFFIC,
        MERGING_STREET,
        DONE
    }

    private static final float GARDEN_EXIT_DURATION = 3.80f;
    private static final float APPROACH_DURATION = 2.10f;
    private static final float MIN_STOP_WAIT_SEC = 0.85f;
    private static final float MAX_STOP_WAIT_SEC = 7.50f;
    private static final float MERGE_DRIVE_DURATION = 5.40f;
    private static final float FADE_DURATION = 0.90f;
    private static final float GARDEN_EXIT_DISTANCE_X = 24.0f;

    // Aligné exactement sur le bord du parking et la voie extérieure droite de AmbientTraffic / TownTheme
    private static final float PARKING_STOP_X = 12.2f;
    private static final float TOWN_LANE_OUTER = 17.90f;
    private static final float TOWN_ROAD_Y = 0.17f;
    // Zone libre (parking + boulevard) : les façades des immeubles commencent à ±19,66 m
    private static final float TOWN_SAFE_CAM_HALF = 17.4f;

    private final SimpleApplication app;
    private final VehicleNode targetCarNode;
    private final boolean townWorld;
    private final AmbientTraffic ambientTraffic;
    private final Runnable onFinished;

    private Phase phase = Phase.DONE;
    private MotionEvent motionEvent;
    private FilterPostProcessor postProcessor;
    private FadeFilter fadeFilter;
    private float phaseElapsed = 0f;
    private float exitZ = -1.0f;
    private boolean fadeStarted = false;
    private boolean finished = false;

    /**
     * Prépare la cinématique de sortie par défaut (trajectoire droite Jardin).
     *
     * @param app           application jME active
     * @param targetCarNode nœud 3D de la voiture rouge à faire sortir
     * @param onFinished    rappel exécuté à la fin du fondu (écran de résultat de B)
     */
    public ExitCutscene(SimpleApplication app, VehicleNode targetCarNode, Runnable onFinished) {
        this(app, targetCarNode, false, null, onFinished);
    }

    /**
     * Prépare la cinématique de sortie adaptée au monde actif (sans détection trafic).
     *
     * @param app           application jME active
     * @param targetCarNode nœud 3D de la voiture rouge à faire sortir
     * @param townWorld     {@code true} pour suivre la chaussée du boulevard en mode Ville
     * @param onFinished    rappel exécuté à la fin du fondu (écran de résultat de B)
     */
    public ExitCutscene(SimpleApplication app, VehicleNode targetCarNode, boolean townWorld, Runnable onFinished) {
        this(app, targetCarNode, townWorld, null, onFinished);
    }

    /**
     * Prépare la cinématique de sortie avec arrêt au bord du parking et cédez-le-passage réel en Ville.
     *
     * @param app            application jME active
     * @param targetCarNode  nœud 3D de la voiture rouge à faire sortir
     * @param townWorld      {@code true} pour suivre la chaussée du boulevard en mode Ville
     * @param ambientTraffic trafic d'ambiance vérifié avant de s'engager (peut être {@code null})
     * @param onFinished     rappel exécuté à la fin du fondu (écran de résultat de B)
     */
    public ExitCutscene(SimpleApplication app, VehicleNode targetCarNode, boolean townWorld,
                        AmbientTraffic ambientTraffic, Runnable onFinished) {
        this.app = app;
        this.targetCarNode = targetCarNode;
        this.townWorld = townWorld;
        this.ambientTraffic = ambientTraffic;
        this.onFinished = onFinished;
    }

    /**
     * Démarre immédiatement la cinématique et configure le filtre de fondu.
     */
    public void start() {
        this.exitZ = targetCarNode.getLocalTranslation().z;
        targetCarNode.setSelected(true);
        targetCarNode.setBraking(false);
        setupFadeFilter();

        if (townWorld) {
            this.phase = Phase.APPROACHING_EDGE;
            this.phaseElapsed = 0f;
            playPath(buildTownApproachPath(), APPROACH_DURATION);
        } else {
            this.phase = Phase.GARDEN_EXIT;
            this.phaseElapsed = 0f;
            playPath(buildGardenExitPath(), GARDEN_EXIT_DURATION);
        }
    }

    private void playPath(MotionPath path, float durationSec) {
        stopCurrentMotion();
        this.motionEvent = new MotionEvent(targetCarNode, path, durationSec, LoopMode.DontLoop);
        this.motionEvent.setDirectionType(MotionEvent.Direction.Path);
        targetCarNode.addControl(motionEvent);
        this.motionEvent.play();
    }

    private void stopCurrentMotion() {
        if (motionEvent != null && targetCarNode != null) {
            motionEvent.stop();
            targetCarNode.removeControl(motionEvent);
            motionEvent = null;
        }
    }

    private MotionPath buildGardenExitPath() {
        Vector3f startPos = targetCarNode.getLocalTranslation().clone();
        float exitY = startPos.y;
        float gateX = Math.max(startPos.x + 2.0f, Constants.BOARD_WORLD_SIZE / 2.0f + 4.0f);
        float endX = Math.max(gateX + 14.0f, startPos.x + GARDEN_EXIT_DISTANCE_X);

        MotionPath path = new MotionPath();
        path.addWayPoint(new Vector3f(startPos.x, exitY, exitZ));
        path.addWayPoint(new Vector3f(gateX, exitY, exitZ));
        path.addWayPoint(new Vector3f(endX, exitY, exitZ));
        path.setCurveTension(0.0f);
        return path;
    }

    /** Phase 1 (Ville) : sort du parking et s'avance prudemment jusqu'au bord du trottoir. */
    private MotionPath buildTownApproachPath() {
        Vector3f startPos = targetCarNode.getLocalTranslation().clone();
        MotionPath path = new MotionPath();
        path.addWayPoint(new Vector3f(startPos.x, startPos.y, exitZ));
        path.addWayPoint(new Vector3f(9.2f, 0.02f, exitZ));
        path.addWayPoint(new Vector3f(PARKING_STOP_X, 0.05f, exitZ));
        path.setCurveTension(0.0f);
        return path;
    }

    /** Phase 3 (Ville) : s'insère sur la voie droite du boulevard Est et file vers le Sud/Ouest. */
    private MotionPath buildTownStreetMergePath() {
        Vector3f stopPos = targetCarNode.getLocalTranslation().clone();
        MotionPath path = new MotionPath();
        path.addWayPoint(new Vector3f(stopPos.x, stopPos.y, exitZ));
        path.addWayPoint(new Vector3f(15.6f, TOWN_ROAD_Y, exitZ + 0.55f));
        path.addWayPoint(new Vector3f(TOWN_LANE_OUTER, TOWN_ROAD_Y, exitZ + 3.6f));
        path.addWayPoint(new Vector3f(TOWN_LANE_OUTER, TOWN_ROAD_Y, 8.8f));
        path.addWayPoint(new Vector3f(TOWN_LANE_OUTER, TOWN_ROAD_Y, 14.5f));
        path.addWayPoint(new Vector3f(16.6f, TOWN_ROAD_Y, 17.3f));
        path.addWayPoint(new Vector3f(13.0f, TOWN_ROAD_Y, TOWN_LANE_OUTER));
        path.addWayPoint(new Vector3f(6.0f, TOWN_ROAD_Y, TOWN_LANE_OUTER));
        path.setCurveTension(0.28f);
        return path;
    }

    private void setupFadeFilter() {
        this.postProcessor = new FilterPostProcessor(app.getAssetManager());
        this.postProcessor.setNumSamples(Constants.MSAA_SAMPLES);
        this.fadeFilter = new FadeFilter(FADE_DURATION);
        this.fadeFilter.setValue(1.0f);
        this.postProcessor.addFilter(fadeFilter);
        app.getViewPort().addProcessor(postProcessor);
    }

    /**
     * Met à jour la machine à états (sortie → arrêt cédez-le-passage → insertion → fondu).
     *
     * @param tpf temps écoulé depuis la frame précédente (en secondes)
     */
    public void update(float tpf) {
        if (finished) {
            return;
        }
        phaseElapsed += Math.min(tpf, 0.05f);
        updateChaseCamera(tpf);

        switch (phase) {
            case GARDEN_EXIT -> updateTimedFinalPhase(GARDEN_EXIT_DURATION);
            case APPROACHING_EDGE -> {
                if (phaseElapsed >= APPROACH_DURATION - 0.35f) {
                    targetCarNode.setBraking(true);
                }
                if (phaseElapsed >= APPROACH_DURATION) {
                    stopCurrentMotion();
                    targetCarNode.setBraking(true);
                    this.phase = Phase.WAITING_FOR_TRAFFIC;
                    this.phaseElapsed = 0f;
                }
            }
            case WAITING_FOR_TRAFFIC -> {
                boolean roadClear = (ambientTraffic == null) || ambientTraffic.isEastMergeZoneClear(exitZ);
                boolean readyToMerge = (phaseElapsed >= MIN_STOP_WAIT_SEC && roadClear)
                        || (phaseElapsed >= MAX_STOP_WAIT_SEC);
                if (readyToMerge) {
                    targetCarNode.setBraking(false);
                    this.phase = Phase.MERGING_STREET;
                    this.phaseElapsed = 0f;
                    playPath(buildTownStreetMergePath(), MERGE_DRIVE_DURATION);
                }
            }
            case MERGING_STREET -> updateTimedFinalPhase(MERGE_DRIVE_DURATION);
            case DONE -> { }
        }
    }

    private void updateTimedFinalPhase(float phaseDuration) {
        if (!fadeStarted && phaseElapsed >= phaseDuration - FADE_DURATION) {
            fadeStarted = true;
            fadeFilter.fadeOut();
        }
        if (phaseElapsed >= phaseDuration + 0.1f) {
            this.phase = Phase.DONE;
            this.finished = true;
            if (onFinished != null) {
                onFinished.run();
            }
        }
    }

    private void updateChaseCamera(float tpf) {
        Camera cam = app.getCamera();
        Vector3f carPos = targetCarNode.getLocalTranslation();
        Vector3f forward = targetCarNode.getLocalRotation().mult(Vector3f.UNIT_Z).normalizeLocal();
        Vector3f side = new Vector3f(-forward.z, 0f, forward.x).normalizeLocal();

        float backDist = townWorld ? 7.6f : 8.5f;
        float camHeight = townWorld ? 6.6f : (Constants.CAM_MIN_HEIGHT + 3.2f);
        // En mode Ville, place la caméra du côté intérieur (vers le parking dégagé) plutôt que côté immeubles
        float sideOffset = townWorld ? 2.6f : 3.2f;

        Vector3f desiredCamPos = new Vector3f(
                carPos.x - forward.x * backDist + side.x * sideOffset,
                Math.max(Constants.CAM_MIN_HEIGHT + 2.2f, camHeight),
                carPos.z - forward.z * backDist + side.z * sideOffset
        );
        if (townWorld) {
            // Sécurité anti-collision : impossible pour la caméra d'entrer dans un immeuble (±19,66 m)
            desiredCamPos.x = FastMath.clamp(desiredCamPos.x, -TOWN_SAFE_CAM_HALF, TOWN_SAFE_CAM_HALF);
            desiredCamPos.z = FastMath.clamp(desiredCamPos.z, -TOWN_SAFE_CAM_HALF, TOWN_SAFE_CAM_HALF);
        }

        float alpha = FastMath.clamp(tpf * 3.8f, 0f, 1f);
        Vector3f nextPos = cam.getLocation().clone().interpolateLocal(desiredCamPos, alpha);
        if (townWorld) {
            nextPos.x = FastMath.clamp(nextPos.x, -TOWN_SAFE_CAM_HALF, TOWN_SAFE_CAM_HALF);
            nextPos.z = FastMath.clamp(nextPos.z, -TOWN_SAFE_CAM_HALF, TOWN_SAFE_CAM_HALF);
        }
        cam.setLocation(nextPos);

        float lookDist = (phase == Phase.WAITING_FOR_TRAFFIC) ? 5.2f : 3.0f;
        Vector3f lookAhead = new Vector3f(
                carPos.x + forward.x * lookDist,
                carPos.y + 0.7f,
                carPos.z + forward.z * lookDist
        );
        cam.lookAt(lookAhead, Vector3f.UNIT_Y);
    }

    /**
     * Détache le {@link MotionEvent} et supprime le {@link FilterPostProcessor} pour éviter toute fuite.
     */
    public void cleanup() {
        stopCurrentMotion();
        if (postProcessor != null) {
            app.getViewPort().removeProcessor(postProcessor);
            postProcessor.cleanup();
            postProcessor = null;
        }
    }
}
