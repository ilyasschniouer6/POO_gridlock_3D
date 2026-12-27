package ma.estk.gridlock3d.scene;

import com.jme3.asset.AssetManager;
import com.jme3.math.ColorRGBA;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.texture.Texture;
import com.jme3.util.SkyFactory;
import java.util.logging.Level;
import java.util.logging.Logger;
import ma.estk.gridlock3d.util.Constants;

/**
 * Gère le ciel HDRI équirectangulaire du stage et la couleur d'horizon assortie au thème.
 * Couche : scène 3D (aucun import de {@code model/}).
 * Concept POO : encapsulation de la ressource ciel et gestion d'erreurs si HDRI absent.
 */
public class Sky {

    private static final Logger LOGGER = Logger.getLogger(Sky.class.getName());

    private Spatial skySpatial;

    /**
     * Charge le ciel HDRI équirectangulaire et l'attache au nœud de scène.
     *
     * @param stageNode    nœud parent du stage 3D
     * @param assetManager gestionnaire d'assets jME
     * @param viewPort     viewport dont la couleur de fond complète l'horizon
     * @param townWorld    {@code true} pour le monde Ville, {@code false} pour le Jardin
     * @param horizonColor couleur utilisée en repli et pour le fondu d'horizon
     */
    public void attach(Node stageNode, AssetManager assetManager, ViewPort viewPort,
                       boolean townWorld, ColorRGBA horizonColor) {
        attach(stageNode, assetManager, viewPort, townWorld, false, horizonColor);
    }

    /**
     * Charge le ciel HDRI correspondant au monde et au moment de la journée (parc, après-midi, coucher de soleil).
     *
     * @param stageNode     nœud parent du stage 3D
     * @param assetManager  gestionnaire d'assets jME
     * @param viewPort      viewport dont la couleur de fond complète l'horizon
     * @param townWorld     {@code true} pour le monde Ville, {@code false} pour le Jardin
     * @param sunsetVariant {@code true} pour utiliser {@code town_sunset.hdr} (niveaux 18–20)
     * @param horizonColor  couleur utilisée en repli et pour le fondu d'horizon
     */
    public void attach(Node stageNode, AssetManager assetManager, ViewPort viewPort,
                       boolean townWorld, boolean sunsetVariant, ColorRGBA horizonColor) {
        cleanup(stageNode);
        viewPort.setBackgroundColor(horizonColor);

        String hdrPath = resolveHdrPath(assetManager, townWorld, sunsetVariant);
        try {
            Texture envTex = assetManager.loadTexture(hdrPath);
            this.skySpatial = SkyFactory.createSky(assetManager, envTex, SkyFactory.EnvMapType.EquirectMap);
            stageNode.attachChild(skySpatial);
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Impossible de charger le ciel HDRI : " + hdrPath, ex);
        }
    }

    private String resolveHdrPath(AssetManager assetManager, boolean townWorld, boolean sunsetVariant) {
        if (!townWorld) {
            return Constants.SKY_GARDEN_HDR;
        }
        if (sunsetVariant && assetExists(assetManager, Constants.SKY_TOWN_SUNSET_HDR)) {
            return Constants.SKY_TOWN_SUNSET_HDR;
        }
        if (assetExists(assetManager, Constants.SKY_TOWN_HDR)) {
            return Constants.SKY_TOWN_HDR;
        }
        return Constants.SKY_GARDEN_HDR;
    }

    private boolean assetExists(AssetManager assetManager, String path) {
        return assetManager.locateAsset(new com.jme3.asset.AssetKey<>(path)) != null;
    }

    /**
     * Détache proprement le ciel en fin de stage.
     *
     * @param stageNode nœud parent du stage 3D
     */
    public void cleanup(Node stageNode) {
        if (skySpatial != null && stageNode != null) {
            stageNode.detachChild(skySpatial);
            skySpatial = null;
        }
    }
}
