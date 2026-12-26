# Guide Technique — Membre B (« Données & Écrans ») · Gridlock 3D

Ce document décrit l'ensemble des classes livrées par le **Membre B** (SQLite, UI, menus, éclairage, audio, indice asynchrone et empaquetage), leur rôle, leurs appelants et leurs méthodes principales.

---

## 1. Couche Données (`ma.estk.gridlock3d.db` — zéro import jME)

| Classe | Tâche | Rôle | Appelée par | Méthodes principales |
|---|---|---|---|---|
| `Database` | `T3.1` | Connexion SQLite (`PRAGMA foreign_keys = ON`) et création idempotente des 4 tables (`level`, `progress`, `custom_level`, `setting`). | `Main`, tous les DAOs, tests | `Database(String jdbcUrl)`, `Database(Path dbFile)`, `init()`, `getConnection()`, `close()` |
| `LevelDao` | `T3.2` | Synchronise la table `level` depuis `io/LevelRepository` et fournit les requêtes par monde/id. | `Main`, `LevelDaoTest` | `syncFromRepository(LevelRepository)`, `syncFromLevels(Collection<Level>)`, `findAll()`, `findByWorld(World)`, `findById(int)` |
| `ProgressDao` | `T3.3` | Sauvegarde des meilleurs résultats par *upsert*, total des étoiles, déblocage (R7) et réinitialisation. | `ResultState`, `WorldSelectState`, `LevelSelectState`, `SettingsState`, `ProgressDaoTest` | `saveResult(int, int, long, int)`, `getProgress(int)`, `getAllProgress()`, `getStars(int)`, `getTotalStars()`, `isUnlocked(int)`, `isWorldUnlocked(World)`, `resetAll()` |
| `SettingsDao` | `T3.4` | Persistence clé/valeur des réglages joueur (volumes, ombres, anti-aliasing, mode de touches). | `Main`, `SettingsState`, `SettingsDaoTest` | `saveSetting(String, String)`, `getSetting(String)`, `getMusicVolume()` / `setMusicVolume(float)`, `getSfxVolume()` / `setSfxVolume(float)`, `isShadowsEnabled()` / `setShadowsEnabled(boolean)`, `isAntiAliasingEnabled()` / `setAntiAliasingEnabled(boolean)`, `getKeyMode()` / `setKeyMode(String)` |
| `CustomLevelDao` | `T3.5` | CRUD des niveaux créés dans l'éditeur (validation grille 36 caractères). | `EditorState`, `CustomLevelDaoTest` | `save(String, String, Integer)`, `listAll()`, `findAll()`, `findById(int)`, `delete(int)` |

Tests unitaires (`T3.6`, base `jdbc:sqlite::memory:`) : `DatabaseTest`, `LevelDaoTest`, `ProgressDaoTest`, `SettingsDaoTest`, `CustomLevelDaoTest`.

---

## 2. Couche Interface (`ma.estk.gridlock3d.ui`)

| Classe | Tâche | Rôle | Appelée par | Méthodes principales |
|---|---|---|---|---|
| `UiStyles` | Phase 2 | Palette de couleurs, styles Lemur par défaut et formatage `MM:SS`. | `Main`, `MenuPanel`, `Hud`, `ResultPanel`, `StarsAnimation`, `HintOverlay` | `applyDefaultStyles(AssetManager)`, `formatTime(long)` |
| `MenuPanel` | Phase 2 | Fabrique partagée de panneaux, titres, sous-titres, boutons et centrage écran. | `SettingsState`, `EditorState`, `MenuState`, `WorldSelectState`, `LevelSelectState`, `PauseState`, `ResultState` | `createCard(...)`, `createTitle(...)`, `createSubtitle(...)`, `createButton(...)`, `centerOnScreen(...)` |
| `Hud` | `T5.1` | Bandeau en jeu (nom niveau, coups, optimal BFS, chrono, boutons Indice/Recommencer/Pause). | `GameState` (intégration décrite dans `INTEGRATION_MEMBRE_B.md`) | `Hud(GameSession, ...)`, `update(float)`, `refresh()`, `resize(float, float)`, `dispose()` |
| `StarsAnimation` | `T5.3` | Animation séquentielle de 1 à 3 étoiles (`star.png` / `star_empty.png`, repli Unicode). | `ResultPanel` | `update(float)`, `revealAllNow()`, `isFinished()` |
| `ResultPanel` | `T5.3` | Carte de fin de niveau : étoiles animées, temps/seuils, coups vs optimal BFS, boutons navigation. | `ResultState` | `update(float)`, `getStarsAnimation()` |
| `HintOverlay` | `T9.4` | Appelle `solver/HintService` en asynchrone (`H`), affiche halo 3D + flèche directionnelle + bandeau FR. | `GameState` | `requestHint(Board, Map<String, VehicleNode>)`, `update(float)`, `clear()`, `close()` |

---

## 3. Couche Écrans (`ma.estk.gridlock3d.app`)

| Classe | Tâche | Rôle | Appelée par | Méthodes principales |
|---|---|---|---|---|
| `MenuState` | `T6.1` | Menu principal (*Jouer*, *Éditeur*, *Paramètres*, *Quitter*) sur scène Jardin 3D orbitée. | `Main`, `EditorState`, `SettingsState`, `WorldSelectState`, `LevelSelectState` | `BaseAppState` (`initialize`, `update`, `onEnable`, `onDisable`, `cleanup`) |
| `WorldSelectState` | `T6.2`, `T6.3` | Choix du monde (*Jardin* / *Petite ville*), étoiles totales et cadenas sur *Ville* avant le niveau 10. | `MenuState`, `LevelSelectState` | `BaseAppState` |
| `LevelSelectState` | `T6.2`, `T6.3` | Grille 5 colonnes des niveaux d'un monde avec étoiles et cadenas (`ProgressDao`). | `WorldSelectState`, `Main.playLevel` | `BaseAppState` |
| `SettingsState` | `T6.4` | Réglages volumes musique/SFX, ombres, FXAA, mode de touches et effacement progression (existant révisé). | `MenuState` | `BaseAppState` |
| `PauseState` | `T5.6` | Surimpression Pause (*Reprendre*, *Recommencer*, *Retour au menu*). | `GameState` | `PauseState(onResume, onRestart, onMenu)` |
| `ResultState` | `T5.4`, `T5.5` | Calcule les étoiles (`StarRating`), sauvegarde via `ProgressDao.saveResult`, affiche `ResultPanel`. | `GameState` (après `ExitCutscene`) | `getStars()`, `BaseAppState` |
| `TransitionState` | `T6.5` | Fondu au noir entre deux écrans. | `Main.switchScreenWithFade(...)` | `TransitionState(Runnable)` |

---

## 4. Audio & Éclairage (`audio/` et `scene/`)

| Classe | Tâche | Rôle | Appelée par | Méthodes principales |
|---|---|---|---|---|
| `SoundManager` | `T8.1`, `T8.2` | SFX (`assets/Sounds/`), musiques et ambiances en boucle (`assets/Music/`), fondu enchaîné, volumes, mode muet. | `Main`, `MenuState`, `WorldSelectState`, `LevelSelectState`, `SettingsState`, `EditorState` | `playClick`, `playBump`, `playEngineStart`, `playEngineLoop`/`stopEngineLoop`, `playEngineAccel`, `playBrake`, `playHorn`, `playStar`, `playWin`, `playMenuMusic`, `playGardenMusic`, `playTownMusic`, `playWorldMusic`, `setMusicVolume`, `setSfxVolume`, `setMuted`, `update(float)`, `cleanup()` |
| `PostFx` | `T7.4`, `T7.7` | Gère `FilterPostProcessor` et le filtre anti-aliasing `FXAAFilter`. | `Lighting` | `setAntiAliasingEnabled(boolean)`, `isAntiAliasingEnabled()`, `cleanup()` |
| `Lighting` | `T7.4`, `T7.7` | Soleil, lumière ambiante, ombres `DirectionalLightShadowRenderer` (`PCF4`) et `PostFx`. | `Main`, `SettingsState`, `EditorState`, `BasicLights` | `applyWorldAtmosphere(World)`, `setQuality(boolean, boolean)`, `setQuality(Quality)`, `applyStageSunColor(Node, ColorRGBA)`, `cleanup()` |

---

## 5. Point d'entrée & Empaquetage

- `Main.java` : initialise SQLite (`~/.gridlock3d/gridlock.db`), synchronise les niveaux via `LevelDao.syncFromRepository`, initialise Lemur (`UiStyles`), `SoundManager`, `Lighting`, applique les réglages sauvegardés et démarre sur `MenuState`.
- `build.gradle` : tâche `packageAppImage` générant une image Windows autonome via `jpackage` (`build/jpackage/Gridlock3D/Gridlock3D.exe`).
