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
import ma.estk.gridlock3d.Main;
import ma.estk.gridlock3d.audio.SoundManager;
import ma.estk.gridlock3d.control.CameraController;
import ma.estk.gridlock3d.control.InputMapper;
import ma.estk.gridlock3d.control.KeyLayout;
import ma.estk.gridlock3d.control.VehicleDriveControl;
import ma.estk.gridlock3d.control.VehicleSelector;
import ma.estk.gridlock3d.cutscene.ExitCutscene;
import ma.estk.gridlock3d.cutscene.IntroCutscene;
import ma.estk.gridlock3d.io.LevelParser;
import ma.estk.gridlock3d.model.Board;
import ma.estk.gridlock3d.model.Direction;
import ma.estk.gridlock3d.model.GameListener;
import ma.estk.gridlock3d.model.GameSession;
import ma.estk.gridlock3d.model.Level;
import ma.estk.gridlock3d.model.Move;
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
import ma.estk.gridlock3d.ui.Hud;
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
    private static final String MAP_PAUSE = "TogglePause";
    private static final String MAP_RESTART = "RestartLevel";

    private final String levelPath;
    private final Level providedLevel;
    private final boolean editorTest;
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
    private IntroCutscene introCutscene;
    private ExitCutscene exitCutscene;
    private HintOverlay hintOverlay;
    private ActionListener hintKeyListener;
    private ActionListener stageKeyListener;
    private SoundManager soundManager;
    private Hud hud;
    private PauseState pauseState;
    private ResultState resultState;

    private Level level;
    private Board board;
    private GameSession gameSession;
    private VehicleNode targetCarNode;
    private boolean introActive = false;
    private boolean victoryTriggered = false;
    private boolean paused = false;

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
        this.editorTest = false;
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
    public GameState(Main main, Level level, boolean editorTest, boolean fromEditor) {
        this.levelPath = null;
        this.providedLevel = level;
        this.editorTest = editorTest;
        this.quality = Quality.MEDIUM;
        this.onLevelFinished = fromEditor ? () -> main.switchScreenWithFade(new EditorState(main, level.getInitialBoard(), level.getName())) : null;
    }

    @Override
    protected void initialize(Application application) {
        this.app = (SimpleApplication) application;
        this.soundManager = (application instanceof Main main) ? main.getSoundManager() : null;
        this.stageNode = new Node("GameStage");
        this.vehiclesRoot = new Node("VehiclesRoot");
        this.modelCatalog = new ModelCatalog(app.getAssetManager());

        this.level = (providedLevel != null) ? providedLevel : LevelParser.parse(levelPath);
        this.gameSession = new GameSession(level);
        // Utiliser EXCLUSIVEMENT le Board vivant de GameSession (et jamais une copie désynchronisée)
        this.board = gameSession.getBoard();
        this.gameSession.addListener(this);

        initEnvironmentAndBoard();
        spawnVehicles();
        initControllers();
        this.hud = new Hud(
                gameSession,
                app.getCamera().getWidth(),
                app.getCamera().getHeight(),
                this::togglePause,
                this::restartLevel,
                this::requestHint
        );
        if (soundManager != null) {
            soundManager.playWorldMusic(level.world);
        }
        startIntroCutscene();
    }

    private void startIntroCutscene() {
        this.introActive = true;
        setGameplayControlsEnabled(false);
        if (hud != null) {
            hud.setCullHint(com.jme3.scene.Spatial.CullHint.Always);
        }
        this.introCutscene = new IntroCutscene(app, this::onIntroFinished);
        this.introCutscene.start();
    }

    private void onIntroFinished() {
        this.introActive = false;
        if (cameraController != null) {
            cameraController.setPoseImmediate(
                    Constants.CAM_DEFAULT_YAW_DEG,
                    Constants.CAM_DEFAULT_PITCH_DEG,
                    Constants.CAM_DEFAULT_DIST);
        }
        if (hud != null) {
            hud.setCullHint(com.jme3.scene.Spatial.CullHint.Inherit);
        }
        if (!paused && !victoryTriggered) {
            setGameplayControlsEnabled(true);
        }
    }

    private void initEnvironmentAndBoard() {
        boolean isTown = (level.world == World.TOWN);
        // POO : polymorphisme — Theme pointe vers GardenTheme ou TownTheme sans changer le reste du code
        this.theme = isTown ? new TownTheme(modelCatalog) : new GardenTheme(modelCatalog);
        this.theme.apply(stageNode, app.getAssetManager(), app.getViewPort(), level.id, quality);

        this.sky = new Sky();
        boolean sunset = isTown && level.id >= 18;
        this.sky.attach(stageNode, app.getAssetManager(), app.getViewPort(), isTown, sunset, theme.horizonColor());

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
            VehicleDriveControl driveControl = new VehicleDriveControl(node, vehicle, board, this::handleMoveCommitted);
            driveControl.setSoundManager(soundManager);
            node.addControl(driveControl);
            vehiclesRoot.attachChild(node);
            vehicleNodes.put(String.valueOf(vehicle.getId()), node);
            if (vehicle.isTarget()) {
                this.targetCarNode = node;
            }
        }
    }

    private void initControllers() {
        this.cameraController = new CameraController(app);
        this.cameraController.setUrbanBoundsEnabled(theme != null && theme.isTown());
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
            if (isPressed && MAP_HINT.equals(name) && !victoryTriggered && !paused && !introActive) {
                requestHint();
            }
        };
        app.getInputManager().addMapping(MAP_HINT, new KeyTrigger(KeyInput.KEY_H));
        app.getInputManager().addListener(hintKeyListener, MAP_HINT);

        this.stageKeyListener = (name, isPressed, tpf) -> {
            if (!isPressed || victoryTriggered || introActive) {
                return;
            }
            if (MAP_PAUSE.equals(name)) {
                togglePause();
            } else if (MAP_RESTART.equals(name) && !paused) {
                restartLevel();
            }
        };
        app.getInputManager().addMapping(MAP_PAUSE, new KeyTrigger(KeyInput.KEY_ESCAPE));
        app.getInputManager().addMapping(MAP_RESTART, new KeyTrigger(KeyInput.KEY_R));
        app.getInputManager().addListener(stageKeyListener, MAP_PAUSE, MAP_RESTART);
    }

    private void requestHint() {
        if (hintOverlay != null && !victoryTriggered && !paused && !introActive) {
            hintOverlay.requestHint(board, vehicleNodes);
        }
    }

    private void togglePause() {
        if (victoryTriggered || introActive || app == null) {
            return;
        }
        if (paused) {
            resumeGame();
            return;
        }
        paused = true;
        setGameplayControlsEnabled(false);
        this.pauseState = new PauseState(this::resumeGame, this::restartLevel, this::returnToMenu);
        app.getStateManager().attach(pauseState);
    }

    private void resumeGame() {
        if (!paused) {
            return;
        }
        paused = false;
        if (pauseState != null && app != null) {
            app.getStateManager().detach(pauseState);
            pauseState = null;
        }
        if (!victoryTriggered) {
            setGameplayControlsEnabled(true);
        }
    }

    private void setGameplayControlsEnabled(boolean enabled) {
        if (cameraController != null) {
            cameraController.setEnabled(enabled);
        }
        if (vehicleSelector != null) {
            vehicleSelector.setEnabled(enabled);
        }
        if (inputMapper != null) {
            inputMapper.setEnabled(enabled);
        }
    }

    private void restartLevel() {
        if (app instanceof Main main) {
            if (providedLevel != null) {
                main.switchScreenWithFade(new GameState(main, providedLevel, editorTest, editorTest));
            } else {
                main.playLevel(level);
            }
        }
    }

    private void returnToMenu() {
        if (app instanceof Main main) {
            if (editorTest && onLevelFinished != null) {
                onLevelFinished.run();
            } else {
                main.switchScreenWithFade(new MenuState(main));
            }
        }
    }

    private void onVehicleSelected(VehicleNode node) {
        if (effects != null) {
            effects.onVehicleSelected(node);
        }
        if (soundManager != null) {
            soundManager.playEngineStart();
        }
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
        // Envoyer le nombre EXACT de cases glissées (delta = steps * signe de direction)
        int signedDelta = steps * direction.deltaSign();
        gameSession.tryMove(vehicle.getId(), signedDelta);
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
        syncVehiclesToBoard(false);
    }

    @Override
    public void onMoveUndone(Move undoneMove, int moveCount) {
        syncVehiclesToBoard(false);
    }

    @Override
    public void onSessionReset() {
        this.board = gameSession.getBoard();
        syncVehiclesToBoard(true);
    }

    private void syncVehiclesToBoard(boolean includeTargetDuringVictory) {
        Board liveBoard = gameSession.getBoard();
        for (Vehicle vehicle : liveBoard.getVehicles()) {
            VehicleNode node = vehicleNodes.get(String.valueOf(vehicle.getId()));
            if (node == null) {
                continue;
            }
            if (victoryTriggered && node == targetCarNode && !includeTargetDuringVictory) {
                continue;
            }
            boolean horiz = vehicle.getOrientation() == Orientation.HORIZONTAL;
            Vector3f synced = BoardNode.vehicleCenter(
                    vehicle.getRow(), vehicle.getCol(), vehicle.getLength(), horiz);
            node.setLocalTranslation(synced);
        }
    }

    @Override
    public void onVictory() {
        if (victoryTriggered || targetCarNode == null) {
            return;
        }
        // Figer chaque véhicule à sa position réelle finale AVANT de lancer la sortie
        syncVehiclesToBoard(true);
        victoryTriggered = true;
        if (paused) {
            resumeGame();
        }
        if (hintOverlay != null) {
            hintOverlay.clear();
        }
        if (soundManager != null) {
            soundManager.playWin();
        }
        setGameplayControlsEnabled(false);
        for (VehicleNode node : vehicleNodes.values()) {
            VehicleDriveControl ctrl = node.getControl(VehicleDriveControl.class);
            if (ctrl != null) {
                ctrl.setEnabled(false);
            }
        }
        Runnable afterCutscene = (app instanceof Main main)
                ? () -> showResultScreen(main)
                : onLevelFinished;
        boolean isTown = (theme != null && theme.isTown());
        this.exitCutscene = new ExitCutscene(app, targetCarNode, isTown, ambientTraffic, afterCutscene);
        this.exitCutscene.start();
    }

    private void showResultScreen(Main main) {
        if (resultState != null) {
            return;
        }
        int prevId = level.getId() - 1;
        int nextId = level.getId() + 1;
        Runnable onPrev = (!editorTest && prevId >= 1)
                ? () -> main.getLevelRepository().getOfficialLevel(prevId).ifPresent(main::playLevel)
                : null;
        Runnable onNext = (!editorTest && nextId <= ma.estk.gridlock3d.io.LevelRepository.TOTAL_OFFICIAL_LEVELS)
                ? () -> main.getLevelRepository().getOfficialLevel(nextId).ifPresent(main::playLevel)
                : null;
        this.resultState = new ResultState(
                level,
                gameSession.getMoveCount(),
                gameSession.getElapsedMs(),
                main.getProgressDao(),
                !editorTest,
                soundManager != null ? soundManager::playStar : null,
                onPrev,
                this::restartLevel,
                onNext,
                this::returnToMenu
        );
        app.getStateManager().attach(resultState);
    }

    @Override
    protected void onEnable() {
        if (app != null && stageNode != null) {
            app.getRootNode().attachChild(stageNode);
        }
        if (app != null && hud != null) {
            app.getGuiNode().attachChild(hud);
        }
    }

    @Override
    protected void onDisable() {
        if (app != null && stageNode != null) {
            app.getRootNode().detachChild(stageNode);
        }
        if (app != null && hud != null) {
            app.getGuiNode().detachChild(hud);
        }
    }

    @Override
    public void update(float tpf) {
        if (introActive && introCutscene != null) {
            introCutscene.update(tpf);
            return;
        }
        if (hud != null && !paused) {
            hud.update(tpf);
        }
        if (cameraController != null && !victoryTriggered && !paused) {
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
        if (introCutscene != null) {
            introCutscene.cleanup();
            introCutscene = null;
        }
        if (pauseState != null && app != null) {
            app.getStateManager().detach(pauseState);
            pauseState = null;
        }
        if (resultState != null && app != null) {
            app.getStateManager().detach(resultState);
            resultState = null;
        }
        if (hud != null) {
            hud.dispose();
            hud = null;
        }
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
        if (app != null && stageKeyListener != null) {
            app.getInputManager().removeListener(stageKeyListener);
            if (app.getInputManager().hasMapping(MAP_PAUSE)) {
                app.getInputManager().deleteMapping(MAP_PAUSE);
            }
            if (app.getInputManager().hasMapping(MAP_RESTART)) {
                app.getInputManager().deleteMapping(MAP_RESTART);
            }
            stageKeyListener = null;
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
