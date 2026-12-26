package ma.estk.gridlock3d.app;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.shape.Quad;

import java.util.Objects;

/**
 * État de transition par fondu au noir entre deux écrans (T6.5).
 * Monte progressivement l'opacité de 0 à 1, exécute le changement d'écran,
 * puis fait disparaître le voile de 1 à 0 avant de se détacher.
 * Couche {@code app} : aucune règle de jeu.
 */
public class TransitionState extends BaseAppState {

    private static final float DEFAULT_DURATION_SEC = 0.25f;

    private final Runnable onMidpoint;
    private final float phaseDurationSec;

    private SimpleApplication app;
    private Geometry overlay;
    private Material material;
    private float alpha = 0f;
    private boolean midpointExecuted = false;

    /**
     * Crée une transition par fondu avec la durée standard.
     *
     * @param onMidpoint action exécutée lorsque l'écran est entièrement noir (changement d'écran)
     */
    public TransitionState(Runnable onMidpoint) {
        this(onMidpoint, DEFAULT_DURATION_SEC);
    }

    /**
     * Crée une transition par fondu avec une durée personnalisée par phase.
     *
     * @param onMidpoint       action exécutée au milieu de la transition
     * @param phaseDurationSec durée en secondes de chaque demi-transition (fondu entrant/sortant)
     */
    public TransitionState(Runnable onMidpoint, float phaseDurationSec) {
        this.onMidpoint = Objects.requireNonNull(onMidpoint, "onMidpoint");
        this.phaseDurationSec = Math.max(0.05f, phaseDurationSec);
    }

    @Override
    protected void initialize(Application application) {
        this.app = (SimpleApplication) application;
        float w = app.getCamera().getWidth();
        float h = app.getCamera().getHeight();

        Quad quad = new Quad(w, h);
        this.overlay = new Geometry("TransitionOverlay", quad);
        this.material = new Material(app.getAssetManager(), "Common/MatDefs/Misc/Unshaded.j3md");
        this.material.setColor("Color", new ColorRGBA(0f, 0f, 0f, 0f));
        this.material.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
        this.overlay.setMaterial(material);
        this.overlay.setQueueBucket(RenderQueue.Bucket.Gui);
        this.overlay.setLocalTranslation(0f, 0f, 100f);
    }

    @Override
    public void update(float tpf) {
        if (material == null) {
            return;
        }
        float delta = Math.min(tpf, 0.1f) / phaseDurationSec;
        if (!midpointExecuted) {
            alpha += delta;
            if (alpha >= 1f) {
                alpha = 1f;
                material.setColor("Color", new ColorRGBA(0f, 0f, 0f, alpha));
                midpointExecuted = true;
                onMidpoint.run();
                return;
            }
        } else {
            alpha -= delta;
            if (alpha <= 0f) {
                alpha = 0f;
                material.setColor("Color", new ColorRGBA(0f, 0f, 0f, 0f));
                app.getStateManager().detach(this);
                return;
            }
        }
        material.setColor("Color", new ColorRGBA(0f, 0f, 0f, alpha));
    }

    @Override
    protected void onEnable() {
        if (app != null && overlay != null) {
            app.getGuiNode().attachChild(overlay);
        }
    }

    @Override
    protected void onDisable() {
        if (app != null && overlay != null) {
            app.getGuiNode().detachChild(overlay);
        }
    }

    @Override
    protected void cleanup(Application application) {
        if (overlay != null) {
            overlay.removeFromParent();
            overlay = null;
        }
    }
}
