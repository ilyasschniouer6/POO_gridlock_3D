package ma.estk.gridlock3d.util;

/**
 * Constantes globales de l'application Gridlock 3D.
 * Couche : utilitaire (partagée sans dépendance jME ni logique métier).
 * Concept POO : classe utilitaire finale non instanciable (attributs statiques constants).
 */
public final class Constants {

    // POO : encapsulation du constructeur — empêche toute instanciation new Constants()
    private Constants() {
    }

    // --- Mode développement / débogage ---
    public static final boolean DEBUG_MODE = false;

    // --- Fenêtre ---
    public static final String WINDOW_TITLE = "Gridlock 3D";
    public static final int WINDOW_WIDTH = 1600;
    public static final int WINDOW_HEIGHT = 900;
    public static final int MSAA_SAMPLES = 4;

    // --- Grille et plateau ---
    public static final int BOARD_SIZE = 6;
    public static final float CELL = 2.0f;
    public static final float BOARD_WORLD_SIZE = BOARD_SIZE * CELL;
    public static final float BOARD_THICKNESS = 0.2f;
    public static final float WALL_HEIGHT = 0.18f;
    public static final float WALL_THICKNESS = 0.30f;
    public static final int EXIT_ROW = 2;

    // --- Véhicules et conduite ---
    public static final float VEHICLE_MARGIN = 0.15f;
    public static final float VEHICLE_HEIGHT = 1.0f;
    public static final float DRIVE_SPEED = 3.0f;
    public static final float SNAP_SPEED = 10.0f;

    // --- Caméra (bornes anti-passage sous le sol, angle bas autorisé pour admirer le ciel) ---
    public static final float CAM_MIN_PITCH_DEG = -18f;
    public static final float CAM_MAX_PITCH_DEG = 82f;
    public static final float CAM_TOP_PITCH_DEG = 89f;
    public static final float CAM_MIN_DIST = 6f;
    public static final float CAM_MAX_DIST = 46f;
    public static final float CAM_MIN_HEIGHT = 0.75f;
    public static final float CAM_DEFAULT_YAW_DEG = 35f;
    public static final float CAM_DEFAULT_PITCH_DEG = 38f;
    public static final float CAM_DEFAULT_DIST = 22f;
    public static final float CAM_INTRO_DURATION = 2.0f;
    public static final float CAM_SMOOTH_SPEED = 8.0f;

    // --- Chemins des assets (règle n°4 : aucun chemin en dur hors Constants) ---
    public static final String MODEL_DIR = "Models/cars/";
    public static final String NATURE_DIR = "Models/nature/";
    public static final String TOWN_DIR = "Models/town/";
    public static final String LEVEL_DIR = "Levels/";
    public static final String SOUND_DIR = "Sounds/";
    public static final String MUSIC_DIR = "Music/";
    public static final String GROUND_TEX_DIR = "Textures/ground/";
    public static final String SKY_TEX_DIR = "Textures/sky/";
    public static final String FX_TEX_DIR = "Textures/fx/";
    public static final String UI_DIR = "Interface/";
    public static final String CAPTURE_DIR = "docs/captures/camera/";

    // --- Assets précis utilisés par le monde 3D ---
    public static final String TARGET_CAR_MODEL = MODEL_DIR + "car_red.glb";
    public static final String SKY_GARDEN_HDR = SKY_TEX_DIR + "garden_day.hdr";
    public static final String SKY_TOWN_HDR = SKY_TEX_DIR + "town_afternoon.hdr";
    public static final String SKY_TOWN_SUNSET_HDR = SKY_TEX_DIR + "town_sunset.hdr";
    public static final String FX_SMOKE_TEX = FX_TEX_DIR + "smoke.png";
    public static final String FX_LIGHT_GLOW_TEX = FX_TEX_DIR + "light_glow.png";
    public static final String FX_BEAM_FAN_TEX = FX_TEX_DIR + "beam_fan.png";
    public static final String GROUND_PAVING_ALBEDO = GROUND_TEX_DIR + "paving_albedo.jpg";
    public static final String GROUND_PAVING_NORMAL = GROUND_TEX_DIR + "paving_normal.jpg";
    public static final String GROUND_PAVING_ROUGH = GROUND_TEX_DIR + "paving_rough.jpg";
    public static final String GROUND_PAVING_AO = GROUND_TEX_DIR + "paving_ao.jpg";
    public static final String GROUND_GRASS_ALBEDO = GROUND_TEX_DIR + "grass_albedo.jpg";
    public static final String GROUND_GRASS_NORMAL = GROUND_TEX_DIR + "grass_normal.jpg";
    public static final String GROUND_GRASS_ROUGH = GROUND_TEX_DIR + "grass_rough.jpg";
    public static final String GROUND_GRASS_AO = GROUND_TEX_DIR + "grass_ao.jpg";

    // --- Constantes logiques partagées (compatibilité Membre A) ---
    public static final int GRID_SIZE = BOARD_SIZE;
    public static final char EMPTY_CELL = '.';
    public static final char TARGET_ID = 'R';
    public static final int CAR_LENGTH = 2;
    public static final int TRUCK_LENGTH = 3;

    // --- Modes de touches (SettingsState / SettingsDao) ---
    public static final String KEY_MODE_CAMERA = "CAMERA";
    public static final String KEY_MODE_VEHICLE_AXIS = "VEHICLE_AXIS";
}
