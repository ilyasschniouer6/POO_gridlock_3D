package ma.estk.gridlock3d.control;

import com.jme3.app.SimpleApplication;
import com.jme3.app.state.ScreenshotAppState;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.AnalogListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseAxisTrigger;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import ma.estk.gridlock3d.util.Constants;

/**
 * Contrôleur de caméra orbitale autour du centre du parking : orbite (clic droit), zoom (molette),
 * vue du dessus (touche V) et travelling d'introduction, sans jamais passer sous le sol.
 * Couche : contrôleur 3D.
 * Concepts POO : encapsulation des cibles interpolées et des bornes de sécurité.
 */
public class CameraController implements ActionListener, AnalogListener {

    private static final String MAP_ORBIT_TOGGLE = "CamOrbitToggle";
    private static final String MAP_ORBIT_LEFT = "CamOrbitLeft";
    private static final String MAP_ORBIT_RIGHT = "CamOrbitRight";
    private static final String MAP_ORBIT_UP = "CamOrbitUp";
    private static final String MAP_ORBIT_DOWN = "CamOrbitDown";
    private static final String MAP_ZOOM_IN = "CamZoomIn";
    private static final String MAP_ZOOM_OUT = "CamZoomOut";
    private static final String MAP_TOP_VIEW = "CamTopView";
    private static final String MAP_SKY_VIEW = "CamSkyView";
    private static final String MAP_PITCH_UP_KEY = "CamPitchUpKey";
    private static final String MAP_PITCH_DOWN_KEY = "CamPitchDownKey";
    private static final String MAP_SCREENSHOT = "CamDebugScreenshot";

    private static final float ORBIT_SENSITIVITY = 2.4f;
    private static final float KEY_PITCH_SENSITIVITY = 1.2f;
    private static final float ZOOM_STEP = 1.8f;
    private static final float HORIZON_PITCH_RAD = 4.0f * FastMath.DEG_TO_RAD;
    private static final float TOWN_SAFE_HALF = 17.6f;
    private static final float TOWN_ROOF_CLEAR_Y = 13.8f;

    // POO : encapsulation — l'état sphérique et les bornes sont entièrement privés
    private final Camera camera;
    private final InputManager inputManager;
    private final Vector3f target = new Vector3f(0f, 0.9f, 0f);

    private float yaw;
    private float pitch;
    private float distance;
    private float targetYaw;
    private float targetPitch;
    private float targetDistance;

    private boolean enabled = true;
    private boolean urbanBoundsEnabled = false;
    private boolean orbiting = false;
    private boolean topViewActive = false;
    private boolean skyViewActive = false;
    private float savedPitchBeforeTop;
    private float savedPitchBeforeSky;
    private float introElapsed = 0f;
    private boolean introPlaying = true;
    private ScreenshotAppState screenshotState;

    /**
     * Crée et enregistre les contrôles de caméra orbitale sur l'application.
     *
     * @param app application jMonkeyEngine active
     */
    public CameraController(SimpleApplication app) {
        this.camera = app.getCamera();
        this.inputManager = app.getInputManager();
        app.getFlyByCamera().setEnabled(false);
        this.inputManager.setCursorVisible(true);

        resetToDefault();
        registerInputs();
        setupScreenshots(app);
        applyCameraTransform();
    }

    private void resetToDefault() {
        this.targetYaw = Constants.CAM_DEFAULT_YAW_DEG * FastMath.DEG_TO_RAD;
        this.targetPitch = Constants.CAM_DEFAULT_PITCH_DEG * FastMath.DEG_TO_RAD;
        this.targetDistance = Constants.CAM_DEFAULT_DIST;
        this.yaw = this.targetYaw - 0.6f;
        this.pitch = this.targetPitch;
        this.distance = this.targetDistance + 4.0f;
        this.savedPitchBeforeTop = this.targetPitch;
    }

    private void registerInputs() {
        inputManager.addMapping(MAP_ORBIT_TOGGLE, new MouseButtonTrigger(MouseInput.BUTTON_RIGHT));
        inputManager.addMapping(MAP_ORBIT_LEFT, new MouseAxisTrigger(MouseInput.AXIS_X, true));
        inputManager.addMapping(MAP_ORBIT_RIGHT, new MouseAxisTrigger(MouseInput.AXIS_X, false));
        inputManager.addMapping(MAP_ORBIT_UP, new MouseAxisTrigger(MouseInput.AXIS_Y, false));
        inputManager.addMapping(MAP_ORBIT_DOWN, new MouseAxisTrigger(MouseInput.AXIS_Y, true));
        inputManager.addMapping(MAP_ZOOM_IN, new MouseAxisTrigger(MouseInput.AXIS_WHEEL, false));
        inputManager.addMapping(MAP_ZOOM_OUT, new MouseAxisTrigger(MouseInput.AXIS_WHEEL, true));
        inputManager.addMapping(MAP_TOP_VIEW, new KeyTrigger(KeyInput.KEY_V));
        inputManager.addMapping(MAP_SKY_VIEW, new KeyTrigger(KeyInput.KEY_C));
        inputManager.addMapping(MAP_PITCH_UP_KEY, new KeyTrigger(KeyInput.KEY_PGUP));
        inputManager.addMapping(MAP_PITCH_DOWN_KEY, new KeyTrigger(KeyInput.KEY_PGDN));
        inputManager.addMapping(MAP_SCREENSHOT, new KeyTrigger(KeyInput.KEY_F12));

        inputManager.addListener(this, MAP_ORBIT_TOGGLE, MAP_TOP_VIEW, MAP_SKY_VIEW, MAP_SCREENSHOT);
        inputManager.addListener(this, MAP_ORBIT_LEFT, MAP_ORBIT_RIGHT, MAP_ORBIT_UP,
                MAP_ORBIT_DOWN, MAP_PITCH_UP_KEY, MAP_PITCH_DOWN_KEY, MAP_ZOOM_IN, MAP_ZOOM_OUT);
    }

    private void setupScreenshots(SimpleApplication app) {
        java.io.File dir = new java.io.File(Constants.CAPTURE_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        this.screenshotState = new ScreenshotAppState(Constants.CAPTURE_DIR);
        app.getStateManager().attach(screenshotState);
    }

    /**
     * Force immédiatement une pose sphérique précise (utile pour les captures de debug).
     *
     * @param yawDeg   angle horizontal en degrés
     * @param pitchDeg inclinaison verticale en degrés
     * @param dist     distance au centre du parking
     */
    public void setPoseImmediate(float yawDeg, float pitchDeg, float dist) {
        this.introPlaying = false;
        this.targetYaw = normalizeAngle(yawDeg * FastMath.DEG_TO_RAD);
        this.targetPitch = pitchDeg * FastMath.DEG_TO_RAD;
        this.targetDistance = dist;
        this.yaw = this.targetYaw;
        this.pitch = this.targetPitch;
        this.distance = this.targetDistance;
        applyCameraTransform();
    }

    /**
     * Déclenche une capture d'écran dans {@link Constants#CAPTURE_DIR}.
     */
    public void captureScreenshot() {
        if (screenshotState != null) {
            screenshotState.takeScreenshot();
        }
    }

    /**
     * Met à jour le travelling d'introduction, l'amortissement et les bornes anti-sol à chaque frame.
     *
     * @param tpf temps écoulé depuis la frame précédente (en secondes)
     */
    public void update(float tpf) {
        if (introPlaying) {
            introElapsed += tpf;
            if (introElapsed >= Constants.CAM_INTRO_DURATION) {
                introPlaying = false;
            }
        }
        float alpha = FastMath.clamp(tpf * Constants.CAM_SMOOTH_SPEED, 0f, 1f);
        yaw = interpolateAngle(yaw, targetYaw, alpha);
        pitch = FastMath.interpolateLinear(alpha, pitch, targetPitch);
        distance = FastMath.interpolateLinear(alpha, distance, targetDistance);
        applyCameraTransform();
    }

    private void applyCameraTransform() {
        float minPitch = Constants.CAM_MIN_PITCH_DEG * FastMath.DEG_TO_RAD;
        float maxPitch = topViewActive
                ? Constants.CAM_TOP_PITCH_DEG * FastMath.DEG_TO_RAD
                : Constants.CAM_MAX_PITCH_DEG * FastMath.DEG_TO_RAD;
        pitch = FastMath.clamp(pitch, minPitch, maxPitch);
        distance = FastMath.clamp(distance, Constants.CAM_MIN_DIST, Constants.CAM_MAX_DIST);

        float orbitPitch = Math.max(pitch, HORIZON_PITCH_RAD);
        float cosPitch = FastMath.cos(orbitPitch);
        float x = target.x + distance * cosPitch * FastMath.sin(yaw);
        float y = target.y + distance * FastMath.sin(orbitPitch);
        float z = target.z + distance * cosPitch * FastMath.cos(yaw);

        // Sécurité absolue : impossible de passer sous le sol même en regardant vers le ciel
        y = Math.max(y, Constants.CAM_MIN_HEIGHT);

        // Sécurité anti-bâtiments en mode Ville : reste dans le boulevard ou au-dessus des toits
        if (urbanBoundsEnabled && (Math.abs(x) > TOWN_SAFE_HALF || Math.abs(z) > TOWN_SAFE_HALF)) {
            if (y < TOWN_ROOF_CLEAR_Y) {
                float maxAbs = Math.max(Math.abs(x), Math.abs(z));
                float scaleBack = TOWN_SAFE_HALF / maxAbs;
                x *= scaleBack;
                z *= scaleBack;
            }
        }
        camera.setLocation(new Vector3f(x, y, z));

        float lookUpOffset = (pitch < HORIZON_PITCH_RAD)
                ? distance * FastMath.sin(HORIZON_PITCH_RAD - pitch) * 1.15f
                : 0f;
        Vector3f lookPoint = new Vector3f(target.x, target.y + lookUpOffset, target.z);
        camera.lookAt(lookPoint, Vector3f.UNIT_Y);
    }

    private float interpolateAngle(float current, float goal, float alpha) {
        float diff = normalizeAngle(goal - current);
        return normalizeAngle(current + diff * alpha);
    }

    private float normalizeAngle(float angle) {
        while (angle > FastMath.PI) {
            angle -= FastMath.TWO_PI;
        }
        while (angle < -FastMath.PI) {
            angle += FastMath.TWO_PI;
        }
        return angle;
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        if (MAP_SCREENSHOT.equals(name) && isPressed && screenshotState != null) {
            screenshotState.takeScreenshot();
            return;
        }
        if (!enabled || introPlaying) {
            orbiting = false;
            return;
        }
        if (MAP_ORBIT_TOGGLE.equals(name)) {
            orbiting = isPressed;
        } else if (MAP_TOP_VIEW.equals(name) && isPressed) {
            toggleTopView();
        } else if (MAP_SKY_VIEW.equals(name) && isPressed) {
            toggleSkyView();
        }
    }

    private void toggleTopView() {
        topViewActive = !topViewActive;
        if (topViewActive) {
            skyViewActive = false;
            savedPitchBeforeTop = targetPitch;
            targetPitch = Constants.CAM_TOP_PITCH_DEG * FastMath.DEG_TO_RAD;
        } else {
            targetPitch = savedPitchBeforeTop;
        }
    }

    private void toggleSkyView() {
        skyViewActive = !skyViewActive;
        if (skyViewActive) {
            topViewActive = false;
            savedPitchBeforeSky = targetPitch;
            targetPitch = -8.0f * FastMath.DEG_TO_RAD;
        } else {
            targetPitch = Math.max(savedPitchBeforeSky, 20.0f * FastMath.DEG_TO_RAD);
        }
    }

    @Override
    public void onAnalog(String name, float value, float tpf) {
        if (!enabled || introPlaying) {
            return;
        }
        if (MAP_ZOOM_IN.equals(name)) {
            targetDistance = FastMath.clamp(targetDistance - ZOOM_STEP,
                    Constants.CAM_MIN_DIST, Constants.CAM_MAX_DIST);
        } else if (MAP_ZOOM_OUT.equals(name)) {
            targetDistance = FastMath.clamp(targetDistance + ZOOM_STEP,
                    Constants.CAM_MIN_DIST, Constants.CAM_MAX_DIST);
        } else if (MAP_PITCH_UP_KEY.equals(name) && !topViewActive) {
            skyViewActive = false;
            float min = Constants.CAM_MIN_PITCH_DEG * FastMath.DEG_TO_RAD;
            float max = Constants.CAM_MAX_PITCH_DEG * FastMath.DEG_TO_RAD;
            targetPitch = FastMath.clamp(targetPitch + value * KEY_PITCH_SENSITIVITY, min, max);
        } else if (MAP_PITCH_DOWN_KEY.equals(name) && !topViewActive) {
            skyViewActive = false;
            float min = Constants.CAM_MIN_PITCH_DEG * FastMath.DEG_TO_RAD;
            float max = Constants.CAM_MAX_PITCH_DEG * FastMath.DEG_TO_RAD;
            targetPitch = FastMath.clamp(targetPitch - value * KEY_PITCH_SENSITIVITY, min, max);
        } else if (orbiting) {
            handleOrbitAnalog(name, value);
        }
    }

    private void handleOrbitAnalog(String name, float value) {
        if (MAP_ORBIT_LEFT.equals(name)) {
            targetYaw = normalizeAngle(targetYaw + value * ORBIT_SENSITIVITY);
        } else if (MAP_ORBIT_RIGHT.equals(name)) {
            targetYaw = normalizeAngle(targetYaw - value * ORBIT_SENSITIVITY);
        } else if (MAP_ORBIT_UP.equals(name) && !topViewActive) {
            skyViewActive = false;
            float min = Constants.CAM_MIN_PITCH_DEG * FastMath.DEG_TO_RAD;
            float max = Constants.CAM_MAX_PITCH_DEG * FastMath.DEG_TO_RAD;
            targetPitch = FastMath.clamp(targetPitch + value * ORBIT_SENSITIVITY, min, max);
        } else if (MAP_ORBIT_DOWN.equals(name) && !topViewActive) {
            skyViewActive = false;
            float min = Constants.CAM_MIN_PITCH_DEG * FastMath.DEG_TO_RAD;
            float max = Constants.CAM_MAX_PITCH_DEG * FastMath.DEG_TO_RAD;
            targetPitch = FastMath.clamp(targetPitch - value * ORBIT_SENSITIVITY, min, max);
        }
    }

    /**
     * Retourne l'angle horizontal courant de la caméra en radians, normalisé dans [-π, π].
     *
     * @return angle {@code yaw} en radians
     */
    public float getYaw() {
        return yaw;
    }

    /**
     * Active ou désactive les contrôles manuels de caméra (ex. pendant la cinématique de sortie).
     *
     * @param enabled {@code true} pour autoriser orbite/zoom/vue dessus
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            this.orbiting = false;
        }
    }

    /**
     * Active la sécurité anti-collision avec les façades des immeubles (monde Petite Ville).
     *
     * @param urbanBoundsEnabled {@code true} pour empêcher la caméra d'entrer dans les maisons
     */
    public void setUrbanBoundsEnabled(boolean urbanBoundsEnabled) {
        this.urbanBoundsEnabled = urbanBoundsEnabled;
        applyCameraTransform();
    }

    /** @return {@code true} tant que le travelling d'introduction est en cours */
    public boolean isIntroPlaying() {
        return introPlaying;
    }

    /**
     * Retire proprement tous les mappings et écouteurs d'entrée enregistrés par la caméra.
     *
     * @param app application jME (pour détacher le {@link ScreenshotAppState})
     */
    public void cleanup(SimpleApplication app) {
        String[] mappings = {
            MAP_ORBIT_TOGGLE, MAP_ORBIT_LEFT, MAP_ORBIT_RIGHT,
            MAP_ORBIT_UP, MAP_ORBIT_DOWN, MAP_PITCH_UP_KEY, MAP_PITCH_DOWN_KEY,
            MAP_ZOOM_IN, MAP_ZOOM_OUT, MAP_TOP_VIEW, MAP_SKY_VIEW, MAP_SCREENSHOT
        };
        for (String mapping : mappings) {
            if (inputManager.hasMapping(mapping)) {
                inputManager.deleteMapping(mapping);
            }
        }
        inputManager.removeListener(this);
        if (screenshotState != null) {
            app.getStateManager().detach(screenshotState);
        }
    }
}
