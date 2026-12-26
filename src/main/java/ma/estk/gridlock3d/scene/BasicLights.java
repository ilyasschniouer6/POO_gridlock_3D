package ma.estk.gridlock3d.scene;

import com.jme3.light.AmbientLight;
import com.jme3.light.DirectionalLight;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;

/**
 * Éclairage provisoire (soleil directionnel + lumière ambiante) pour que les modèles PBR/éclairés
 * ne soient pas noirs avant l'intégration finale par le Membre B.
 * Couche : scène 3D.
 * Concept POO : encapsulation et nettoyage explicite des lumières.
 */
public class BasicLights {

    // Délègue la teinte globale à Lighting lorsque disponible (T7.4 / T7.7)
    private DirectionalLight sunLight;
    private AmbientLight ambientLight;

    /**
     * Crée et attache le soleil directionnel et la lumière ambiante au nœud du stage,
     * en notifiant éventuellement {@link Lighting}.
     *
     * @param stageNode nœud racine du stage
     * @param sunColor  teinte du soleil fournie par le thème
     * @param lighting  gestionnaire global d'éclairage (optionnel)
     */
    public void attach(Node stageNode, ColorRGBA sunColor, Lighting lighting) {
        if (lighting != null) {
            lighting.applyStageSunColor(stageNode, sunColor);
            return;
        }
        attach(stageNode, sunColor);
    }

    /**
     * Crée et attache le soleil directionnel et la lumière ambiante au nœud du stage.
     *
     * @param stageNode nœud racine du stage
     * @param sunColor  teinte du soleil fournie par le thème (dorée, blanche ou coucher de soleil)
     */
    public void attach(Node stageNode, ColorRGBA sunColor) {
        cleanup(stageNode);
        this.sunLight = new DirectionalLight();
        this.sunLight.setDirection(new Vector3f(-0.45f, -0.75f, -0.45f).normalizeLocal());
        this.sunLight.setColor(sunColor);

        this.ambientLight = new AmbientLight();
        this.ambientLight.setColor(new ColorRGBA(0.45f, 0.45f, 0.48f, 1.0f));

        stageNode.addLight(sunLight);
        stageNode.addLight(ambientLight);
    }

    /**
     * Retire toutes les lumières ajoutées afin d'éviter toute fuite entre deux stages.
     *
     * @param stageNode nœud racine du stage
     */
    public void cleanup(Node stageNode) {
        if (stageNode == null) {
            return;
        }
        if (sunLight != null) {
            stageNode.removeLight(sunLight);
            sunLight = null;
        }
        if (ambientLight != null) {
            stageNode.removeLight(ambientLight);
            ambientLight = null;
        }
    }
}
