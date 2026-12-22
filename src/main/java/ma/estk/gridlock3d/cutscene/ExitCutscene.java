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
import ma.estk.gridlock3d.scene.VehicleNode;
import ma.estk.gridlock3d.util.Constants;

/**
 * Cinématique de victoire (R5) : la voiture cible sort du parking par l'Est sur un {@link MotionPath},
 * la caméra la suit en poursuite, un fondu {@link FadeFilter} s'applique puis le rappel vers B est exécuté.
 * Couche : cinématique (aucune règle de jeu).
 * Concepts POO : encapsulation d'état et délégation de fin par {@link Runnable}.
 */
public class ExitCutscene {

    private static final float EXIT_DRIVE_DURATION = 2.6f;
    private static final float FADE_DURATION = 0.8f;
    private static final float EXIT_DISTANCE_X = 24.0f;

    private final SimpleApplication app;
    private final VehicleNode targetCarNode;
    private final Runnable onFinished;

    private MotionEvent motionEvent;
    private FilterPostProcessor postProcessor;
    private FadeFilter fadeFilter;
    private float elapsed = 0f;
    private boolean fadeStarted = false;
    private boolean finished = false;

    /**
     * Prépare la cinématique de sortie pour la voiture cible.
     *
     * @param app           application jME active
     * @param targetCarNode nœud 3D de la voiture rouge à faire sortir
     * @param onFinished    rappel exécuté à la fin du fondu (écran de résultat de B)
     */
    public ExitCutscene(SimpleApplication app, VehicleNode targetCarNode, Runnable onFinished) {
        this.app = app;
        this.targetCarNode = targetCarNode;
        this.onFinished = onFinished;
    }

    /**
     * Démarre immédiatement le trajet de sortie et configure le filtre de fondu.
     */
    public void start() {
        setupFadeFilter();
        MotionPath path = buildExitPath();
        this.motionEvent = new MotionEvent(targetCarNode, path, EXIT_DRIVE_DURATION, LoopMode.DontLoop);
        this.motionEvent.setDirectionType(MotionEvent.Direction.Path);
        targetCarNode.addControl(motionEvent);
        this.motionEvent.play();
    }

    private MotionPath buildExitPath() {
        Vector3f startPos = targetCarNode.getLocalTranslation().clone();
        float exitZ = startPos.z;
        MotionPath path = new MotionPath();
        path.addWayPoint(startPos);
        path.addWayPoint(new Vector3f(Constants.BOARD_WORLD_SIZE / 2.0f + 4.0f, 0f, exitZ));
        path.addWayPoint(new Vector3f(startPos.x + EXIT_DISTANCE_X, 0f, exitZ));
        path.setCurveTension(0.2f);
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
     * Met à jour la caméra de poursuite et déclenche le fondu puis le rappel final.
     *
     * @param tpf temps écoulé depuis la frame précédente (en secondes)
     */
    public void update(float tpf) {
        if (finished) {
            return;
        }
        elapsed += tpf;
        updateChaseCamera(tpf);

        if (!fadeStarted && elapsed >= EXIT_DRIVE_DURATION - FADE_DURATION) {
            fadeStarted = true;
            fadeFilter.fadeOut();
        }
        if (elapsed >= EXIT_DRIVE_DURATION + 0.1f) {
            finished = true;
            if (onFinished != null) {
                onFinished.run();
            }
        }
    }

    private void updateChaseCamera(float tpf) {
        Camera cam = app.getCamera();
        Vector3f carPos = targetCarNode.getLocalTranslation();
        Vector3f desiredCamPos = new Vector3f(carPos.x - 8.5f, Constants.CAM_MIN_HEIGHT + 2.5f, carPos.z + 5.5f);
        float alpha = FastMath.clamp(tpf * 4.5f, 0f, 1f);
        cam.setLocation(cam.getLocation().interpolateLocal(desiredCamPos, alpha));
        cam.lookAt(carPos.add(2.0f, 0.5f, 0f), Vector3f.UNIT_Y);
    }

    /**
     * Détache le {@link MotionEvent} et supprime le {@link FilterPostProcessor} pour éviter toute fuite.
     */
    public void cleanup() {
        if (motionEvent != null && targetCarNode != null) {
            motionEvent.stop();
            targetCarNode.removeControl(motionEvent);
            motionEvent = null;
        }
        if (postProcessor != null) {
            app.getViewPort().removeProcessor(postProcessor);
            postProcessor.cleanup();
            postProcessor = null;
        }
    }
}
