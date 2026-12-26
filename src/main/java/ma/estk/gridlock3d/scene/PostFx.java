package ma.estk.gridlock3d.scene;

import com.jme3.asset.AssetManager;
import com.jme3.post.FilterPostProcessor;
import com.jme3.post.filters.FXAAFilter;
import com.jme3.renderer.ViewPort;

import java.util.Objects;

/**
 * Gère le post-traitement graphique (anti-aliasing FXAA) activable selon
 * les réglages joueur ou le niveau de {@link Quality} (T7.4, T7.7).
 * Couche : scène 3D (aucune règle de jeu).
 */
public class PostFx {

    private final AssetManager assetManager;
    private final ViewPort viewPort;

    private FilterPostProcessor fpp;
    private FXAAFilter fxaaFilter;
    private boolean aaEnabled = true;

    /**
     * Crée le gestionnaire de post-traitement pour le viewport donné.
     *
     * @param assetManager gestionnaire d'assets jME
     * @param viewPort     viewport principal
     */
    public PostFx(AssetManager assetManager, ViewPort viewPort) {
        this.assetManager = Objects.requireNonNull(assetManager, "assetManager");
        this.viewPort = Objects.requireNonNull(viewPort, "viewPort");
    }

    /**
     * Active ou désactive le filtre FXAA (anti-aliasing).
     *
     * @param enabled {@code true} pour activer le FXAA
     */
    public void setAntiAliasingEnabled(boolean enabled) {
        this.aaEnabled = enabled;
        if (enabled) {
            ensureProcessor();
            if (fxaaFilter == null) {
                fxaaFilter = new FXAAFilter();
                fpp.addFilter(fxaaFilter);
            }
            fxaaFilter.setEnabled(true);
        } else if (fxaaFilter != null) {
            fxaaFilter.setEnabled(false);
        }
    }

    /** @return {@code true} si l'anti-aliasing FXAA est activé */
    public boolean isAntiAliasingEnabled() {
        return aaEnabled;
    }

    /**
     * Retire proprement le processeur de post-traitement du viewport.
     */
    public void cleanup() {
        if (fpp != null) {
            viewPort.removeProcessor(fpp);
            fpp = null;
            fxaaFilter = null;
        }
    }

    private void ensureProcessor() {
        if (fpp == null) {
            fpp = new FilterPostProcessor(assetManager);
            viewPort.addProcessor(fpp);
        }
    }
}
