package ma.estk.gridlock3d.app;

import com.jme3.app.SimpleApplication;
import com.jme3.font.BitmapText;
import com.jme3.input.KeyInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.system.AppSettings;
import ma.estk.gridlock3d.control.CameraController;
import ma.estk.gridlock3d.control.VehicleSelector;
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
import ma.estk.gridlock3d.scene.VehicleNode;
import ma.estk.gridlock3d.util.Constants;

/**
 * Lanceur d'aperçu autonome réservé au Membre C pour visualiser les deux mondes 3D
 * (Jardin et Petite Ville) sans dépendre des classes de Membre A ni de Membre B.
 * Couche : aperçu visuel local (aucune logique métier, aucun import de {@code model/}).
 * Concepts POO : héritage ({@code extends SimpleApplication}) et polymorphisme ({@link Theme}).
 */
public class WorldPreviewApp extends SimpleApplication implements ActionListener {

    private static final String MAP_GARDEN = "PreviewGarden";
    private static final String MAP_TOWN_DAY = "PreviewTownDay";
    private static final String MAP_TOWN_SUNSET = "PreviewTownSunset";
    private static final String MAP_NEXT_WORLD = "PreviewNextWorld";
    private static final String MAP_CYCLE_QUALITY = "PreviewCycleQuality";

    private enum WorldPreset {
        GARDEN("Monde 1 : Jardin (niveau 1)", false, 1L),
        TOWN_DAY("Monde 2 : Petite Ville - apres-midi (niveau 12)", true, 12L),
        TOWN_SUNSET("Monde 2 : Petite Ville - coucher de soleil (niveau 19)", true, 19L);

        final String label;
        final boolean town;
        final long seed;

        WorldPreset(String label, boolean town, long seed) {
            this.label = label;
            this.town = town;
            this.seed = seed;
        }

        WorldPreset next() {
            WorldPreset[] values = values();
            return values[(ordinal() + 1) % values.length];
        }
    }

    private Node stageNode;
    private Node vehiclesRoot;
    private ModelCatalog modelCatalog;
    private BoardNode boardNode;
    private Theme currentTheme;
    private Sky sky;
    private BasicLights basicLights;
    private AmbientTraffic ambientTraffic;
    private Effects effects;
    private CameraController cameraController;
    private VehicleSelector vehicleSelector;
    private BitmapText hudText;

    private WorldPreset activePreset = WorldPreset.GARDEN;
    private Quality quality = Quality.MEDIUM;

    /**
     * Démarre l'aperçu 3D autonome avec {@code ./gradlew run -Ppreview}.
     *
     * @param args arguments éventuels de ligne de commande
     */
    public static void main(String[] args) {
        WorldPreviewApp app = new WorldPreviewApp();
        AppSettings settings = new AppSettings(true);
        settings.setTitle(Constants.WINDOW_TITLE + " - Apercu des mondes (Membre C)");
        settings.setResolution(Constants.WINDOW_WIDTH, Constants.WINDOW_HEIGHT);
        settings.setSamples(Constants.MSAA_SAMPLES);
        settings.setResizable(true);
        app.setSettings(settings);
        app.setShowSettings(false);
        app.start();
    }

    @Override
    public void simpleInitApp() {
        flyCam.setEnabled(false);
        inputManager.setCursorVisible(true);
        setDisplayFps(Constants.DEBUG_MODE);
        setDisplayStatView(false);

        this.stageNode = new Node("PreviewStage");
        this.vehiclesRoot = new Node("PreviewVehicles");
        this.modelCatalog = new ModelCatalog(assetManager);
        this.sky = new Sky();
        this.basicLights = new BasicLights();
        this.ambientTraffic = new AmbientTraffic(modelCatalog);
        this.boardNode = new BoardNode(assetManager);

        this.stageNode.attachChild(boardNode);
        this.stageNode.attachChild(vehiclesRoot);
        rootNode.attachChild(stageNode);

        spawnSampleVehicles();
        initControllers();
        initHud();
        registerPreviewKeys();
        applyPreset(WorldPreset.GARDEN);
    }

    private void spawnSampleVehicles() {
        addPreviewVehicle("R", 2, 1, 2, true, true);
        addPreviewVehicle("A", 0, 0, 2, true, false);
        addPreviewVehicle("B", 0, 3, 3, false, false);
        addPreviewVehicle("C", 3, 0, 3, false, false);
        addPreviewVehicle("D", 4, 2, 2, true, false);
        addPreviewVehicle("E", 1, 5, 3, false, false);
    }

    private void addPreviewVehicle(String id, int row, int col, int length,
                                   boolean horizontal, boolean target) {
        Spatial visual = modelCatalog.loadVehicle(id, length, target);
        VehicleNode node = new VehicleNode(id, length, horizontal, target, visual, assetManager);
        node.setLocalTranslation(BoardNode.vehicleCenter(row, col, length, horizontal));
        if (horizontal) {
            node.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_Y));
        }
        vehiclesRoot.attachChild(node);
    }

    private void initControllers() {
        this.cameraController = new CameraController(this);
        this.vehicleSelector = new VehicleSelector(
                cam, inputManager, vehiclesRoot,
                selected -> {
                    if (effects != null) {
                        effects.onVehicleSelected(selected);
                    }
                });
    }

    private void initHud() {
        this.hudText = new BitmapText(guiFont);
        hudText.setSize(guiFont.getCharSet().getRenderedSize() * 1.15f);
        hudText.setColor(ColorRGBA.White);
        hudText.setLocalTranslation(16f, settings.getHeight() - 16f, 0f);
        guiNode.attachChild(hudText);
    }

    private void registerPreviewKeys() {
        inputManager.addMapping(MAP_GARDEN, new KeyTrigger(KeyInput.KEY_1));
        inputManager.addMapping(MAP_TOWN_DAY, new KeyTrigger(KeyInput.KEY_2));
        inputManager.addMapping(MAP_TOWN_SUNSET, new KeyTrigger(KeyInput.KEY_3));
        inputManager.addMapping(MAP_NEXT_WORLD, new KeyTrigger(KeyInput.KEY_T));
        inputManager.addMapping(MAP_CYCLE_QUALITY, new KeyTrigger(KeyInput.KEY_Q));
        inputManager.addListener(this,
                MAP_GARDEN, MAP_TOWN_DAY, MAP_TOWN_SUNSET, MAP_NEXT_WORLD, MAP_CYCLE_QUALITY);
    }

    private void applyPreset(WorldPreset preset) {
        if (currentTheme != null) {
            currentTheme.cleanup(stageNode);
        }
        sky.cleanup(stageNode);
        basicLights.cleanup(stageNode);
        ambientTraffic.cleanup(stageNode);
        if (effects != null) {
            effects.cleanup(stageNode);
        }

        this.activePreset = preset;
        // POO : polymorphisme — Theme bascule dynamiquement entre GardenTheme et TownTheme
        this.currentTheme = preset.town ? new TownTheme(modelCatalog) : new GardenTheme(modelCatalog);
        this.currentTheme.apply(stageNode, assetManager, viewPort, preset.seed, quality);

        sky.attach(stageNode, assetManager, viewPort, preset.town, currentTheme.horizonColor());
        basicLights.attach(stageNode, currentTheme.sunColor());
        if (preset.town) {
            ambientTraffic.attach(stageNode);
        }
        this.effects = new Effects(assetManager, quality);
        this.effects.attach(stageNode);
        refreshHudText();
    }

    private void refreshHudText() {
        if (hudText == null) {
            return;
        }
        hudText.setText(activePreset.label + "  |  Qualite : " + quality.name() + "\n"
                + "[1] Jardin   [2] Ville   [3] Ville coucher de soleil   [T] Suivant   [Q] Qualite\n"
                + "Clic droit + glisser bas : voir le ciel   |   [C] Vue basse ciel   |   [V] Vue dessus   |   Molette : zoom");
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        if (!isPressed) {
            return;
        }
        if (MAP_GARDEN.equals(name)) {
            applyPreset(WorldPreset.GARDEN);
        } else if (MAP_TOWN_DAY.equals(name)) {
            applyPreset(WorldPreset.TOWN_DAY);
        } else if (MAP_TOWN_SUNSET.equals(name)) {
            applyPreset(WorldPreset.TOWN_SUNSET);
        } else if (MAP_NEXT_WORLD.equals(name)) {
            applyPreset(activePreset.next());
        } else if (MAP_CYCLE_QUALITY.equals(name)) {
            Quality[] all = Quality.values();
            this.quality = all[(quality.ordinal() + 1) % all.length];
            applyPreset(activePreset);
        }
    }

    @Override
    public void simpleUpdate(float tpf) {
        if (cameraController != null) {
            cameraController.update(tpf);
        }
        if (effects != null) {
            effects.update(tpf);
        }
    }

    @Override
    public void destroy() {
        if (cameraController != null) {
            cameraController.cleanup(this);
        }
        if (vehicleSelector != null) {
            vehicleSelector.cleanup();
        }
        super.destroy();
    }
}
