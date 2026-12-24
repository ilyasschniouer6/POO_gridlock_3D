package ma.estk.gridlock3d.scene;

import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.scene.BatchNode;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import ma.estk.gridlock3d.util.Constants;

/**
 * Place de manière déterministe ({@code Random(seed)}) les objets de décor en anneaux concentriques
 * sans chevauchement ni intrusion dans le parking ou la voie de sortie, puis regroupe via {@link BatchNode}.
 * Couche : scène 3D (aucun import de {@code model/}).
 * Concepts POO : encapsulation, collections ({@code List<Spatial>}) et composition avec {@link ModelCatalog}.
 */
public class DecorScatter {

    private static final float PARKING_SAFE_HALF = (Constants.BOARD_WORLD_SIZE / 2.0f) + 2.2f;
    private static final float EXIT_CORRIDOR_HALF_Z = Constants.CELL * 1.9f;
    private static final int MAX_ATTEMPTS_PER_OBJECT = 18;

    private final Random random;
    private final BatchNode batchNode;
    // POO : collections et génériques — conservation de la liste des positions et objets placés
    private final List<Vector2f> placedPositions = new ArrayList<>();
    private final List<Spatial> placedObjects = new ArrayList<>();
    private final float exitCenterZ;

    /**
     * Initialise le disperseur de décor avec la graine du niveau courant.
     *
     * @param seed identifiant du niveau pour obtenir un décor stable d'une partie à l'autre
     */
    public DecorScatter(long seed) {
        this.random = new Random(seed * 9973L + 31L);
        this.batchNode = new BatchNode("DecorBatchNode");
        this.exitCenterZ = BoardNode.cellCenter(Constants.EXIT_ROW, Constants.BOARD_SIZE - 1).z;
    }

    /**
     * Disperse aléatoirement un modèle donné dans un anneau [minRadius, maxRadius], en garantissant
     * une distance minimale entre objets et l'absence de chevauchement sur le parking/sortie.
     *
     * @param catalog      catalogue de modèles 3D
     * @param assetPaths   variantes de modèles à alterner
     * @param targetHeight hauteur cible normalisée (ou <= 0 si {@code uniformScale} utilisé)
     * @param uniformScale échelle fixe si {@code targetHeight <= 0}
     * @param minRadius    rayon interne de l'anneau
     * @param maxRadius    rayon externe de l'anneau
     * @param baseCount    nombre d'objets visés en qualité HAUT
     * @param minSpacing   distance minimale entre deux objets
     * @param quality      préréglage de densité graphique
     */
    public void scatterRing(ModelCatalog catalog, String[] assetPaths,
                            float targetHeight, float uniformScale,
                            float minRadius, float maxRadius,
                            int baseCount, float minSpacing, Quality quality) {
        int count = Math.max(1, Math.round(baseCount * quality.getDensityMultiplier()));
        for (int i = 0; i < count; i++) {
            Vector2f pos = pickValidPosition(minRadius, maxRadius, minSpacing);
            if (pos == null) {
                continue;
            }
            String path = assetPaths[random.nextInt(assetPaths.length)];
            Spatial item = (targetHeight > 0f)
                    ? catalog.loadNormalizedByHeight(path, targetHeight)
                    : catalog.loadWithScale(path, uniformScale);

            float scaleJitter = 0.85f + random.nextFloat() * 0.30f;
            item.scale(scaleJitter);
            item.rotate(0f, random.nextFloat() * FastMath.TWO_PI, 0f);
            item.setLocalTranslation(pos.x, 0f, pos.y);
            attachStatic(item);
            placedPositions.add(pos);
        }
    }

    /**
     * Place directement un objet statique à une coordonnée précise (ex. banc, feu, maison alignée).
     *
     * @param spatial objet 3D déjà dimensionné et orienté
     * @param pos     position 3D dans la scène
     */
    public void placeExact(Spatial spatial, Vector3f pos) {
        spatial.setLocalTranslation(pos);
        attachStatic(spatial);
        placedPositions.add(new Vector2f(pos.x, pos.z));
    }

    private void attachStatic(Spatial spatial) {
        batchNode.attachChild(spatial);
        placedObjects.add(spatial);
    }

    private Vector2f pickValidPosition(float minRadius, float maxRadius, float minSpacing) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS_PER_OBJECT; attempt++) {
            float angle = random.nextFloat() * FastMath.TWO_PI;
            float r = FastMath.sqrt(random.nextFloat() * (maxRadius * maxRadius - minRadius * minRadius)
                    + minRadius * minRadius);
            float x = r * FastMath.cos(angle);
            float z = r * FastMath.sin(angle);
            if (!isForbiddenZone(x, z) && !isTooClose(x, z, minSpacing)) {
                return new Vector2f(x, z);
            }
        }
        return null;
    }

    private boolean isForbiddenZone(float x, float z) {
        if (Math.abs(x) < PARKING_SAFE_HALF && Math.abs(z) < PARKING_SAFE_HALF) {
            return true;
        }
        return x >= PARKING_SAFE_HALF - 1.0f && Math.abs(z - exitCenterZ) < EXIT_CORRIDOR_HALF_Z;
    }

    private boolean isTooClose(float x, float z, float minSpacing) {
        float minSq = minSpacing * minSpacing;
        for (Vector2f other : placedPositions) {
            float dx = x - other.x;
            float dz = z - other.y;
            if (dx * dx + dz * dz < minSq) {
                return true;
            }
        }
        return false;
    }

    /**
     * Regroupe toutes les géométries statiques en lots GPU et attache le nœud au stage.
     *
     * @param parent nœud racine du thème ou du stage
     */
    public void finalizeBatch(Node parent) {
        batchNode.batch();
        parent.attachChild(batchNode);
    }

    /** @return nombre total d'éléments de décor placés */
    public int getPlacedCount() {
        return placedObjects.size();
    }

    /** @return générateur aléatoire déterministe lié au niveau */
    public Random getRandom() {
        return random;
    }
}
