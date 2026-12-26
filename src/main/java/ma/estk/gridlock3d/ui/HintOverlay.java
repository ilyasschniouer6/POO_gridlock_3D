package ma.estk.gridlock3d.ui;

import com.jme3.app.SimpleApplication;
import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Torus;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.component.QuadBackgroundComponent;
import ma.estk.gridlock3d.model.Board;
import ma.estk.gridlock3d.model.Move;
import ma.estk.gridlock3d.model.Orientation;
import ma.estk.gridlock3d.model.Vehicle;
import ma.estk.gridlock3d.scene.VehicleNode;
import ma.estk.gridlock3d.solver.HintService;
import ma.estk.gridlock3d.util.Constants;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Superposition d'indice (T9.4, touche {@code H}) :
 * interroge {@link HintService} dans un thread séparé (BFS asynchrone sans bloquer le rendu 3D),
 * puis affiche un bandeau UI en français, un halo lumineux et une flèche 3D directionnelle
 * au-dessus du véhicule à déplacer.
 * Gère sans erreur les cas « déjà résolu » et « aucun indice disponible ».
 * Couche {@code ui} : aucune règle de jeu dupliquée.
 */
public class HintOverlay implements AutoCloseable {

    private static final ColorRGBA HINT_COLOR = new ColorRGBA(1.0f, 0.80f, 0.14f, 0.92f);
    private static final float AUTO_HIDE_SEC = 6.0f;

    private final SimpleApplication app;
    private final Node stageNode;
    private final HintService hintService;
    private final Node markerRoot = new Node("HintMarker3D");
    private final Container banner;
    private final Label messageLabel;

    private Material markerMat;
    private float remainingDisplaySec = 0f;
    private float animTime = 0f;
    private boolean requesting = false;

    /**
     * Crée le gestionnaire d'indices attaché au stage et au {@code guiNode}.
     *
     * @param app       application jME principale (fournit {@code enqueue} et {@code guiNode})
     * @param stageNode nœud racine de la scène 3D du stage
     */
    public HintOverlay(SimpleApplication app, Node stageNode) {
        this(app, stageNode, new HintService());
    }

    /**
     * Crée le gestionnaire d'indices avec un {@link HintService} injecté.
     *
     * @param app         application jME principale
     * @param stageNode   nœud racine de la scène 3D du stage
     * @param hintService service asynchrone de calcul BFS
     */
    public HintOverlay(SimpleApplication app, Node stageNode, HintService hintService) {
        this.app = Objects.requireNonNull(app, "app");
        this.stageNode = Objects.requireNonNull(stageNode, "stageNode");
        this.hintService = Objects.requireNonNull(hintService, "hintService");

        this.markerMat = createHintMaterial(app.getAssetManager());

        this.banner = new Container();
        this.banner.setBackground(new QuadBackgroundComponent(UiStyles.PANEL_BG));
        this.banner.setInsets(new Insets3f(8, 18, 8, 18));
        this.messageLabel = MenuPanel.createSubtitle("", 15f, UiStyles.TEXT_GOLD);
        this.banner.addChild(messageLabel);
    }

    /**
     * Lance un calcul d'indice asynchrone sur l'état courant du plateau.
     * Ne bloque jamais le thread OpenGL.
     *
     * @param board        plateau courant
     * @param vehicleNodes table associant l'identifiant du véhicule à son nœud 3D
     */
    public void requestHint(Board board, Map<String, VehicleNode> vehicleNodes) {
        if (board == null || requesting) {
            return;
        }
        clear();

        if (board.isSolved() || board.isExitPathClear()) {
            showBanner("La voie est déjà libre !", new ColorRGBA(0.45f, 0.96f, 0.62f, 1f));
            return;
        }

        requesting = true;
        showBanner("Calcul de l'indice en cours...", UiStyles.TEXT_SECONDARY);

        hintService.requestHint(board, app::enqueue, optMove -> {
            requesting = false;
            handleHintResult(board, vehicleNodes, optMove);
        });
    }

    private void handleHintResult(Board board, Map<String, VehicleNode> vehicleNodes, Optional<Move> optMove) {
        if (optMove == null || optMove.isEmpty()) {
            showBanner("Aucun indice disponible pour cette position.", UiStyles.ACCENT_AMBER);
            return;
        }
        Move move = optMove.get();
        Vehicle vehicle = board.getVehicleById(move.vehicleId());
        if (vehicle == null) {
            showBanner("Aucun indice disponible pour cette position.", UiStyles.ACCENT_AMBER);
            return;
        }

        String directionLabel = describeDirection(vehicle.getOrientation(), move.delta());
        int steps = Math.abs(move.delta());
        String unit = steps > 1 ? "cases" : "case";
        showBanner("Indice : déplacer '" + move.vehicleId() + "' de " + steps + " " + unit + " " + directionLabel + ".",
                UiStyles.TEXT_GOLD);

        VehicleNode targetNode = vehicleNodes != null
                ? vehicleNodes.get(String.valueOf(move.vehicleId()))
                : null;
        if (targetNode != null) {
            buildMarker3D(targetNode, vehicle, move.delta());
            stageNode.attachChild(markerRoot);
        }
    }

    private void buildMarker3D(VehicleNode targetNode, Vehicle vehicle, int delta) {
        markerRoot.detachAllChildren();
        Vector3f pos = targetNode.getLocalTranslation();
        markerRoot.setLocalTranslation(pos.x, pos.y, pos.z);

        // Halo plat autour du véhicule
        float haloRadius = Math.max(Constants.CELL * 0.65f, vehicle.getLength() * Constants.CELL * 0.42f);
        Torus haloShape = new Torus(32, 8, 0.08f, haloRadius);
        Geometry halo = new Geometry("HintHalo", haloShape);
        halo.setMaterial(markerMat);
        halo.setQueueBucket(RenderQueue.Bucket.Transparent);
        halo.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        halo.setLocalTranslation(0f, 0.12f, 0f);
        markerRoot.attachChild(halo);

        // Flèche 3D au-dessus du véhicule pointant vers la direction du coup
        Node arrow = new Node("HintArrow");
        Geometry shaft = new Geometry("ArrowShaft", new Box(0.14f, 0.09f, 0.65f));
        shaft.setMaterial(markerMat);
        shaft.setLocalTranslation(0f, 0f, -0.25f);
        arrow.attachChild(shaft);

        Geometry headLeft = new Geometry("ArrowHeadLeft", new Box(0.12f, 0.09f, 0.42f));
        headLeft.setMaterial(markerMat);
        headLeft.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.QUARTER_PI, Vector3f.UNIT_Y));
        headLeft.setLocalTranslation(-0.22f, 0f, 0.42f);
        arrow.attachChild(headLeft);

        Geometry headRight = new Geometry("ArrowHeadRight", new Box(0.12f, 0.09f, 0.42f));
        headRight.setMaterial(markerMat);
        headRight.setLocalRotation(new Quaternion().fromAngleAxis(-FastMath.QUARTER_PI, Vector3f.UNIT_Y));
        headRight.setLocalTranslation(0.22f, 0f, 0.42f);
        arrow.attachChild(headRight);

        float yaw;
        if (vehicle.getOrientation() == Orientation.HORIZONTAL) {
            yaw = delta > 0 ? FastMath.HALF_PI : -FastMath.HALF_PI; // +X (droite) / -X (gauche)
        } else {
            yaw = delta > 0 ? 0f : FastMath.PI; // +Z (bas/sud) / -Z (haut/nord)
        }
        arrow.setLocalRotation(new Quaternion().fromAngleAxis(yaw, Vector3f.UNIT_Y));
        arrow.setLocalTranslation(0f, Constants.VEHICLE_HEIGHT + 1.35f, 0f);
        markerRoot.attachChild(arrow);
    }

    private void showBanner(String text, ColorRGBA color) {
        messageLabel.setText(text);
        messageLabel.setColor(color);
        float screenW = app.getCamera().getWidth();
        float screenH = app.getCamera().getHeight();
        float x = Math.max(8f, (screenW - banner.getPreferredSize().x) * 0.5f);
        banner.setLocalTranslation(x, screenH - 74f, 8f);
        if (banner.getParent() == null) {
            app.getGuiNode().attachChild(banner);
        }
        remainingDisplaySec = AUTO_HIDE_SEC;
    }

    /**
     * Anime légèrement la flèche d'indice et masque l'affichage après expiration du délai.
     *
     * @param tpf temps écoulé depuis la dernière frame
     */
    public void update(float tpf) {
        if (remainingDisplaySec <= 0f) {
            return;
        }
        animTime += tpf;
        remainingDisplaySec -= tpf;
        if (markerRoot.getParent() != null) {
            var arrow = markerRoot.getChild("HintArrow");
            if (arrow != null) {
                float bob = FastMath.sin(animTime * 4.5f) * 0.20f;
                arrow.setLocalTranslation(0f, Constants.VEHICLE_HEIGHT + 1.35f + bob, 0f);
            }
        }
        if (remainingDisplaySec <= 0f && !requesting) {
            clear();
        }
    }

    /**
     * Efface immédiatement le halo, la flèche 3D et le bandeau d'indice.
     */
    public void clear() {
        remainingDisplaySec = 0f;
        markerRoot.detachAllChildren();
        markerRoot.removeFromParent();
        banner.removeFromParent();
    }

    /**
     * Libère les ressources du service d'indice asynchrone.
     */
    @Override
    public void close() {
        clear();
        hintService.close();
    }

    private static String describeDirection(Orientation orientation, int delta) {
        if (orientation == Orientation.HORIZONTAL) {
            return delta > 0 ? "vers la droite" : "vers la gauche";
        }
        return delta > 0 ? "vers le bas" : "vers le haut";
    }

    private static Material createHintMaterial(AssetManager assetManager) {
        Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setColor("Color", HINT_COLOR);
        mat.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
        return mat;
    }
}
