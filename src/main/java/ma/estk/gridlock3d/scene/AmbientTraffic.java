package ma.estk.gridlock3d.scene;

import com.jme3.animation.LoopMode;
import com.jme3.cinematic.MotionPath;
import com.jme3.cinematic.events.MotionEvent;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import java.util.ArrayList;
import java.util.List;

/**
 * Trafic d'ambiance du monde Ville : 6 véhicules circulant dans les deux sens directement sur les
 * voies d'asphalte du boulevard périphérique (rayons {@code 17,90 m} et {@code 15,90 m}).
 * Couche : scène 3D (aucun import de {@code model/}).
 * Concepts POO : collections ({@code List<MotionEvent>}) et composition avec {@link ModelCatalog}.
 */
public class AmbientTraffic {

    // Aligné exactement sur les 2 voies de road_straight (centre route = ±16,908 m, voie droite = ±1,00 m)
    private static final float OUTER_LANE_HALF = 17.90f;
    private static final float INNER_LANE_HALF = 15.90f;
    private static final float ROAD_SURFACE_Y = 0.17f;
    private static final float OUTER_LOOP_SEC = 34.0f;
    private static final float INNER_LOOP_SEC = 30.0f;

    private static final String[] OUTER_IDS = {"amb_o1", "amb_o2", "amb_o3"};
    private static final String[] INNER_IDS = {"amb_i1", "amb_i2", "amb_i3"};

    private final ModelCatalog catalog;
    private final List<MotionEvent> events = new ArrayList<>();
    private Node trafficNode;

    /**
     * Crée le gestionnaire de trafic d'ambiance.
     *
     * @param catalog catalogue partagé pour charger les modèles de voitures
     */
    public AmbientTraffic(ModelCatalog catalog) {
        this.catalog = catalog;
    }

    /**
     * Démarre les véhicules d'ambiance sur les deux voies du boulevard autour du parking.
     *
     * @param stageNode nœud parent du stage
     */
    public void attach(Node stageNode) {
        cleanup(stageNode);
        this.trafficNode = new Node("AmbientTrafficRoot");

        MotionPath outerPath = buildStreetLoopPath(OUTER_LANE_HALF, true);
        spawnLaneCars(OUTER_IDS, outerPath, OUTER_LOOP_SEC);

        MotionPath innerPath = buildStreetLoopPath(INNER_LANE_HALF, false);
        spawnLaneCars(INNER_IDS, innerPath, INNER_LOOP_SEC);

        stageNode.attachChild(trafficNode);
    }

    private void spawnLaneCars(String[] ids, MotionPath path, float durationSec) {
        for (int i = 0; i < ids.length; i++) {
            Spatial car = catalog.loadVehicle(ids[i], 2, false);
            trafficNode.attachChild(car);

            MotionEvent event = new MotionEvent(car, path, durationSec, LoopMode.Loop);
            event.setDirectionType(MotionEvent.Direction.Path);
            car.addControl(event);
            event.play();
            event.setTime((durationSec / ids.length) * i);
            events.add(event);
        }
    }

    private MotionPath buildStreetLoopPath(float half, boolean clockwise) {
        MotionPath path = new MotionPath();
        float cornerInset = half - 2.4f;
        float[][] cwPoints = {
            {-cornerInset, -half}, {0f, -half}, {cornerInset, -half},
            {half, -cornerInset}, {half, 0f}, {half, cornerInset},
            {cornerInset, half}, {0f, half}, {-cornerInset, half},
            {-half, cornerInset}, {-half, 0f}, {-half, -cornerInset}
        };
        if (clockwise) {
            for (float[] pt : cwPoints) {
                path.addWayPoint(new Vector3f(pt[0], ROAD_SURFACE_Y, pt[1]));
            }
        } else {
            for (int i = cwPoints.length - 1; i >= 0; i--) {
                path.addWayPoint(new Vector3f(cwPoints[i][0], ROAD_SURFACE_Y, cwPoints[i][1]));
            }
        }
        path.setCycle(true);
        path.setCurveTension(0.12f);
        return path;
    }

    /**
     * Vérifie en temps réel si la zone d'insertion sur le boulevard Est (les deux voies)
     * est dégagée pour permettre à la voiture cible de s'engager sans collision.
     *
     * @param mergeZ coordonnée Z de la sortie du parking (ex. {@code -1.0f})
     * @return {@code true} si aucun véhicule d'ambiance ne menace l'insertion
     */
    public boolean isEastMergeZoneClear(float mergeZ) {
        if (trafficNode == null) {
            return true;
        }
        for (Spatial car : trafficNode.getChildren()) {
            Vector3f pos = car.getLocalTranslation();
            // On ne contrôle que les véhicules circulant sur le boulevard Est
            if (pos.x < 13.8f || pos.x > 20.5f) {
                continue;
            }
            if (pos.x < 16.908f) {
                // Voie intérieure (sens Nord : -Z) — dangereuse si au Sud et en approche
                if (pos.z >= mergeZ - 4.5f && pos.z <= mergeZ + 14.5f) {
                    return false;
                }
            } else {
                // Voie extérieure (sens Sud : +Z) — dangereuse si au Nord et en approche
                if (pos.z >= mergeZ - 14.5f && pos.z <= mergeZ + 9.0f) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Arrête tous les {@link MotionEvent} et détache les voitures d'ambiance.
     *
     * @param stageNode nœud parent du stage
     */
    public void cleanup(Node stageNode) {
        for (MotionEvent event : events) {
            event.stop();
            if (event.getSpatial() != null) {
                event.getSpatial().removeControl(event);
            }
        }
        events.clear();
        if (trafficNode != null && stageNode != null) {
            stageNode.detachChild(trafficNode);
            trafficNode.detachAllChildren();
            trafficNode = null;
        }
    }
}
