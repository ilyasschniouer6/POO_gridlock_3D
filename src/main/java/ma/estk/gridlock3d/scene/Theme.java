package ma.estk.gridlock3d.scene;

import com.jme3.asset.AssetManager;
import com.jme3.math.ColorRGBA;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Node;

/**
 * Contrat d'un thème visuel de décor entourant le parking 3D (Jardin, Petite Ville…).
 * Couche : scène 3D (aucun import de {@code model/}).
 * Concepts POO : interface et polymorphisme permettant d'échanger les thèmes sans modifier {@code GameState}.
 */
public interface Theme {

    // POO : interface + polymorphisme — GameState manipule Theme sans connaître GardenTheme ni TownTheme

    /**
     * Construit le sol, les détails du parking et les anneaux de décor autour du plateau.
     *
     * @param stageNode    nœud racine du stage courant
     * @param assetManager gestionnaire d'assets jME
     * @param viewPort     viewport pour régler la couleur de fondu à l'horizon
     * @param seed         graine déterministe (identifiant du niveau)
     * @param quality      préréglage de densité graphique
     */
    void apply(Node stageNode, AssetManager assetManager, ViewPort viewPort, long seed, Quality quality);

    /** @return couleur du soleil adaptée à l'ambiance du thème et du niveau */
    ColorRGBA sunColor();

    /** @return couleur de l'horizon pour fondre sol lointain et ciel sans couture */
    ColorRGBA horizonColor();

    /** @return {@code true} s'il s'agit d'un thème urbain (trafic d'ambiance activé) */
    boolean isTown();

    /**
     * Détache tous les nœuds de décor créés par ce thème.
     *
     * @param stageNode nœud racine du stage
     */
    void cleanup(Node stageNode);
}
