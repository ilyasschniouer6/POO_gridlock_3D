package ma.estk.gridlock3d.scene;

import com.jme3.app.SimpleApplication;
import com.jme3.light.AmbientLight;
import com.jme3.light.DirectionalLight;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Node;
import com.jme3.shadow.DirectionalLightShadowRenderer;
import com.jme3.shadow.EdgeFilteringMode;
import ma.estk.gridlock3d.model.World;

import java.util.Objects;

/**
 * Éclairage principal, ombres directionnelles et post-traitement FXAA (T7.4, T7.7).
 * Complète et réutilise {@link BasicLights}, {@link Quality}, {@link Sky} et {@link PostFx}
 * sans dupliquer la logique de thème du Membre C.
 * Couche : scène 3D (aucune règle de jeu).
 */
public class Lighting {

    private static final ColorRGBA GARDEN_SUN = new ColorRGBA(1.0f, 0.96f, 0.86f, 1.0f);
    private static final ColorRGBA TOWN_SUN = new ColorRGBA(0.98f, 0.98f, 1.0f, 1.0f);
    private static final ColorRGBA GARDEN_AMBIENT = new ColorRGBA(0.46f, 0.48f, 0.45f, 1.0f);
    private static final ColorRGBA TOWN_AMBIENT = new ColorRGBA(0.44f, 0.46f, 0.50f, 1.0f);
    private static final Vector3f SUN_DIR = new Vector3f(-0.45f, -0.75f, -0.45f).normalizeLocal();

    private final SimpleApplication app;
    private final ViewPort viewPort;
    private final PostFx postFx;

    private DirectionalLight sunLight;
    private AmbientLight ambientLight;
    private DirectionalLightShadowRenderer shadowRenderer;

    private boolean shadowsEnabled = true;
    private boolean aaEnabled = true;
    private int shadowMapSize = 1024;

    /**
     * Crée le gestionnaire d'éclairage et de post-traitement pour l'application.
     *
     * @param app application jME principale
     */
    public Lighting(SimpleApplication app) {
        this.app = Objects.requireNonNull(app, "app");
        this.viewPort = app.getViewPort();
        this.postFx = new PostFx(app.getAssetManager(), this.viewPort);
        initGlobalLights();
    }

    private void initGlobalLights() {
        this.sunLight = new DirectionalLight();
        this.sunLight.setDirection(SUN_DIR);
        this.sunLight.setColor(GARDEN_SUN);

        this.ambientLight = new AmbientLight();
        this.ambientLight.setColor(GARDEN_AMBIENT);

        app.getRootNode().addLight(sunLight);
        app.getRootNode().addLight(ambientLight);
    }

    /**
     * Adapte la teinte du soleil et de la lumière ambiante au monde affiché.
     * Signature attendue par {@code EditorState}.
     *
     * @param world monde actif ({@link World#GARDEN} ou {@link World#TOWN})
     */
    public void applyWorldAtmosphere(World world) {
        boolean isTown = (world == World.TOWN);
        if (sunLight != null) {
            sunLight.setColor(isTown ? TOWN_SUN : GARDEN_SUN);
        }
        if (ambientLight != null) {
            ambientLight.setColor(isTown ? TOWN_AMBIENT : GARDEN_AMBIENT);
        }
    }

    /**
     * Applique l'activation des ombres 3D et de l'anti-aliasing FXAA.
     * Signature attendue par {@code SettingsState} et {@code Main}.
     *
     * @param shadowsEnabled {@code true} pour activer les ombres directionnelles
     * @param aaEnabled      {@code true} pour activer le filtre FXAA
     */
    public void setQuality(boolean shadowsEnabled, boolean aaEnabled) {
        this.shadowsEnabled = shadowsEnabled;
        this.aaEnabled = aaEnabled;
        applyShadows();
        postFx.setAntiAliasingEnabled(aaEnabled);
    }

    /**
     * Applique un préréglage {@link Quality} (LOW / MEDIUM / HIGH) aux ombres et au FXAA.
     *
     * @param quality préréglage graphique choisi
     */
    public void setQuality(Quality quality) {
        Objects.requireNonNull(quality, "quality");
        switch (quality) {
            case LOW -> {
                this.shadowMapSize = 512;
                setQuality(false, false);
            }
            case MEDIUM -> {
                this.shadowMapSize = 1024;
                setQuality(true, false);
            }
            case HIGH -> {
                this.shadowMapSize = 2048;
                setQuality(true, true);
            }
        }
    }

    /**
     * Attache une lumière locale sur un nœud de stage donné (compatibilité {@link BasicLights}).
     *
     * @param stageNode nœud racine du stage
     * @param sunColor  couleur du soleil fournie par le thème
     */
    public void applyStageSunColor(Node stageNode, ColorRGBA sunColor) {
        if (sunLight != null && sunColor != null) {
            sunLight.setColor(sunColor);
        }
    }

    /** @return {@code true} si les ombres 3D sont activées */
    public boolean isShadowsEnabled() {
        return shadowsEnabled;
    }

    /** @return {@code true} si l'anti-aliasing FXAA est activé */
    public boolean isAntiAliasingEnabled() {
        return aaEnabled;
    }

    /** @return le gestionnaire de post-traitement FXAA */
    public PostFx getPostFx() {
        return postFx;
    }

    /**
     * Retire proprement lumières, ombres et post-traitement.
     */
    public void cleanup() {
        removeShadows();
        postFx.cleanup();
        if (sunLight != null) {
            app.getRootNode().removeLight(sunLight);
            sunLight = null;
        }
        if (ambientLight != null) {
            app.getRootNode().removeLight(ambientLight);
            ambientLight = null;
        }
    }

    private void applyShadows() {
        if (shadowsEnabled) {
            if (shadowRenderer == null) {
                shadowRenderer = new DirectionalLightShadowRenderer(app.getAssetManager(), shadowMapSize, 3);
                shadowRenderer.setLight(sunLight);
                shadowRenderer.setShadowIntensity(0.45f);
                shadowRenderer.setEdgeFilteringMode(EdgeFilteringMode.PCF4);
                viewPort.addProcessor(shadowRenderer);
            }
        } else {
            removeShadows();
        }
    }

    private void removeShadows() {
        if (shadowRenderer != null) {
            viewPort.removeProcessor(shadowRenderer);
            shadowRenderer = null;
        }
    }
}
