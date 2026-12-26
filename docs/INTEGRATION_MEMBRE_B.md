# Guide d'intégration — Membre B (« Données & Écrans »)

Ce document recense les ajouts et corrections nécessaires dans les fichiers **appartenant aux Membres A et C** pour brancher les classes livrées par le Membre B sans les modifier directement.

---

## 1. `src/main/java/ma/estk/gridlock3d/util/Constants.java` (Membre C)

Ajouter les constantes utilisées par le modèle du Membre A (`Board`, `Car`, `Truck`, `TargetCar`, `LevelParser`, `LevelWriter`, `BfsSolver`, `Layout`) et par `SettingsState` :

```java
// --- Constantes logiques partagées (compatibilité Membre A) ---
public static final int GRID_SIZE = BOARD_SIZE;
public static final char EMPTY_CELL = '.';
public static final char TARGET_ID = 'R';
public static final int CAR_LENGTH = 2;
public static final int TRUCK_LENGTH = 3;

// --- Modes de touches (SettingsState / SettingsDao) ---
public static final String KEY_MODE_CAMERA = "CAMERA";
public static final String KEY_MODE_VEHICLE_AXIS = "VEHICLE_AXIS";
```

---

## 2. `src/main/java/ma/estk/gridlock3d/app/GameState.java` (Membre C)

### A. Brancher le HUD (`T5.1`)
Dans les attributs :
```java
private ma.estk.gridlock3d.ui.Hud hud;
```
Dans `initialize(Application)` (après `initControllers()`) :
```java
this.hud = new ma.estk.gridlock3d.ui.Hud(
        gameSession,
        app.getCamera().getWidth(),
        app.getCamera().getHeight(),
        this::openPause,
        this::restartLevel,
        null // à remplacer par HintOverlay en Phase 5 (T9.4)
);
```
Dans `onEnable()` :
```java
if (app != null && hud != null) {
    app.getGuiNode().attachChild(hud);
}
```
Dans `onDisable()` :
```java
if (app != null && hud != null) {
    app.getGuiNode().detachChild(hud);
}
```
Dans `update(float tpf)` :
```java
if (hud != null) {
    hud.update(tpf);
}
```
Dans `cleanup(Application)` :
```java
if (hud != null) {
    hud.dispose();
    hud = null;
}
```

### B. Brancher `ResultState` (`T5.4`, `T5.5`) après `ExitCutscene`
Dans `onVictory()`, le callback `onLevelFinished` passé à `ExitCutscene` peut ouvrir :
```java
new ResultState(
        level,
        gameSession.getMoveCount(),
        gameSession.getElapsedMs(),
        progressDao,
        true,
        () -> soundManager.playStar(), // Phase 4
        onPreviousLevel,
        this::restartLevel,
        onNextLevel,
        onReturnToMenu
)
```

### C. Brancher `PauseState` (`T5.6`)
Sur appui de la touche `Échap` (ou bouton Pause du HUD) :
```java
PauseState pause = new PauseState(
        () -> { /* détacher PauseState, réactiver contrôles */ },
        this::restartLevel,
        onReturnToMenu
);
app.getStateManager().attach(pause);
```

### D. Sons (`T8.1`, `TODO(B)` déjà présent ligne 177)
Dans `onVehicleSelected(VehicleNode node)` :
```java
if (soundManager != null) {
    soundManager.playEngineStart();
}
```

---

## 3. `src/main/java/ma/estk/gridlock3d/Main.java` (Commun / Point d'entrée)

Actuellement vide. Les écrans `EditorState` et `SettingsState` attendent les méthodes suivantes :
- `getSettingsDao()` → `SettingsDao`
- `getProgressDao()` → `ProgressDao`
- `getCustomLevelDao()` → `CustomLevelDao`
- `getSoundManager()` → `SoundManager` (Phase 4)
- `getLighting()` → `Lighting` (Phase 4)
- `switchScreen(BaseAppState nextState)`

Et dans `simpleInitApp()`, appeler :
```java
GuiGlobals.initialize(this);
UiStyles.applyDefaultStyles(assetManager);
```

---

## 4. Incompatibilités existantes entre Membre A et Membre C (à corriger par A/C)

- `EditorState.java:101` et `SettingsState.java:62` : appellent `new GardenTheme(app.getAssetManager())` et l'attachent comme `Spatial`, alors que `GardenTheme` implémente `Theme` (pas `Node`) et prend `ModelCatalog`.
- `EditorState.java:186` : appelle `factory.createVehicleNode(v)` (méthode réelle : `VehicleFactory.create(Vehicle)`).
- `EditorState.java:209` : appelle `new GameState(main, custom, true, true)` (constructeurs réels : `GameState()` et `GameState(String, Quality, Runnable)`).
- `EditorState.java:302,434` : appelle `InputMapper.SELECT_CLICK` et `InputMapper.registerMappings(...)` (absents de `InputMapper`).
- `EditorState.java:329-330` : appelle `BoardNode.worldXToCol/worldZToRow` (absents de `BoardNode`).
- `EditorState.java:362,384,421` : appelle `Board.TRUCK_LENGTH` et `Board.TARGET_ID` (absents de `Board`).
