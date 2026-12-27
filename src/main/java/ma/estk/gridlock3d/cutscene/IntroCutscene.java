package ma.estk.gridlock3d.cutscene;

import com.jme3.app.SimpleApplication;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.post.FilterPostProcessor;
import com.jme3.post.filters.FadeFilter;
import com.jme3.renderer.Camera;
import ma.estk.gridlock3d.util.Constants;

/**
 * Cinématique d'introduction d'un niveau : la caméra plonge depuis le milieu du ciel
 * avec un grand travelling circulaire qui révèle tout le monde (Jardin ou Petite Ville),
 * puis atterrit en douceur exactement sur la vue par défaut du joueur.
 * Couche : cinématique (Membre C — aucune logique métier).
 * Concepts POO : encapsulation de l'animation et délégation par {@link Runnable}.
 */
public class IntroCutscene implements ActionListener {

    private static final float DURATION = 3.8f;
    private static final float FADE_IN_DURATION = 0.85f;
    private static final float DEFAULT_FOV_DEG = 45f;
    private static final float SKY_FOV_DEG = 52f;

    private static final String MAP_SKIP_KEY = "IntroSkipKey";
    private static final String MAP_SKIP_CLICK = "IntroSkipClick";

    private final SimpleApplication app;
    private final Camera camera;
    private final InputManager inputManager;
    private final Vector3f targetCenter = new Vector3f(0f, 0.9f, 0f);
    private final Runnable onFinished;

    private final float endYawRad;
    private final float endPitchRad;
    private final float endDist;
    private final float startYawRad;

    private FilterPostProcessor postProcessor;
    private FadeFilter fadeFilter;
    private float elapsed = 0f;
    private boolean started = false;
    private boolean finished = false;
    private boolean skipRegistered = false;
    private float aspect = 16f / 9f;
    private float nearPlane = 0.5f;
    private float farPlane = 1000f;

    /**
     * Crée la cinématique d'entrée depuis le ciel vers la pose par défaut de la caméra.
     *
     * @param app        application jME active
     * @param onFinished rappel exécuté dès la fin (ou au saut) de la cinématique
     */
    public IntroCutscene(SimpleApplication app, Runnable onFinished) {
        this.app = app;
        this.camera = app.getCamera();
        this.inputManager = app.getInputManager();
        this.onFinished = onFinished;

        this.endYawRad = Constants.CAM_DEFAULT_YAW_DEG * FastMath.DEG_TO_RAD;
        this.endPitchRad = Constants.CAM_DEFAULT_PITCH_DEG * FastMath.DEG_TO_RAD;
        this.endDist = Constants.CAM_DEFAULT_DIST;
        // Arc cinématique fluide de 155° à l'intérieur du décor (ne montre jamais les bords de la map)
        this.startYawRad = this.endYawRad - 155f * FastMath.DEG_TO_RAD;
    }

    /**
     * Démarre la plongée depuis le ciel avec fondu d'ouverture et possibilité de passer (Espace/Entrée/Clic).
     */
    public void start() {
        if (started) {
            return;
        }
        started = true;
        elapsed = 0f;
        finished = false;

        this.aspect = (float) camera.getWidth() / Math.max(1f, camera.getHeight());
        this.nearPlane = camera.getFrustumNear();
        this.farPlane = camera.getFrustumFar();

        setupFadeIn();
        registerSkipInputs();
        applyFrame(0f);
    }

    private void setupFadeIn() {
        this.postProcessor = new FilterPostProcessor(app.getAssetManager());
        this.postProcessor.setNumSamples(Constants.MSAA_SAMPLES);
        this.fadeFilter = new FadeFilter(FADE_IN_DURATION);
        this.fadeFilter.setValue(0.0f);
        this.postProcessor.addFilter(fadeFilter);
        app.getViewPort().addProcessor(postProcessor);
        this.fadeFilter.fadeIn();
    }

    private void registerSkipInputs() {
        if (skipRegistered) {
            return;
        }
        inputManager.addMapping(MAP_SKIP_KEY,
                new KeyTrigger(KeyInput.KEY_SPACE),
                new KeyTrigger(KeyInput.KEY_RETURN));
        inputManager.addMapping(MAP_SKIP_CLICK,
                new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        inputManager.addListener(this, MAP_SKIP_KEY, MAP_SKIP_CLICK);
        skipRegistered = true;
    }

    /**
     * Fait avancer l'animation à chaque frame jusqu'à l'atterrissage exact sur la caméra de jeu.
     *
     * @param tpf temps écoulé depuis la dernière frame (en secondes)
     */
    public void update(float tpf) {
        if (!started || finished) {
            return;
        }
        elapsed += Math.min(tpf, 0.05f);
        float t = FastMath.clamp(elapsed / DURATION, 0f, 1f);
        applyFrame(t);

        if (t >= 1f) {
            complete();
        }
    }

    private void applyFrame(float t) {
        // Courbes d'accélération douces distinctes pour la plongée, l'arc et la visée
        float orbitT = easeInOutCubic(t);
        float heightT = easeOutExpo(FastMath.clamp(t * 1.12f, 0f, 1f));
        float distT = easeInOutSine(t);
        float fovT = easeInOutCubic(FastMath.clamp(t * 1.15f, 0f, 1f));

        // Phase ciel -> monde : reste toujours à l'intérieur de la ceinture d'arbres/immeubles
        float endY = targetCenter.y + endDist * FastMath.sin(endPitchRad);
        float endHoriz = endDist * FastMath.cos(endPitchRad);

        float camYaw = FastMath.interpolateLinear(orbitT, startYawRad, endYawRad);
        float camHoriz = FastMath.interpolateLinear(distT, 23f, endHoriz);
        float camY = FastMath.interpolateLinear(heightT, 26f, endY);

        // Légère ondulation douce au milieu du vol pour révéler le ciel et l'horizon
        float swoopWave = FastMath.sin(t * FastMath.PI) * 2.5f * (1f - t);
        camY = Math.max(Constants.CAM_MIN_HEIGHT + 1.5f, camY + swoopWave);

        float camX = targetCenter.x + camHoriz * FastMath.sin(camYaw);
        float camZ = targetCenter.z + camHoriz * FastMath.cos(camYaw);
        camera.setLocation(new Vector3f(camX, camY, camZ));

        // Départ le regard tourné vers le ciel et l'horizon boisé/urbain, puis descente vers le parking
        float lookProgress = easeInOutCubic(FastMath.clamp((t - 0.05f) / 0.85f, 0f, 1f));
        Vector3f skyLookAhead = new Vector3f(
                -FastMath.sin(camYaw) * 28f,
                camY + 4.5f,
                -FastMath.cos(camYaw) * 28f
        );
        Vector3f lookAt = new Vector3f().interpolateLocal(skyLookAhead, targetCenter, lookProgress);
        // Léger roulis dynamique (bank) qui s'annule proprement à l'atterrissage
        float rollAngle = FastMath.sin(t * FastMath.PI) * 0.055f * (1f - t);
        Vector3f upVec = new Vector3f(
                FastMath.sin(rollAngle),
                FastMath.cos(rollAngle),
                0f
        ).normalizeLocal();
        camera.lookAt(lookAt, upVec);

        // Effet grand-angle discret (52°) dans le ciel qui se resserre naturellement sur 45° au sol
        float currentFov = FastMath.interpolateLinear(fovT, SKY_FOV_DEG, DEFAULT_FOV_DEG);
        camera.setFrustumPerspective(currentFov, aspect, nearPlane, farPlane);
    }

    /**
     * Permet au joueur de passer immédiatement l'introduction pour commencer à jouer.
     */
    public void skip() {
        if (started && !finished) {
            applyFrame(1f);
            complete();
        }
    }

    private void complete() {
        if (finished) {
            return;
        }
        finished = true;
        camera.setFrustumPerspective(DEFAULT_FOV_DEG, aspect, nearPlane, farPlane);
        cleanup();
        if (onFinished != null) {
            onFinished.run();
        }
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        if (!isPressed || finished || elapsed < 0.35f) {
            return;
        }
        if (MAP_SKIP_KEY.equals(name) || MAP_SKIP_CLICK.equals(name)) {
            skip();
        }
    }

    private float easeInOutCubic(float x) {
        return x < 0.5f
                ? 4f * x * x * x
                : 1f - FastMath.pow(-2f * x + 2f, 3f) / 2f;
    }

    private float easeOutExpo(float x) {
        return x >= 1f ? 1f : 1f - FastMath.pow(2f, -7.5f * x);
    }

    private float easeInOutSine(float x) {
        return -(FastMath.cos(FastMath.PI * x) - 1f) * 0.5f;
    }

    /** @return {@code true} si la cinématique d'entrée est terminée */
    public boolean isFinished() {
        return finished;
    }

    /**
     * Libère les écouteurs clavier/souris, le filtre de fondu et restaure le champ de vision par défaut.
     */
    public void cleanup() {
        if (skipRegistered) {
            if (inputManager.hasMapping(MAP_SKIP_KEY)) {
                inputManager.deleteMapping(MAP_SKIP_KEY);
            }
            if (inputManager.hasMapping(MAP_SKIP_CLICK)) {
                inputManager.deleteMapping(MAP_SKIP_CLICK);
            }
            inputManager.removeListener(this);
            skipRegistered = false;
        }
        if (postProcessor != null) {
            app.getViewPort().removeProcessor(postProcessor);
            postProcessor.cleanup();
            postProcessor = null;
            fadeFilter = null;
        }
        // Sécurité FOV par défaut si interrompu en plein vol
        if (camera != null && aspect > 0f) {
            camera.setFrustumPerspective(DEFAULT_FOV_DEG, aspect, nearPlane, farPlane);
        }
    }
}
