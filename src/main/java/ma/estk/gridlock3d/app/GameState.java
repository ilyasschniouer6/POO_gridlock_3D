package ma.estk.gridlock3d.app;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.input.KeyInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import java.util.HashMap;
import java.util.Map;
import ma.estk.gridlock3d.control.CameraController;
import ma.estk.gridlock3d.control.InputMapper;
import ma.estk.gridlock3d.control.KeyLayout;
import ma.estk.gridlock3d.control.VehicleDriveControl;
import ma.estk.gridlock3d.control.VehicleSelector;
import ma.estk.gridlock3d.cutscene.ExitCutscene;
import ma.estk.gridlock3d.io.LevelParser;
import ma.estk.gridlock3d.model.Board;
import ma.estk.gridlock3d.model.Direction;
import ma.estk.gridlock3d.model.GameListener;
import ma.estk.gridlock3d.model.GameSession;
import ma.estk.gridlock3d.model.Level;
import ma.estk.gridlock3d.model.Orientation;
import ma.estk.gridlock3d.model.Vehicle;
import ma.estk.gridlock3d.model.World;
import ma.estk.gridlock3d.scene.AmbientTraffic;
import ma.estk.gridlock3d.scene.BasicLights;
import ma.estk.gridlock3d.scene.BoardNode;
import ma.estk.gridlock3d.scene.Effects;
import ma.estk.gridlock3d.scene.GardenTheme;
import ma.estk.gridlock3d.scene.ModelCatalog;
import ma.estk.gridlock3d.scene.Quality;
import ma.estk.gridlock3d.scene.Sky;
import ma.estk.gridlock3d.scene.Theme;
import ma.estk.gridlock3d.scene.TownTheme;
import ma.estk.gridlock3d.scene.VehicleFactory;
import ma.estk.gridlock3d.scene.VehicleNode;
import ma.estk.gridlock3d.ui.HintOverlay;
import ma.estk.gridlock3d.util.Constants;

/**
 * État principal d'un stage 3D : orchestre plateau, véhicules, thèmes, ciel, lumières, effets,
 * caméra, sélection, conduite et cinématique de sortie.
 * Couche : écran / état applicatif (un écran = un AppState, aucune règle de jeu dupliquée).
 * Concepts POO : héritage ({@code BaseAppState}), polymorphisme ({@code GameListener}, {@code Theme}), composition.
 */
public class GameState extends BaseAppState implements GameListener {

    private static final String DEFAULT_LEVEL = Constants.LEVEL_DIR + "garden/level-01.lvl";
    private static final String MAP_HINT = "RequestHint";

    private final String levelPath;
    private final Level providedLevel;
    private final Quality quality;
    private final Runnable onLevelFinished;
    private final Map<String, VehicleNode> vehicleNodes = new HashMap<>();

    // POO : composition — assemblage de tous les sous-systèmes visuels et interactifs du stage
    private SimpleApplication app;
    private Node stageNode;
    private Node vehiclesRoot;
    private BoardNode boardNode;
    private ModelCatalog modelCatalog;
    private VehicleFactory vehicleFactory;
    private Theme theme;
    private Sky sky;
    private BasicLights basicLights;
    private AmbientTraffic ambientTraffic;
    private Effects effects;
    private CameraController cameraController;
    private VehicleSelector vehicleSelector;
    private InputMapper inputMapper;
    private ExitCutscene exitCutscene;
    private HintOverlay hintOverlay;
    private ActionListener hintKeyListener;

    private Level level;
    private Board board;
    private GameSession gameSession;
    private VehicleNode targetCarNode;
    private boolean victoryTriggered = false;

    /**
     * Crée un stage de démonstration sur le niveau 1 en qualité moyenne.
     */
    public GameState() {
        this(DEFAULT_LEVEL, Quality.MEDIUM, null);
    }

    /**
     * Crée un stage complet pour un niveau, une qualité graphique et un rappel de fin.
     *
     * @param levelPath       chemin relatif vers le fichier {@code .lvl} dans les assets
     * @param quality         préréglage de densité et d'effets
     * @param onLevelFinished callback invoqué après la cinématique de sortie (écran de résultat de B)
     */
    public GameState(String levelPath, Quality quality, Runnable onLevelFinished) {
        this.levelPath = levelPath;
        this.providedLevel = null;
        this.quality = quality;
        this.onLevelFinished = onLevelFinished;
    }

    /**
     * Crée un stage directement à partir d'un {@link Level} en mémoire (ex. test depuis l'éditeur).
     *
     * @param main       application principale
     * @param level      niveau déjà construit
     * @param editorTest {@code true} si lancé en test depuis l'éditeur
     * @param fromEditor {@code true} pour retourner à l'éditeur à la fin
     */
    public GameState(ma.estk.gridlock3d.Main main, Level level, boolean editorTest, boolean fromEditor) {
        this.levelPath = null;
        this.providedLevel = level;
        this.quality = Quality.MEDIUM;
        this.onLevelFinished = fromEditor ? () -> main.switchScreenWithFade(new EditorState(main, level.getInitialBoard(), level.getName())) : null;
    }

    @Override
    protected void initialize(Application application) {
        this.app = (SimpleApplication) application;
        this.stageNode = new Node("GameStage");
        this.vehiclesRoot = new Node("VehiclesRoot");
        this.modelCatalog = new ModelCatalog(app.getAssetManager());

        this.level = (providedLevel != null) ? providedLevel : LevelParser.parse(levelPath);
        this.board = level.board;
        this.gameSession = new GameSession(level);
        this.gameSession.addListener(this);

        initEnvironmentAndBoard();
        spawnVehicles();
        initControllers();
    }

    private void initEnvironmentAndBoard() {
        boolean isTown = (level.world == World.TOWN);
        // POO : polymorphisme — Theme pointe vers GardenTheme ou TownTheme sans changer le reste du code
        this.theme = isTown ? new TownTheme(modelCatalog) : new GardenTheme(modelCatalog);
        this.theme.apply(stageNode, app.getAssetManager(), app.getViewPort(), level.id, quality);

        this.sky = new Sky();
        this.sky.attach(stageNode, app.getAssetManager(), app.getViewPort(), isTown, theme.horizonColor());

        this.basicLights = new BasicLights();
        this.basicLights.attach(stageNode, theme.sunColor());

        this.boardNode = new BoardNode(app.getAssetManager());
        this.stageNode.attachChild(boardNode);
        this.stageNode.attachChild(vehiclesRoot);

        if (isTown) {
            this.ambientTraffic = new AmbientTraffic(modelCatalog);
            this.ambientTraffic.attach(stageNode);
        }
        this.effects = new Effects(app.getAssetManager(), quality);
        this.effects.attach(stageNode);
    }

    private void spawnVehicles() {
        this.vehicleFactory = new VehicleFactory(app.getAssetManager(), modelCatalog, true);
        for (Vehicle vehicle : board.getVehicles()) {
            VehicleNode node = vehicleFactory.create(vehicle);
            node.addControl(new VehicleDriveControl(node, vehicle, board, this::handleMoveCommitted));
            vehiclesRoot.attachChild(node);
            vehicleNodes.put(String.valueOf(vehicle.getId()), node);
            if (vehicle.isTarget()) {
                this.targetCarNode = node;
            }
        }
    }

    private void initControllers() {
        this.cameraController = new CameraController(app);
        this.vehicleSelector = new VehicleSelector(
                app.getCamera(), app.getInputManager(), vehiclesRoot, this::onVehicleSelected);
        this.vehicleSelector.setOnFirstSelection(() -> gameSession.startTimer());
        this.inputMapper = new InputMapper(
                app.getInputManager(), cameraController, KeyLayout.AUTO,
                new InputMapper.DriveInputListener() {
                    @Override
                    public void onDirectionPressed(Direction direction) {
                        handleDrivePressed(direction);
                    }

                    @Override
                    public void onDirectionReleased() {
                        handleDriveReleased();
                    }
                });
        this.hintOverlay = new HintOverlay(app, stageNode);
        this.hintKeyListener = (name, isPressed, tpf) -> {
            if (isPressed && MAP_HINT.equals(name) && !victoryTriggered) {
                hintOverlay.requestHint(board, vehicleNodes);
            }
        };
        app.getInputManager().addMapping(MAP_HINT, new KeyTrigger(KeyInput.KEY_H));
        app.getInputManager().addListener(hintKeyListener, MAP_HINT);
    }

    private void onVehicleSelected(VehicleNode node) {
        if (effects != null) {
            effects.onVehicleSelected(node);
        }
        // TODO(B) : appeler SoundManager pour jouer engine_start.wav à la sélection
    }

    private void handleDrivePressed(Direction direction) {
        VehicleNode selected = vehicleSelector.getSelectedNode();
        if (selected == null || victoryTriggered) {
            return;
        }
        VehicleDriveControl control = selected.getControl(VehicleDriveControl.class);
        if (control != null) {
            control.startDrive(direction);
        }
    }

    private void handleDriveReleased() {
        VehicleNode selected = vehicleSelector.getSelectedNode();
        if (selected == null) {
            return;
        }
        VehicleDriveControl control = selected.getControl(VehicleDriveControl.class);
        if (control != null) {
            control.stopDrive();
        }
    }

    private void handleMoveCommitted(Vehicle vehicle, Direction direction, int steps) {
        if (effects != null) {
            effects.triggerSuspensionBounce();
        }
        gameSession.tryMove(vehicle, direction);
        if (!victoryTriggered && (board.isSolved() || gameSession.checkVictory())) {
            onVictory();
        }
    }

    // POO : patron Observateur — réaction aux événements du modèle
    @Override
    public void onMove() {
        if (hintOverlay != null) {
            hintOverlay.clear();
        }
        for (Vehicle vehicle : board.getVehicles()) {
            VehicleNode node = vehicleNodes.get(String.valueOf(vehicle.getId()));
            if (node != null) {
                boolean horiz = vehicle.getOrientation() == Orientation.HORIZONTAL;
                Vector3f synced = BoardNode.vehicleCenter(
                        vehicle.getRow(), vehicle.getCol(), vehicle.getLength(), horiz);
                node.setLocalTranslation(synced);
            }
        }
    }

    @Override
    public void onVictory() {
        if (victoryTriggered || targetCarNode == null) {
            return;
        }
        victoryTriggered = true;
        if (hintOverlay != null) {
            hintOverlay.clear();
        }
        cameraController.setEnabled(false);
        vehicleSelector.setEnabled(false);
        inputMapper.setEnabled(false);
        this.exitCutscene = new ExitCutscene(app, targetCarNode, onLevelFinished);
        this.exitCutscene.start();
    }

    @Override
    protected void onEnable() {
        if (app != null && stageNode != null) {
            app.getRootNode().attachChild(stageNode);
        }
    }

    @Override
    protected void onDisable() {
        if (app != null && stageNode != null) {
            app.getRootNode().detachChild(stageNode);
        }
    }

    @Override
    public void update(float tpf) {
        if (cameraController != null && !victoryTriggered) {
            cameraController.update(tpf);
        }
        if (effects != null) {
            effects.update(tpf);
        }
        if (exitCutscene != null) {
            exitCutscene.update(tpf);
        }
        if (hintOverlay != null) {
            hintOverlay.update(tpf);
        }
    }

    @Override
    protected void cleanup(Application application) {
        if (hintOverlay != null) {
            hintOverlay.close();
            hintOverlay = null;
        }
        if (app != null && hintKeyListener != null) {
            app.getInputManager().removeListener(hintKeyListener);
            if (app.getInputManager().hasMapping(MAP_HINT)) {
                app.getInputManager().deleteMapping(MAP_HINT);
            }
            hintKeyListener = null;
        }
        if (inputMapper != null) {
            inputMapper.cleanup();
        }
        if (vehicleSelector != null) {
            vehicleSelector.cleanup();
        }
        if (cameraController != null) {
            cameraController.cleanup(app);
        }
        if (exitCutscene != null) {
            exitCutscene.cleanup();
        }
        cleanupSceneNodes();
    }

    private void cleanupSceneNodes() {
        if (effects != null) {
            effects.cleanup(stageNode);
        }
        if (ambientTraffic != null) {
            ambientTraffic.cleanup(stageNode);
        }
        if (basicLights != null) {
            basicLights.cleanup(stageNode);
        }
        if (sky != null) {
            sky.cleanup(stageNode);
        }
        if (theme != null) {
            theme.cleanup(stageNode);
        }
        if (modelCatalog != null) {
            modelCatalog.clear();
        }
        vehicleNodes.clear();
        if (stageNode != null) {
            stageNode.detachAllChildren();
            if (app != null) {
                app.getRootNode().detachChild(stageNode);
            }
        }
    }

    /** @return le nœud racine de la scène du stage */
    public Node getStageNode() {
        return stageNode;
    }

    /** @return le plateau 3D 6×6 */
    public BoardNode getBoardNode() {
        return boardNode;
    }
}
