package ma.estk.gridlock3d.app;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.collision.CollisionResults;
import com.jme3.input.controls.ActionListener;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Plane;
import com.jme3.math.Ray;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.TextField;
import com.simsilica.lemur.component.QuadBackgroundComponent;
import com.simsilica.lemur.component.SpringGridLayout;
import ma.estk.gridlock3d.Main;
import ma.estk.gridlock3d.control.InputMapper;
import ma.estk.gridlock3d.db.CustomLevelDao;
import ma.estk.gridlock3d.io.LevelFormatException;
import ma.estk.gridlock3d.io.LevelValidator;
import ma.estk.gridlock3d.io.LevelWriter;
import ma.estk.gridlock3d.model.Board;
import ma.estk.gridlock3d.model.Car;
import ma.estk.gridlock3d.model.Level;
import ma.estk.gridlock3d.model.Orientation;
import ma.estk.gridlock3d.model.TargetCar;
import ma.estk.gridlock3d.model.Truck;
import ma.estk.gridlock3d.model.Vehicle;
import ma.estk.gridlock3d.model.World;
import ma.estk.gridlock3d.scene.BoardNode;
import ma.estk.gridlock3d.scene.GardenTheme;
import ma.estk.gridlock3d.scene.ModelCatalog;
import ma.estk.gridlock3d.scene.Quality;
import ma.estk.gridlock3d.scene.VehicleFactory;
import ma.estk.gridlock3d.ui.MenuPanel;
import ma.estk.gridlock3d.util.Constants;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;

/**
 * Éditeur de niveaux 3D intégré (Phase 9 : T9.1, T9.2, T9.3).
 * Vue du dessus, placement/rotation/suppression sans chevauchement, validation BFS,
 * test direct, enregistrement fichier .lvl + SQLite et chargement.
 */
public class EditorState extends BaseAppState implements ActionListener {

    private enum Tool {
        TARGET, CAR, TRUCK, ROTATE, DELETE
    }

    private final Main main;
    private Board board;
    private String initialName;

    private final Node sceneRoot = new Node("EditorScene");
    private final Node vehiclesRoot = new Node("EditorVehicles");
    private ModelCatalog catalog;
    private GardenTheme gardenTheme;
    private VehicleFactory factory;

    private Tool activeTool = Tool.CAR;
    private Orientation activeOrientation = Orientation.HORIZONTAL;
    private Integer lastValidatedOptimal = null;

    private Container toolbar;
    private Container loadOverlay;
    private TextField nameField;
    private Label statusLabel;
    private Button orientationBtn;
    private Button toolTargetBtn;
    private Button toolCarBtn;
    private Button toolTruckBtn;
    private Button toolRotateBtn;
    private Button toolDeleteBtn;

    public EditorState(Main main) {
        this(main, defaultBoard(), "Mon Niveau");
    }

    public EditorState(Main main, Board initialBoard, String initialName) {
        this.main = main;
        this.board = initialBoard.copy();
        this.initialName = initialName == null || initialName.isBlank() ? "Mon Niveau" : initialName;
    }

    private static Board defaultBoard() {
        return new Board(List.of(new TargetCar(Constants.EXIT_ROW, 1)));
    }

    @Override
    protected void initialize(Application app) {
        main.getLighting().applyWorldAtmosphere(World.GARDEN);
        main.getSoundManager().playMenuMusic();

        this.catalog = new ModelCatalog(app.getAssetManager());
        this.factory = new VehicleFactory(app.getAssetManager(), catalog, true);
        this.gardenTheme = new GardenTheme(catalog);
        this.gardenTheme.apply(sceneRoot, app.getAssetManager(), app.getViewPort(), 1L, Quality.LOW);
        sceneRoot.attachChild(new BoardNode(app.getAssetManager()));
        sceneRoot.attachChild(vehiclesRoot);
        rebuildVehicles();

        // Caméra vue du dessus centrée légèrement à droite pour laisser place à la barre latérale
        main.getCamera().setLocation(new Vector3f(-2.6f, 22.5f, 0.01f));
        main.getCamera().lookAt(new Vector3f(-2.6f, 0f, 0f), new Vector3f(0f, 0f, -1f));

        buildUi();
        refreshToolHighlights();
    }

    private void buildUi() {
        toolbar = MenuPanel.createCard(16, 18, MenuPanel.PANEL_BG);
        toolbar.addChild(MenuPanel.createTitle("EDITEUR DE NIVEAUX", 20f));

        toolbar.addChild(MenuPanel.createSubtitle("Nom du niveau :", 13f, ColorRGBA.LightGray));
        nameField = new TextField(initialName);
        nameField.setPreferredWidth(230f);
        nameField.setFontSize(14f);
        toolbar.addChild(nameField);

        toolTargetBtn = MenuPanel.createButton("Voiture cible (R)", MenuPanel.NEUTRAL_BTN, 14f, () -> selectTool(Tool.TARGET));
        toolCarBtn = MenuPanel.createButton("Voiture (2 cases)", MenuPanel.NEUTRAL_BTN, 14f, () -> selectTool(Tool.CAR));
        toolTruckBtn = MenuPanel.createButton("Camion (3 cases)", MenuPanel.NEUTRAL_BTN, 14f, () -> selectTool(Tool.TRUCK));
        toolRotateBtn = MenuPanel.createButton("Tourner un vehicule", MenuPanel.NEUTRAL_BTN, 14f, () -> selectTool(Tool.ROTATE));
        toolDeleteBtn = MenuPanel.createButton("Supprimer", MenuPanel.NEUTRAL_BTN, 14f, () -> selectTool(Tool.DELETE));
        orientationBtn = MenuPanel.createButton("Orientation : HORIZONTAL", MenuPanel.ACCENT_BLUE, 14f, this::toggleOrientation);

        toolbar.addChild(toolTargetBtn);
        toolbar.addChild(toolCarBtn);
        toolbar.addChild(toolTruckBtn);
        toolbar.addChild(toolRotateBtn);
        toolbar.addChild(toolDeleteBtn);
        toolbar.addChild(orientationBtn);

        toolbar.addChild(MenuPanel.createButton("Valider (BFS)", MenuPanel.ACCENT_GREEN, 15f, this::validateLevel));
        toolbar.addChild(MenuPanel.createButton("Tester le niveau", MenuPanel.ACCENT_AMBER, 15f, this::testLevel));
        toolbar.addChild(MenuPanel.createButton("Enregistrer", MenuPanel.ACCENT_BLUE, 15f, this::saveLevel));
        toolbar.addChild(MenuPanel.createButton("Charger...", MenuPanel.NEUTRAL_BTN, 14f, this::openLoadDialog));
        toolbar.addChild(MenuPanel.createButton("Reinitialiser grille", MenuPanel.NEUTRAL_BTN, 14f, this::clearBoard));
        toolbar.addChild(MenuPanel.createButton("Retour au menu", MenuPanel.ACCENT_RED, 14f, () -> {
            main.getSoundManager().playClick();
            main.switchScreen(new MenuState(main));
        }));

        statusLabel = MenuPanel.createSubtitle(
                "Cliquez sur la grille 6x6 pour poser.",
                13f, new ColorRGBA(0.76f, 0.90f, 1.0f, 1f));
        toolbar.addChild(statusLabel);

        toolbar.setLocalTranslation(14f, main.getCamera().getHeight() - 14f, 5f);
    }

    private void selectTool(Tool t) {
        main.getSoundManager().playClick();
        this.activeTool = t;
        refreshToolHighlights();
    }

    private void toggleOrientation() {
        main.getSoundManager().playClick();
        activeOrientation = (activeOrientation == Orientation.HORIZONTAL)
                ? Orientation.VERTICAL
                : Orientation.HORIZONTAL;
        orientationBtn.setText("Orientation : " + activeOrientation.name());
    }

    private void refreshToolHighlights() {
        toolTargetBtn.setBackground(new QuadBackgroundComponent(
                activeTool == Tool.TARGET ? MenuPanel.ACCENT_RED : MenuPanel.NEUTRAL_BTN));
        toolCarBtn.setBackground(new QuadBackgroundComponent(
                activeTool == Tool.CAR ? MenuPanel.ACCENT_GREEN : MenuPanel.NEUTRAL_BTN));
        toolTruckBtn.setBackground(new QuadBackgroundComponent(
                activeTool == Tool.TRUCK ? MenuPanel.ACCENT_GREEN : MenuPanel.NEUTRAL_BTN));
        toolRotateBtn.setBackground(new QuadBackgroundComponent(
                activeTool == Tool.ROTATE ? MenuPanel.ACCENT_AMBER : MenuPanel.NEUTRAL_BTN));
        toolDeleteBtn.setBackground(new QuadBackgroundComponent(
                activeTool == Tool.DELETE ? MenuPanel.ACCENT_RED : MenuPanel.NEUTRAL_BTN));
    }

    private void rebuildVehicles() {
        vehiclesRoot.detachAllChildren();
        for (Vehicle v : board.getVehicles()) {
            vehiclesRoot.attachChild(factory.create(v));
        }
    }

    private boolean validateLevel() {
        main.getSoundManager().playClick();
        try {
            int optimal = LevelValidator.validateSolvable(board);
            lastValidatedOptimal = optimal;
            setStatus("Valide ! Resoluble en " + optimal + " coups.", new ColorRGBA(0.45f, 0.98f, 0.62f, 1f));
            return true;
        } catch (LevelFormatException e) {
            lastValidatedOptimal = null;
            setStatus("Impossible : " + e.getMessage(), new ColorRGBA(1.0f, 0.45f, 0.45f, 1f));
            return false;
        }
    }

    private void testLevel() {
        if (!validateLevel()) {
            return;
        }
        String name = getSafeLevelName();
        int opt = lastValidatedOptimal != null ? lastValidatedOptimal : 1;
        Level custom = new Level(99, name, World.GARDEN, 30, 60, board, opt, "editor-test");
        main.switchScreen(new GameState(main, custom, true, true));
    }

    private void saveLevel() {
        if (!validateLevel()) {
            return;
        }
        String name = getSafeLevelName();
        String slug = name.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (slug.isEmpty()) {
            slug = "niveau";
        }
        Path customDir = java.nio.file.Paths.get(System.getProperty("user.home"), ".gridlock3d", "custom-levels");
        Path file = customDir.resolve(slug + "-" + System.currentTimeMillis() + ".lvl");
        try {
            Level lvl = new Level(1, name, World.GARDEN, 30, 60, board, lastValidatedOptimal, file.toString());
            LevelWriter.write(lvl, file);
            main.getCustomLevelDao().save(name, board.toGridString(), lastValidatedOptimal);
            setStatus("Enregistre (" + lastValidatedOptimal + " coups) !", new ColorRGBA(0.45f, 0.98f, 0.62f, 1f));
        } catch (IOException | SQLException e) {
            setStatus("Erreur sauvegarde : " + e.getMessage(), new ColorRGBA(1.0f, 0.45f, 0.45f, 1f));
        }
    }

    private void openLoadDialog() {
        main.getSoundManager().playClick();
        closeLoadDialog();

        loadOverlay = MenuPanel.createCard(20, 26, MenuPanel.CARD_BG);
        loadOverlay.addChild(MenuPanel.createTitle("CHARGER UN NIVEAU", 22f));

        try {
            List<CustomLevelDao.CustomLevelRecord> records = main.getCustomLevelDao().listAll();
            if (records.isEmpty()) {
                loadOverlay.addChild(MenuPanel.createSubtitle("Aucun niveau sauvegarde.", 14f, ColorRGBA.LightGray));
            } else {
                int max = Math.min(7, records.size());
                for (int i = 0; i < max; i++) {
                    CustomLevelDao.CustomLevelRecord r = records.get(i);
                    Container row = new Container(new SpringGridLayout(Axis.X, Axis.Y, FillMode.None, FillMode.None));
                    row.setInsets(new Insets3f(4, 4, 4, 4));
                    row.addChild(MenuPanel.createSubtitle(
                            r.name() + " (" + (r.optimalMoves() == null ? "?" : r.optimalMoves()) + " coups)",
                            14f, ColorRGBA.White));
                    row.addChild(MenuPanel.createButton("Charger", MenuPanel.ACCENT_GREEN, 13f, () -> {
                        board = Board.fromGridString(r.grid36());
                        nameField.setText(r.name());
                        lastValidatedOptimal = r.optimalMoves();
                        rebuildVehicles();
                        closeLoadDialog();
                        setStatus("Niveau '" + r.name() + "' charge.", new ColorRGBA(0.55f, 0.92f, 1.0f, 1f));
                    }));
                    loadOverlay.addChild(row);
                }
            }
        } catch (SQLException e) {
            loadOverlay.addChild(MenuPanel.createSubtitle("Erreur DB : " + e.getMessage(), 14f, ColorRGBA.Red));
        }

        loadOverlay.addChild(MenuPanel.createButton("Fermer", MenuPanel.NEUTRAL_BTN, 14f, this::closeLoadDialog));
        MenuPanel.centerOnScreen(loadOverlay, main.getCamera().getWidth(), main.getCamera().getHeight());
        main.getGuiNode().attachChild(loadOverlay);
    }

    private void closeLoadDialog() {
        if (loadOverlay != null) {
            main.getGuiNode().detachChild(loadOverlay);
            loadOverlay = null;
        }
    }

    private void clearBoard() {
        main.getSoundManager().playClick();
        board = defaultBoard();
        lastValidatedOptimal = null;
        rebuildVehicles();
        setStatus("Grille reinitialisee.", new ColorRGBA(0.76f, 0.90f, 1.0f, 1f));
    }

    private String getSafeLevelName() {
        String txt = nameField.getText();
        return (txt == null || txt.isBlank()) ? "Mon Niveau" : txt.trim();
    }

    private void setStatus(String text, ColorRGBA color) {
        statusLabel.setText(text);
        statusLabel.setColor(color);
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        if (!isPressed || !InputMapper.SELECT_CLICK.equals(name)) {
            return;
        }
        if (loadOverlay != null || isCursorOverGui()) {
            return;
        }
        handleGridClick();
    }

    private boolean isCursorOverGui() {
        Vector2f cursor = main.getInputManager().getCursorPosition();
        Ray ray = new Ray(new Vector3f(cursor.x, cursor.y, 1000f), new Vector3f(0f, 0f, -1f));
        CollisionResults results = new CollisionResults();
        main.getGuiNode().collideWith(ray, results);
        return results.size() > 0;
    }

    private void handleGridClick() {
        Vector2f cursor = main.getInputManager().getCursorPosition();
        Vector3f origin = main.getCamera().getWorldCoordinates(cursor, 0f);
        Vector3f dir = main.getCamera().getWorldCoordinates(cursor, 1f).subtractLocal(origin).normalizeLocal();
        Ray ray = new Ray(origin, dir);
        Vector3f hit = new Vector3f();
        if (!ray.intersectsWherePlane(new Plane(Vector3f.UNIT_Y, 0f), hit)) {
            return;
        }

        int col = BoardNode.worldXToCol(hit.x);
        int row = BoardNode.worldZToRow(hit.z);
        if (!board.isInBounds(row, col)) {
            return;
        }

        lastValidatedOptimal = null;
        switch (activeTool) {
            case DELETE -> {
                Vehicle existing = board.getVehicleAt(row, col);
                if (existing == null) {
                    setStatus("Aucun vehicule sur cette case.", ColorRGBA.LightGray);
                } else if (existing.isTarget()) {
                    setStatus("La voiture cible 'R' est obligatoire.", new ColorRGBA(1.0f, 0.65f, 0.35f, 1f));
                } else {
                    board.removeVehicle(existing.getId());
                    rebuildVehicles();
                    main.getSoundManager().playClick();
                    setStatus("Vehicule '" + existing.getId() + "' supprime.", new ColorRGBA(0.76f, 0.90f, 1.0f, 1f));
                }
            }
            case ROTATE -> {
                Vehicle existing = board.getVehicleAt(row, col);
                if (existing == null) {
                    setStatus("Cliquez sur un vehicule a tourner.", ColorRGBA.LightGray);
                } else if (existing.isTarget()) {
                    setStatus("La voiture cible 'R' reste horizontale sur la ligne 2.", new ColorRGBA(1.0f, 0.65f, 0.35f, 1f));
                } else {
                    Orientation nextOri = existing.getOrientation() == Orientation.HORIZONTAL
                            ? Orientation.VERTICAL
                            : Orientation.HORIZONTAL;
                    Board test = board.copy();
                    test.removeVehicle(existing.getId());
                    Vehicle rotated = existing.getLength() == Constants.TRUCK_LENGTH
                            ? new Truck(existing.getId(), existing.getRow(), existing.getCol(), nextOri)
                            : new Car(existing.getId(), existing.getRow(), existing.getCol(), nextOri);
                    if (test.canPlace(rotated)) {
                        test.addVehicle(rotated);
                        board = test;
                        rebuildVehicles();
                        main.getSoundManager().playClick();
                        setStatus("Vehicule '" + existing.getId() + "' tourne.", new ColorRGBA(0.45f, 0.98f, 0.62f, 1f));
                    } else {
                        main.getSoundManager().playBump();
                        setStatus("Rotation impossible : hors grille ou chevauchement.", new ColorRGBA(1.0f, 0.45f, 0.45f, 1f));
                    }
                }
            }
            case TARGET -> {
                if (row != Constants.EXIT_ROW) {
                    main.getSoundManager().playBump();
                    setStatus("La voiture cible 'R' doit etre sur la ligne de sortie (ligne 3).", new ColorRGBA(1.0f, 0.55f, 0.35f, 1f));
                    return;
                }
                Board test = board.copy();
                test.removeVehicle(Constants.TARGET_ID);
                TargetCar candidate = new TargetCar(Constants.EXIT_ROW, col);
                if (test.canPlace(candidate)) {
                    test.addVehicle(candidate);
                    board = test;
                    rebuildVehicles();
                    main.getSoundManager().playClick();
                    setStatus("Voiture cible 'R' deplacee.", new ColorRGBA(0.45f, 0.98f, 0.62f, 1f));
                } else {
                    main.getSoundManager().playBump();
                    setStatus("Chevauchement ou hors grille pour 'R'.", new ColorRGBA(1.0f, 0.45f, 0.45f, 1f));
                }
            }
            case CAR, TRUCK -> {
                char nextId = nextAvailableId();
                if (nextId == 0) {
                    setStatus("Nombre maximal de vehicules atteint.", new ColorRGBA(1.0f, 0.45f, 0.45f, 1f));
                    return;
                }
                Vehicle candidate = (activeTool == Tool.TRUCK)
                        ? new Truck(nextId, row, col, activeOrientation)
                        : new Car(nextId, row, col, activeOrientation);
                if (board.canPlace(candidate)) {
                    board.addVehicle(candidate);
                    rebuildVehicles();
                    main.getSoundManager().playClick();
                    setStatus(candidate.getTypeLabel() + " '" + nextId + "' ajoute.", new ColorRGBA(0.45f, 0.98f, 0.62f, 1f));
                } else {
                    main.getSoundManager().playBump();
                    setStatus("Placement refuse : hors grille ou chevauchement.", new ColorRGBA(1.0f, 0.45f, 0.45f, 1f));
                }
            }
        }
    }

    private char nextAvailableId() {
        for (char c = 'A'; c <= 'Z'; c++) {
            if (c == Constants.TARGET_ID) continue;
            if (board.getVehicleById(c) == null) {
                return c;
            }
        }
        return 0;
    }

    @Override
    protected void onEnable() {
        main.getRootNode().attachChild(sceneRoot);
        main.getGuiNode().attachChild(toolbar);
        InputMapper.registerMappings(main.getInputManager());
        main.getInputManager().addListener(this, InputMapper.SELECT_CLICK);
    }

    @Override
    protected void onDisable() {
        main.getInputManager().removeListener(this);
        closeLoadDialog();
        main.getRootNode().detachChild(sceneRoot);
        main.getGuiNode().detachChild(toolbar);
    }

    @Override
    protected void cleanup(Application app) {
        if (gardenTheme != null) gardenTheme.cleanup(sceneRoot);
        if (catalog != null) catalog.clear();
        sceneRoot.detachAllChildren();
    }
}
