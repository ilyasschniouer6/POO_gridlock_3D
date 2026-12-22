# Gridlock 3D — Guide complet du Membre C (« Monde 3D »)

> **Résumé du chapitre (3 lignes)**  
> Ce guide explique l'intégralité du module 3D de Gridlock 3D écrit par le Membre C.  
> Il détaille l'architecture, la POO, les choix de conception, le décor et chaque ligne de code Java.  
> Chaque extrait de code est extrait directement des fichiers réels du dépôt par `tools/build_guide_c.py`.

## 0. Page de garde et comment lire ce guide

| Information | Détail |
|---|---|
| **Projet** | Gridlock 3D — Puzzle 3D inspiré de *Rush Hour* |
| **Auteur / Rôle** | Membre C — Couche 3D (`scene/`, `control/`, `cutscene/`, `app/GameState`, `util/Constants`, `Main`) |
| **Langage & Moteur** | Java 21 LTS · jMonkeyEngine 3.9.0-stable · Gradle 8.14 |
| **Niveau** | 3e année informatique — Programmation Orientée Objet (POO) |
| **Source** | Généré automatiquement depuis `src/main/java/ma/estk/gridlock3d/` |

### Comment utiliser ce guide pour réviser la soutenance
1. **Lisez d'abord les chapitres 1 à 4** : vous aurez la vue d'ensemble, les mots techniques de jMonkeyEngine, les concepts de POO demandés par le jury et le pourquoi de chaque décision.
2. **Parcourez ensuite le chapitre 5 fichier par fichier** : chaque bloc Java est copié automatiquement depuis le vrai code source, avec ses vrais numéros de ligne et une explication phrase par phrase.
3. **Relisez les chapitres 6 à 10 avant l'oral** : le design de la carte, les formules de la caméra, la machine à états de conduite et la liste des questions probables du jury vous préparent directement aux questions de soutenance.

> **À retenir**  
> Ce document est un compagnon de code vivant : si un fichier Java change, relancer `python tools/build_guide_c.py` met immédiatement à jour `docs/GUIDE_MEMBRE_C.md` et `docs/GUIDE_MEMBRE_C.pdf`.


---

# 1. Vue d'ensemble du module 3D

> **Résumé du chapitre (3 lignes)**  
> Le module du Membre C affiche le parking 3D, anime les véhicules et traduit les actions du joueur.  
> Il ne décide jamais si un coup est légal : il délègue toute la logique au Membre A (`Board`, `GameSession`).  
> Il dialogue avec l'interface et l'audio du Membre B via `Runnable`, `GameListener` et `SoundManager`.

## 1.1 Répartition en 4 couches

Notre application suit une séparation stricte entre logique, données, rendu 3D et menus :

```text
+-------------------------------------------------------------------+
|                   COUCHE UI & LANCEMENT (Membre B)                |
|  MenuState · WorldSelectState · LevelSelectState · Hud · Result   |
+---------------------------------+---------------------------------+
                                  | lance GameState(path, quality, cb)
                                  v
+-------------------------------------------------------------------+
|                  COUCHE MONDE 3D (Membre C — nous)                |
|  app/GameState  |  control/* (Caméra, Picking, Clavier, Conduite) |
|  scene/* (Plateau, Véhicules, Modèles glTF, Thèmes, Ciel, Effets) |
|  cutscene/ExitCutscene  |  util/Constants                         |
+-----------------+-------------------------------+-----------------+
                  | interroge & appelle           | notifie (Observer)
                  v                               ^
+---------------------------------+  +------------------------------+
|   LOGIQUE PURE (Membre A)       |  |   DONNÉES & AUDIO (Membre B) |
|  model/ (Board, GameSession,    |  |  db/ (SQLite DAO)            |
|  Vehicle, Direction...)         |  |  audio/SoundManager          |
|  solver/BfsSolver · io/Parser   |  |  scene/Lighting, PostFx      |
+---------------------------------+  +------------------------------+
```

## 1.2 Flux complet d'un coup de jeu (de la souris à la victoire)

Voici le parcours exact d'une action du joueur, étape par étape :

```text
[1] Clic gauche sur une voiture 3D
        |
        v
[2] VehicleSelector : lance un Ray -> trouve le VehicleNode -> affiche le halo
        | (au 1er clic : appelle GameSession.startTimer())
        v
[3] Appui maintenu sur Flèche ou ZQSD
        |
        v
[4] InputMapper : lit CameraController.getYaw(), arrondit à 90°, donne Direction
        |
        v
[5] VehicleDriveControl.startDrive(Direction)
        |-- mauvais axe -> petit tremblement (R3), rien ne bouge
        |-- bon axe     -> demande les cases libres à Board.copy()
        |                  et glisse visuellement à vitesse DRIVE_SPEED (DRIVING)
        v
[6] Relâchement de la touche -> VehicleDriveControl.stopDrive()
        |
        v
[7] Aimantation douce sur la case la plus proche (SNAPPING -> IDLE)
        |
        v
[8] Un seul appel : GameSession.tryMove(vehicle, direction)
        |
        v
[9] GameListener.onMove() resynchronise les positions 3D
        |-- si Board.isSolved() -> GameState.onVictory() -> ExitCutscene -> Runnable (Résultat B)
```

> **À retenir**  
> Le Membre C gère uniquement la géométrie, la caméra, la lecture des entrées et les animations. Toute règle métier (collisions, grille `6×6`, victoire, score) vit chez le Membre A.


---

# 2. Les technologies utilisées (fiches synthétiques)

> **Résumé du chapitre (3 lignes)**  
> Cette section présente chaque outil et chaque brique technique de notre module en termes simples.  
> Pour chaque technologie : ce que c'est, pourquoi nous l'avons choisie et où elle apparaît dans le code.  
> Aucune connaissance préalable de jMonkeyEngine n'est nécessaire pour comprendre ces fiches.

## 2.1 Langage, build et versionnement

| Technologie | C'est quoi ? | Pourquoi on l'utilise | Où dans notre code |
|---|---|---|---|
| **Java 21 LTS** | Version moderne et stable à support long de Java. | Fournit `record`, `switch` moderne, filtrage par motif `instanceof`. | Tout `src/main/java/ma/estk/gridlock3d/` |
| **Gradle (8.14)** | Outil d'automatisation de compilation et de dépendances. | Télécharge jME 3.9.0, Lemur et SQLite à l'identique sur les 3 PC. | `build.gradle`, `./gradlew build`, `./gradlew run` |
| **Git / GitHub** | Gestionnaire de versions distribué par branches. | Permet à A, B et C de coder en parallèle dans des dossiers séparés. | Branches locales `feature/*`, aucun mélange de fichiers |

## 2.2 jMonkeyEngine 3.9.0 (moteur 3D)

| Brique jME | C'est quoi ? | Pourquoi on l'utilise | Où dans notre code |
|---|---|---|---|
| **SimpleApplication & tpf** | Classe de base qui crée la fenêtre OpenGL et la boucle de rendu 60 FPS. `tpf` (*time per frame*) donne les secondes écoulées depuis la dernière image. | Évite de gérer OpenGL/LWJGL à la main ; `tpf` rend les animations indépendantes de la vitesse du PC. | `Main.java`, `GameState.update(tpf)` |
| **Scene Graph (`Node`, `Spatial`, `Geometry`, `Mesh`, `Material`)** | Arbre hiérarchique d'objets 3D : un `Node` regroupe des enfants, une `Geometry` associe une forme (`Mesh` comme `Box` ou `Quad`) à un aspect (`Material`). | Déplacer un `Node` déplace tous ses enfants en un bloc (voiture + halo + phares). | `BoardNode`, `VehicleNode`, `GardenTheme`, `TownTheme` |
| **AppState (`BaseAppState`)** | Écran ou sous-système modulaire doté d'un cycle de vie (`initialize`, `onEnable`, `onDisable`, `update`, `cleanup`). | Règle n°3 : un écran = un `AppState`, facile à attacher/détacher sans fuites. | `app/GameState.java` |
| **Control (`AbstractControl`)** | Comportement attaché directement à un `Spatial` et exécuté à chaque image via `controlUpdate(tpf)`. | Isole l'animation et la conduite d'un véhicule directement sur son `VehicleNode`. | `control/VehicleDriveControl.java` |
| **AssetManager** | Chargeur centralisé d'assets depuis le dossier `assets/` (modèles, textures, matériaux). | Évite les flux fichiers manuels et met en cache les ressources chargées. | `ModelCatalog`, `BoardNode`, `Sky`, `Effects` |
| **InputManager (`Trigger`, `ActionListener`, `AnalogListener`)** | Système d'écoute clavier et souris : `ActionListener` gère appui/relâchement, `AnalogListener` gère un mouvement continu (souris, molette). | Sépare les touches physiques des noms d'actions (`CamOrbitToggle`, `DriveScreenUp`). | `CameraController`, `VehicleSelector`, `InputMapper` |
| **Picking par rayon (`Ray`, `CollisionResults`)** | Lance un rayon invisible depuis le curseur de la souris à travers la caméra pour tester quelles géométries 3D sont touchées. | Permet de sélectionner une voiture au clic gauche quel que soit l'angle de caméra. | `control/VehicleSelector.java` |
| **glTF / GLB** | Format 3D moderne binaire compact contenant géométries et textures PBR dans un seul fichier `.glb`. | Format standard supporté nativement par jME 3.9 et exporté depuis Blender. | `assets/Models/**/*.glb`, `scene/ModelCatalog.java` |
| **PBR / Lighting** | Matériaux réalistes utilisant texture de couleur (`albedo`), relief (`normal`) et rugosité (`rough`). | Rend le parking pavé et les voitures crédibles sous la lumière du soleil. | `GardenTheme`, `TownTheme`, `.glb` véhicules |
| **HDRI / Ciel (`SkyFactory`)** | Image panoramique à grande dynamique (`.hdr`) projetée sur une sphère infinie via `EquirectMap`. | Supprime toute « boîte » visible et éclaire naturellement l'horizon à 360°. | `scene/Sky.java` |
| **Lumières (`DirectionalLight`, `AmbientLight`, `SpotLight`)** | Sources lumineuses : soleil parallèle (`Directional`), lumière diffuse globale (`Ambient`), projecteur conique (`SpotLight`). | Rend la scène lisible (provisoire dans `BasicLights` en attendant `Lighting` de B) et éclaire le véhicule actif. | `scene/BasicLights.java`, `scene/Effects.java` |
| **Particules (`ParticleEmitter`)** | Générateur de petits quads orientés vers la caméra animés dans le temps. | Simule la fumée d'échappement légère du véhicule sélectionné sans impacter les FPS. | `scene/Effects.java`, `assets/Textures/fx/smoke.png` |
| **MotionPath & MotionEvent** | Trajectoire lisse définie par points de passage (`WayPoint`) et contrôleur qui y fait avancer un `Spatial`. | Anime automatiquement la sortie de la voiture rouge et les voitures d'ambiance en boucle. | `cutscene/ExitCutscene.java`, `scene/AmbientTraffic.java` |
| **BatchNode** | Nœud jME qui fusionne des centaines d'objets statiques en quelques lots envoyés à la carte graphique. | Réduit drastiquement les *draw calls* pour tenir 30+ FPS malgré 300+ arbres/maisons. | `scene/DecorScatter.java` |

> **À retenir**  
> jMonkeyEngine fournit des briques spécialisées (`BaseAppState`, `AbstractControl`, `Ray`, `MotionPath`, `BatchNode`) qui rendent notre code Java court, clair et rapide à exécuter.


---

# 3. Les concepts de POO illustrés dans le module C

> **Résumé du chapitre (3 lignes)**  
> Ce chapitre fait le lien entre les notions de Programmation Orientée Objet vues en cours et notre code réel.  
> Pour chaque concept : une définition simple, un petit schéma et les fichiers exacts à montrer au jury.  
> Tout le code respecte le niveau attendu en 3e année : pas d'astuces opaques, uniquement des patrons propres.

| Concept POO | Définition simple | Où le montrer dans notre code | Schéma / Exemple concret |
|---|---|---|---|
| **Classe / Objet** | Une classe est un plan de fabrication ; un objet (`new`) est un exemplaire concret en mémoire. | `BoardNode`, `VehicleNode`, `GardenTheme` | `new BoardNode(assetManager)` crée un plateau réel dans `stageNode`. |
| **Encapsulation** | Cacher les données internes (`private`) et n'exposer que des méthodes contrôlées (`public`). | `CameraController` (`yaw`, `pitch`, `distance`), `VehicleNode`, `Constants()` privé | Impossible de modifier `yaw` directement sans passer par le bornage de `CameraController`. |
| **Héritage** | Une classe fille réutilise et spécialise une classe mère (`extends`). | `VehicleNode extends Node` ; `BoardNode extends Node` ; `Main extends SimpleApplication` | `VehicleNode` hérite de `setLocalTranslation`, `attachChild`, etc. |
| **Classe abstraite** | Classe modèle contenant une structure commune et des méthodes abstraites à compléter (`@Override`). | `GameState extends BaseAppState` ; `VehicleDriveControl extends AbstractControl` | `AbstractControl` impose d'écrire `controlUpdate(tpf)` et `controlRender(...)`. |
| **Interface** | Contrat pur listant des signatures sans imposer l'implémentation interne. | `Theme` (`scene/Theme.java`), `GameListener`, `InputMapper.DriveInputListener` | `Theme` déclare `apply(...)`, `sunColor()`, `horizonColor()`, `cleanup(...)`. |
| **Polymorphisme** | Manipuler des objets différents via un même type parent/interface : le bon code s'exécute à l'exécution. | `Theme theme = isTown ? new TownTheme(...) : new GardenTheme(...);` dans `GameState` | `GameState` appelle `theme.apply(...)` sans jamais écrire `if (theme instanceof GardenTheme)`. |
| **Composition** | Un objet « possède » d'autres objets spécialisés pour déléguer chaque tâche (`has-a`). | `GameState` possède `CameraController`, `InputMapper`, `VehicleSelector`, `Effects`, `Theme` | Préférée à un héritage multiple lourd ; chaque classe reste sous 220 lignes. |
| **Enum riche** | Énumération Java contenant des attributs privés et des méthodes utiles. | `KeyLayout` (`AZERTY`, `QWERTY`, `AUTO`), `Quality` (`LOW`, `MEDIUM`, `HIGH`) | `quality.getDensityMultiplier()` renvoie `0.4f`, `0.7f` ou `1.0f`. |
| **Patron Fabrique** | Classe dont le seul rôle est de construire et configurer des objets complexes. | `VehicleFactory.create(Vehicle)` | Choisit la boîte ou le `.glb`, règle la taille et oriente `+90°` si horizontal. |
| **Patron Observateur** | Un sujet notifie automatiquement ses abonnés lors d'un événement, sans couplage fort. | `GameState implements GameListener` + `gameSession.addListener(this)` | `onMove()` resynchronise les positions ; `onVictory()` déclenche `ExitCutscene`. |
| **Patron État** | Un objet change de comportement selon son état interne explicite. | `VehicleDriveControl.DriveState { IDLE, DRIVING, SNAPPING }` | `DRIVING` avance au clavier ; `SNAPPING` aimante vers la case ; `IDLE` attend. |
| **Séparation des responsabilités** | Chaque classe et package ne fait qu'une chose : `scene` dessine, `control` lit les entrées, `app` assemble. | Découpage `app/` / `scene/` / `control/` / `cutscene/` / `util/` | `scene/` n'importe jamais `model/` (excepté `VehicleFactory` pont vers `Vehicle`). |
| **Logique indépendante de la 3D** | Le moteur de règles (`Board`, `GameSession`) n'importe aucune classe jMonkeyEngine. | `GameState` et `VehicleDriveControl` appellent `Board` et `GameSession` sans y mettre de règles | `Board` reste testable en JUnit sans fenêtre ni carte graphique. |

> **À retenir**  
> Lors de l'oral, appuyez-vous sur ce tableau : chaque concept demandé par l'enseignant dispose d'un nom de classe précis et d'une justification architecturale claire.


---

# 4. Journal des décisions techniques (« pourquoi »)

> **Résumé du chapitre (3 lignes)**  
> En génie logiciel, chaque choix technique a une raison et une alternative écartée.  
> Ce tableau résume nos 11 décisions majeures afin de justifier notre architecture devant le jury.  
> Ces décisions expliquent pourquoi le code est découpé ainsi et non autrement.

| Décision prise | Pourquoi ce choix | Alternative écartée | Conséquence concrète |
|---|---|---|---|
| **jMonkeyEngine 3.9 au lieu de JavaFX 3D** | jME possède un chargeur glTF/GLB natif, des lumières PBR, `SkyFactory`, `MotionPath`, `ParticleEmitter` et `BatchNode`. | JavaFX `SubScene` / `MeshView` (pas de chargeur glTF intégré ni de cinématiques prêtes). | Code 3D fluide en Java pur, orienté objet, à ≥ 30 FPS. |
| **Un `AppState` par écran (`GameState`)** | Isole proprement la scène de jeu des menus de B (`MenuState`, `ResultState`) avec `initialize`/`cleanup`. | Tout coder dans `Main.simpleInitApp()`. | Enchaîner 10 niveaux successifs reste propre et sans fuite mémoire. |
| **Conduite dans un `AbstractControl` (`VehicleDriveControl`)** | Chaque voiture porte sa propre boucle `controlUpdate(tpf)` (avance, freinage, aimantation, tremblement). | Gérer un gros tableau d'états dans `GameState.update()`. | `GameState` reste court ; le code de conduite est encapsulé par véhicule. |
| **Thèmes derrière une interface `Theme`** | Permet d'ajouter un 3e monde (ex. port ou désert) sans modifier une seule ligne de `GameState`. | `if (world == GARDEN) ... else if (world == TOWN) ...` partout. | Polymorphisme propre entre `GardenTheme` et `TownTheme`. |
| **Patron Fabrique `VehicleFactory` + `ModelCatalog`** | Sépare le choix/cache des `.glb` (`ModelCatalog`) de la création logique d'un `VehicleNode`. | Charger les `.glb` directement dans `GameState`. | Un modèle n'est lu du disque qu'une fois ; repli automatique en boîte si erreur. |
| **Graine déterministe `seed = level.id`** | `new Random(seed)` génère un décor unique par niveau mais strictement identique quand on rejoue. | Aléatoire pur `new Random()` ou placement manuel à la main. | Zéro répétition visuelle entre niveaux tout en gardant un comportement reproductible. |
| **`BatchNode` sur les décors statiques** | Fusionne arbres, rochers, fleurs et maisons par lots GPU pour limiter les appels de rendu (*draw calls*). | Attacher 300 `Node` séparés à `rootNode`. | Scène riche avec plusieurs centaines d'objets tout en restant fluide (≥ 30 FPS). |
| **Caméra sphérique bornée (`yaw`, `pitch`, `y >= CAM_MIN_HEIGHT`)** | Empêche physiquement la caméra de passer sous le sol ou de se retourner, quel que soit le mouvement souris. | Caméra libre `flyCam` de jME. | Confort joueur immédiat et impossibilité de voir le « vide » sous le plateau. |
| **Position visuelle pendant la conduite puis 1 coup à la fin** | Respecte la règle D-01 du cahier : appui → glissement → relâchement compte **1 seul coup** (`tryMove`). | Appeler `tryMove` à chaque case traversée pendant le maintien de touche. | Compteur de coups exact vis-à-vis du solveur BFS du Membre A. |
| **Flèches/ZQSD relatives à l'angle caméra (`InputMapper`)** | Quand le joueur tourne autour du plateau, appuyer « Haut » va toujours vers le fond de l'écran. | Lier `↑` à `Direction.UP` fixe même quand on regarde le parking à l'envers. | Prise en main naturelle sous tous les angles de 0° à 360°. |
| **Aucune règle métier dans `scene/`, `control/`, `cutscene/`** | La logique de collision et de victoire reste unique dans `Board` et `GameSession`. | Recalculer les collisions dans `VehicleDriveControl`. | Aucun bug de désynchronisation entre la vue 3D et le solveur/SQLite. |

> **À retenir**  
> Chaque choix privilégie la simplicité de maintenance, l'indépendance entre les 3 membres de l'équipe et la propreté POO.


---

# 5. Étude détaillée fichier par fichier (Partie 1 : socle & caméra)

> **Résumé du chapitre (3 lignes)**  
> Cette première partie du chapitre 5 décortique les 6 fichiers fondateurs de la scène 3D.  
> Elle couvre `Constants`, `Main`, `BoardNode`, `VehicleNode`, `VehicleFactory` et `CameraController`.  
> Chaque bloc de code réel est accompagné d'une explication simple ligne par ligne.

---

## 5.1 `util/Constants.java` (T4.1)

- **Rôle :** Regrouper toutes les constantes numériques (dimensions, vitesses, caméra) et tous les chemins vers `assets/` dans un seul endroit.
- **Pourquoi ce fichier existe :** Respecter la règle d'architecture n°4 du cahier (« aucun chemin en dur ni nombre magique ailleurs dans le code »).
- **Package / Couche :** `ma.estk.gridlock3d.util` (utilitaire transverse sans dépendance jME).
- **Concept(s) POO illustré(s) :** Classe utilitaire `final` avec constructeur privé (encapsulation pour empêcher `new Constants()`) et constantes `public static final`.
- **Dépendances :** Utilisé par presque toutes les classes (`Main`, `BoardNode`, `VehicleFactory`, `CameraController`, `VehicleDriveControl`, `ModelCatalog`, `GardenTheme`, `TownTheme`, `ExitCutscene`). N'utilise aucune autre classe du projet.

### Imports
Aucun import : seuls les types natifs `boolean`, `int`, `float` et `String` sont employés.

### Constructeur privé et constantes
```java
  11 |     private Constants() {
  12 |     }
```
- **Cette ligne fait… parce que…** `private Constants() {}` empêche tout développeur d'écrire `new Constants()`, car cette classe ne possède pas d'état propre (uniquement des constantes partagées).

```java
  15 |     public static final boolean DEBUG_MODE = false;
  16 |     public static final String WINDOW_TITLE = "Gridlock 3D";
  17 |     public static final int WINDOW_WIDTH = 1600;
  18 |     public static final int WINDOW_HEIGHT = 900;
  19 |     public static final int MSAA_SAMPLES = 4;
  20 |     public static final int BOARD_SIZE = 6;
  21 |     public static final char EMPTY_CELL = '.';
  22 |     public static final char TARGET_ID = 'R';
  23 |     public static final int CAR_LENGTH = 2;
  24 |     public static final int TRUCK_LENGTH = 3;
  25 |     public static final float CELL = 2.0f;
  26 |     public static final float BOARD_WORLD_SIZE = BOARD_SIZE * CELL;
  27 |     public static final float BOARD_THICKNESS = 0.2f;
  28 |     public static final float WALL_HEIGHT = 0.18f;
  29 |     public static final float WALL_THICKNESS = 0.30f;
  30 |     public static final int EXIT_ROW = 2;
  31 |     public static final float VEHICLE_MARGIN = 0.15f;
  32 |     public static final float VEHICLE_HEIGHT = 1.0f;
  33 |     public static final float DRIVE_SPEED = 3.0f;
  34 |     public static final float SNAP_SPEED = 10.0f;
  35 |     public static final float CAM_MIN_PITCH_DEG = -18f;
  36 |     public static final float CAM_MAX_PITCH_DEG = 82f;
  37 |     public static final float CAM_TOP_PITCH_DEG = 89f;
  38 |     public static final float CAM_MIN_DIST = 6f;
  39 |     public static final float CAM_MAX_DIST = 46f;
  40 |     public static final float CAM_MIN_HEIGHT = 0.75f;
  41 |     public static final float CAM_DEFAULT_YAW_DEG = 35f;
  42 |     public static final float CAM_DEFAULT_PITCH_DEG = 38f;
  43 |     public static final float CAM_DEFAULT_DIST = 22f;
  44 |     public static final float CAM_INTRO_DURATION = 2.0f;
  45 |     public static final float CAM_SMOOTH_SPEED = 8.0f;
  46 |     public static final String MODEL_DIR = "Models/cars/";
  47 |     public static final String NATURE_DIR = "Models/nature/";
  48 |     public static final String TOWN_DIR = "Models/town/";
  49 |     public static final String LEVEL_DIR = "Levels/";
  50 |     public static final String SOUND_DIR = "Sounds/";
  51 |     public static final String MUSIC_DIR = "Music/";
  52 |     public static final String GROUND_TEX_DIR = "Textures/ground/";
  53 |     public static final String SKY_TEX_DIR = "Textures/sky/";
  54 |     public static final String FX_TEX_DIR = "Textures/fx/";
  55 |     public static final String UI_DIR = "Interface/";
  56 |     public static final String CAPTURE_DIR = "docs/captures/camera/";
  57 |     public static final String TARGET_CAR_MODEL = MODEL_DIR + "car_red.glb";
  58 |     public static final String SKY_GARDEN_HDR = SKY_TEX_DIR + "garden_day.hdr";
  59 |     public static final String SKY_TOWN_HDR = SKY_TEX_DIR + "town_afternoon.hdr";
  60 |     public static final String FX_SMOKE_TEX = FX_TEX_DIR + "smoke.png";
  61 |     public static final String GROUND_PAVING_ALBEDO = GROUND_TEX_DIR + "paving_albedo.jpg";
  62 |     public static final String GROUND_PAVING_NORMAL = GROUND_TEX_DIR + "paving_normal.jpg";
  63 |     public static final String GROUND_PAVING_ROUGH = GROUND_TEX_DIR + "paving_rough.jpg";
  64 |     public static final String GROUND_PAVING_AO = GROUND_TEX_DIR + "paving_ao.jpg";
```
- **`DEBUG_MODE = false` :** masque le panneau technique FPS de jME pour l'utilisateur final, mais permet d'activer les statistiques en basculant ce booléen à `true`.
- **`BOARD_SIZE = 6`, `CELL = 2.0f`, `EXIT_ROW = 2`, `EMPTY_CELL`, `TARGET_ID`, `CAR_LENGTH`, `TRUCK_LENGTH` :** définissent la grille `6×6` (`12×12` en 3D), la sortie ligne `2` et les constantes partagées avec `Board` (Membre A).
- **`CAM_MIN_PITCH_DEG`, `CAM_MAX_PITCH_DEG`, `CAM_MIN_HEIGHT` :** bornent la caméra entre `-18°` (pour regarder vers le ciel à hauteur de rue) et `82°`, tout en imposant une altitude minimale de `0.75f` unité pour ne jamais passer sous le sol.
- **`WINDOW_WIDTH = 1600`, `WINDOW_HEIGHT = 900` :** offrent une grande fenêtre 16:9 lisible sur écran portable.
- **`MODEL_DIR`, `SKY_GARDEN_HDR`, etc. :** centralisent tous les chemins relatifs à `assets/` : déplacer un dossier ne demande de modifier qu'une ligne ici.

- **Piège classique :** Confondre `CELL = 2.0f` avec `1.0f` — diviserait par deux toutes les distances de glissement si une classe écrivait `2.0f` en dur.
- **Comment le voir à l'écran :** Changer `WINDOW_TITLE` ou `CELL` modifie immédiatement le titre de fenêtre et la taille du parking au lancement.

---

## 5.2 `Main.java` (T4.1)

- **Rôle :** Point d'entrée exécutable qui ouvre la fenêtre LWJGL 1600×900 (redimensionnable) de **Gridlock 3D** et lance `GameState`.
- **Pourquoi ce fichier existe :** Permettre au Membre C de tester sa scène 3D dès `./gradlew run` sans attendre les menus du Membre B.
- **Package / Couche :** `ma.estk.gridlock3d` (lanceur d'application).
- **Concept(s) POO illustré(s) :** Héritage (`extends SimpleApplication`), polymorphisme (`@Override simpleInitApp`), point d'entrée `static main`.

### Imports et méthode `main`
```java
   1 | package ma.estk.gridlock3d;
   2 | 
   3 | import com.jme3.app.SimpleApplication;
   4 | import com.jme3.system.AppSettings;
   5 | import ma.estk.gridlock3d.app.GameState;
   6 | import ma.estk.gridlock3d.util.Constants;
```

| Import | Pourquoi |
|---|---|
| `com.jme3.app.SimpleApplication` | Classe mère jME gérant fenêtre, boucle de rendu 60 FPS et graphe de scène. |
| `com.jme3.system.AppSettings` | Objet de configuration (titre, résolution, anti-aliasing). |
| `ma.estk.gridlock3d.app.GameState` | Notre état de jeu principal attaché au démarrage. |
| `ma.estk.gridlock3d.util.Constants` | Fournit titre, dimensions 1600×900, `MSAA_SAMPLES` et `DEBUG_MODE`. |

```java
  20 |     public static void main(String[] args) {
  21 |         Main app = new Main();
  22 |         AppSettings settings = new AppSettings(true);
  23 |         settings.setTitle(Constants.WINDOW_TITLE);
  24 |         settings.setResolution(Constants.WINDOW_WIDTH, Constants.WINDOW_HEIGHT);
  25 |         settings.setSamples(Constants.MSAA_SAMPLES);
  26 |         settings.setResizable(true);
  27 |         app.setSettings(settings);
  28 |         app.setShowSettings(false);
  29 |         app.start();
  30 |     }
```
- **Ligne `new AppSettings(true)` :** crée les paramètres par défaut d'OpenGL/LWJGL.
- **Ligne `settings.setSamples(Constants.MSAA_SAMPLES)` :** active l'anti-aliasing ×4 pour lisser les bords des voitures et bâtiments.
- **Ligne `app.setShowSettings(false)` :** saute l'écran gris de configuration jME pour ouvrir directement le jeu.

```java
  33 |     @Override
  34 |     public void simpleInitApp() {
  35 |         flyCam.setEnabled(false);
  36 |         inputManager.setCursorVisible(true);
  37 |         setDisplayFps(Constants.DEBUG_MODE);
  38 |         setDisplayStatView(Constants.DEBUG_MODE);
  39 |         // TODO(B) : Membre B remplacera cet attachement direct par MenuState et Database.init()
  40 |         stateManager.attach(new GameState());
  41 |     }
```
- **`flyCam.setEnabled(false)` :** désactive la caméra libre par défaut de jME afin que notre `CameraController` prenne le relais proprement.
- **`inputManager.setCursorVisible(true)` :** laisse le curseur de la souris visible pour pouvoir cliquer sur les voitures.
- **`setDisplayFps / setDisplayStatView` :** n'affiche les compteurs techniques qu'en mode debug.
- **`stateManager.attach(new GameState())` :** démarre la scène 3D (`TODO(B)` pour brancher `MenuState`).

- **Piège classique :** Oublier `flyCam.setEnabled(false)` capture le curseur au centre de l'écran et rend le clic sur les voitures impossible.
- **Comment le voir à l'écran :** Fenêtre intitulée `Gridlock 3D`, `1600×900` redimensionnable, curseur visible, aucun texte FPS en bas à gauche.

---

## 5.3 `scene/BoardNode.java` (T4.2)

- **Rôle :** Construire la géométrie 3D du parking `6×6` (sol dallé en pavés PBR, tracé des 36 places, murets en pierre, repère de sortie) et convertir indices `(row, col)` en coordonnées 3D `(x, y, z)`.
- **Pourquoi ce fichier existe :** Séparer la géométrie fixe du plateau de la logique de `Board` (`model/`) et offrir les fonctions statiques `cellCenter` et `vehicleCenter` à tout le monde.
- **Package / Couche :** `ma.estk.gridlock3d.scene` (scène 3D pure, zéro règle de jeu).
- **Concept(s) POO illustré(s) :** Héritage (`extends Node`), encapsulation (toutes les méthodes `build*` sont `private`), méthodes utilitaires statiques.

### Imports & Attributs
```java
   1 | package ma.estk.gridlock3d.scene;
   2 | 
   3 | import com.jme3.asset.AssetManager;
   4 | import com.jme3.material.Material;
   5 | import com.jme3.math.ColorRGBA;
   6 | import com.jme3.math.FastMath;
   7 | import com.jme3.math.Quaternion;
   8 | import com.jme3.math.Vector2f;
   9 | import com.jme3.math.Vector3f;
  10 | import com.jme3.scene.Geometry;
  11 | import com.jme3.scene.Node;
  12 | import com.jme3.scene.shape.Box;
  13 | import com.jme3.scene.shape.Quad;
  14 | import com.jme3.texture.Texture;
  15 | import ma.estk.gridlock3d.util.Constants;
```

| Import | Pourquoi |
|---|---|
| `AssetManager`, `Material`, `ColorRGBA` | Créer les matériaux colorés des dalles et murets. |
| `Vector3f` | Retourner des coordonnées 3D `(x, y, z)` centrées sur l'origine. |
| `Node`, `Geometry`, `Box` | Construire l'arbre de géométries parallélépipèdes du plateau. |
| `Constants` | Lire `BOARD_SIZE`, `CELL`, `EXIT_ROW`, `WALL_HEIGHT`, `WALL_THICKNESS`. |

```java
  25 |     private static final float PAVING_TILE_METERS = 2.6f;
  26 |     private static final ColorRGBA BOARD_PAVING_TINT = new ColorRGBA(0.86f, 0.86f, 0.88f, 1.0f);
  27 |     private static final ColorRGBA GRID_LINE_COLOR = new ColorRGBA(0.92f, 0.92f, 0.88f, 1.0f);
  28 |     private static final ColorRGBA WALL_COLOR = new ColorRGBA(0.76f, 0.74f, 0.70f, 1.0f);
  29 |     private static final ColorRGBA EXIT_MARK_COLOR = new ColorRGBA(0.22f, 0.78f, 0.36f, 1.0f);
  30 |     private static final ColorRGBA EXIT_GUIDE_COLOR = new ColorRGBA(0.92f, 0.76f, 0.25f, 1.0f);
```
Toutes les couleurs sont `private static final` : elles appartiennent à la classe, ne varient jamais et ne polluent pas l'API publique.

### Constructeur, matériaux pavés et helpers de coordonnées
```java
  37 |     public BoardNode(AssetManager assetManager) {
  38 |         super("BoardNode");
  39 |         buildFloor(assetManager);
  40 |         buildGridLines(assetManager);
  41 |         buildWalls(assetManager);
  42 |         buildExitMarker(assetManager);
  43 |     }
```
Le constructeur appelle 4 sous-méthodes courtes pour garder un code lisible.

```java
  52 |     public static Material createPavingMaterial(AssetManager assetManager, ColorRGBA tint) {
  53 |         Material mat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
  54 |         mat.setBoolean("UseMaterialColors", true);
  55 |         mat.setColor("Diffuse", tint);
  56 |         mat.setColor("Ambient", tint.mult(0.85f));
  57 |         mat.setColor("Specular", new ColorRGBA(0.18f, 0.18f, 0.18f, 1.0f));
  58 |         mat.setFloat("Shininess", 8f);
  59 |         try {
  60 |             Texture albedo = assetManager.loadTexture(Constants.GROUND_PAVING_ALBEDO);
  61 |             albedo.setWrap(Texture.WrapMode.Repeat);
  62 |             mat.setTexture("DiffuseMap", albedo);
  63 | 
  64 |             Texture normal = assetManager.loadTexture(Constants.GROUND_PAVING_NORMAL);
  65 |             normal.setWrap(Texture.WrapMode.Repeat);
  66 |             mat.setTexture("NormalMap", normal);
  67 |         } catch (Exception ignored) {
  68 |             // Repli propre sur la couleur unie éclairée si la texture manque
  69 |         }
  70 |         return mat;
  71 |     }
```
```java
  85 |     public static Geometry createTiledPavingSurface(AssetManager assetManager, String name,
  86 |                                                     float widthX, float lengthZ,
  87 |                                                     float tileMeters, ColorRGBA tint, float yPos) {
  88 |         Quad quad = new Quad(widthX, lengthZ);
  89 |         quad.scaleTextureCoordinates(new Vector2f(widthX / tileMeters, lengthZ / tileMeters));
  90 |         Geometry geom = new Geometry(name, quad);
  91 |         geom.setMaterial(createPavingMaterial(assetManager, tint));
  92 |         geom.setLocalRotation(new Quaternion().fromAngleAxis(-FastMath.HALF_PI, Vector3f.UNIT_X));
  93 |         geom.setLocalTranslation(-widthX / 2.0f, yPos, lengthZ / 2.0f);
  94 |         return geom;
  95 |     }
```
- **`createTiledPavingSurface` :** crée un `Quad` dont les coordonnées UV sont multipliées selon `tileMeters`, ce qui évite d'étirer les pavés PBR quelle que soit la surface (parking, parvis, allée ou îlot urbain).

```java
 104 |     public static Vector3f cellCenter(int row, int col) {
 105 |         float halfOffset = (Constants.BOARD_SIZE - 1) / 2.0f;
 106 |         float x = (col - halfOffset) * Constants.CELL;
 107 |         float z = (row - halfOffset) * Constants.CELL;
 108 |         return new Vector3f(x, 0f, z);
 109 |     }
```
- **`halfOffset = (6 - 1) / 2.0f = 2.5f` :** décale les indices `[0..5]` autour de `0` pour centrer tout le parking sur `(0, 0, 0)`.
- **`x = (col - 2.5f) * CELL` :** la colonne `col` augmente vers l'Est (`+X`).
- **`z = (row - 2.5f) * CELL` :** la ligne `row` augmente vers le Sud (`+Z`).

```java
 120 |     public static Vector3f vehicleCenter(int row, int col, int length, boolean horizontal) {
 121 |         float centerRow = horizontal ? row : row + (length - 1) / 2.0f;
 122 |         float centerCol = horizontal ? col + (length - 1) / 2.0f : col;
 123 |         float halfOffset = (Constants.BOARD_SIZE - 1) / 2.0f;
 124 |         float x = (centerCol - halfOffset) * Constants.CELL;
 125 |         float z = (centerRow - halfOffset) * Constants.CELL;
 126 |         return new Vector3f(x, 0f, z);
 127 |     }
```
- Calcule le milieu exact d'un véhicule occupant `length` cases (2 ou 3) selon son axe : un véhicule horizontal s'étale en colonnes, un vertical en lignes.

### Construction des pavés, lignes des places, murs et sortie
```java
 130 |     private void buildFloor(AssetManager assetManager) {
 131 |         float fullHalf = Constants.BOARD_WORLD_SIZE / 2.0f + Constants.WALL_THICKNESS;
 132 |         float halfThick = Constants.BOARD_THICKNESS / 2.0f;
 133 |         Box baseBox = new Box(fullHalf, halfThick, fullHalf);
 134 |         Geometry baseGeom = new Geometry("BoardBase", baseBox);
 135 |         baseGeom.setMaterial(createLitColor(assetManager, new ColorRGBA(0.32f, 0.32f, 0.34f, 1.0f)));
 136 |         baseGeom.setLocalTranslation(0f, -halfThick, 0f);
 137 |         attachChild(baseGeom);
 138 | 
 139 |         Geometry pavingTop = createTiledPavingSurface(
 140 |                 assetManager, "BoardPavingSurface",
 141 |                 Constants.BOARD_WORLD_SIZE, Constants.BOARD_WORLD_SIZE,
 142 |                 PAVING_TILE_METERS, BOARD_PAVING_TINT, 0.004f);
 143 |         attachChild(pavingTop);
 144 |     }
```
```java
 146 |     private void buildGridLines(AssetManager assetManager) {
 147 |         Material lineMat = createUnshadedColor(assetManager, GRID_LINE_COLOR);
 148 |         float halfBoard = Constants.BOARD_WORLD_SIZE / 2.0f;
 149 |         float halfLineW = 0.025f;
 150 |         float lineY = 0.010f;
 151 | 
 152 |         for (int i = 0; i <= Constants.BOARD_SIZE; i++) {
 153 |             float coord = -halfBoard + i * Constants.CELL;
 154 |             Geometry lineX = new Geometry("GridH_" + i, new Box(halfBoard, 0.004f, halfLineW));
 155 |             lineX.setMaterial(lineMat);
 156 |             lineX.setLocalTranslation(0f, lineY, coord);
 157 |             attachChild(lineX);
 158 | 
 159 |             Geometry lineZ = new Geometry("GridV_" + i, new Box(halfLineW, 0.004f, halfBoard));
 160 |             lineZ.setMaterial(lineMat);
 161 |             lineZ.setLocalTranslation(coord, lineY, 0f);
 162 |             attachChild(lineZ);
 163 |         }
 164 | 
 165 |         // Petits repères jaunes sur l'allée de sortie (ligne 2)
 166 |         float exitZ = cellCenter(Constants.EXIT_ROW, Constants.BOARD_SIZE - 1).z;
 167 |         Material guideMat = createUnshadedColor(assetManager, EXIT_GUIDE_COLOR);
 168 |         for (int c = 3; c < Constants.BOARD_SIZE; c++) {
 169 |             Vector3f center = cellCenter(Constants.EXIT_ROW, c);
 170 |             Geometry dash = new Geometry("ExitDash_" + c, new Box(0.28f, 0.004f, 0.05f));
 171 |             dash.setMaterial(guideMat);
 172 |             dash.setLocalTranslation(center.x, lineY + 0.002f, exitZ);
 173 |             attachChild(dash);
 174 |         }
 175 |     }
```
```java
 177 |     private void buildWalls(AssetManager assetManager) {
 178 |         Material wallMat = createPavingMaterial(assetManager, WALL_COLOR);
 179 |         float halfBoard = Constants.BOARD_WORLD_SIZE / 2.0f;
 180 |         float halfThick = Constants.WALL_THICKNESS / 2.0f;
 181 |         float halfHeight = Constants.WALL_HEIGHT / 2.0f;
 182 |         float fullHalfLen = halfBoard + Constants.WALL_THICKNESS;
 183 |         attachWall("WallNorth", wallMat, fullHalfLen, halfHeight, halfThick,
 184 |                 0f, halfHeight, -(halfBoard + halfThick));
 185 |         attachWall("WallSouth", wallMat, fullHalfLen, halfHeight, halfThick,
 186 |                 0f, halfHeight, halfBoard + halfThick);
 187 |         attachWall("WallWest", wallMat, halfThick, halfHeight, halfBoard,
 188 |                 -(halfBoard + halfThick), halfHeight, 0f);
 189 |         buildEastSplitWall(wallMat, halfBoard, halfThick, halfHeight);
 190 |     }
```
```java
 192 |     private void buildEastSplitWall(Material wallMat, float halfBoard, float halfThick, float halfHeight) {
 193 |         float eastX = halfBoard + halfThick;
 194 |         float northLen = Constants.EXIT_ROW * Constants.CELL;
 195 |         if (northLen > 0f) {
 196 |             attachWall("WallEastNorth", wallMat, halfThick, halfHeight, northLen / 2.0f,
 197 |                     eastX, halfHeight, -halfBoard + northLen / 2.0f);
 198 |         }
 199 |         float southLen = (Constants.BOARD_SIZE - 1 - Constants.EXIT_ROW) * Constants.CELL;
 200 |         if (southLen > 0f) {
 201 |             attachWall("WallEastSouth", wallMat, halfThick, halfHeight, southLen / 2.0f,
 202 |                     eastX, halfHeight, halfBoard - southLen / 2.0f);
 203 |         }
 204 |     }
```
```java
 206 |     private void buildExitMarker(AssetManager assetManager) {
 207 |         float halfBoard = Constants.BOARD_WORLD_SIZE / 2.0f;
 208 |         float exitZ = cellCenter(Constants.EXIT_ROW, Constants.BOARD_SIZE - 1).z;
 209 |         float halfX = Constants.WALL_THICKNESS / 2.0f;
 210 |         float halfZ = (Constants.CELL / 2.0f) - 0.08f;
 211 |         Geometry exitGeom = new Geometry("ExitMarker", new Box(halfX, 0.012f, halfZ));
 212 |         exitGeom.setMaterial(createUnshadedColor(assetManager, EXIT_MARK_COLOR));
 213 |         exitGeom.setLocalTranslation(halfBoard + halfX, 0.012f, exitZ);
 214 |         attachChild(exitGeom);
 215 |     }
```
```java
 217 |     private void attachWall(String name, Material mat, float halfX, float halfY, float halfZ,
 218 |                             float posX, float posY, float posZ) {
 219 |         Geometry wall = new Geometry(name, new Box(halfX, halfY, halfZ));
 220 |         wall.setMaterial(mat);
 221 |         wall.setLocalTranslation(posX, posY, posZ);
 222 |         attachChild(wall);
 223 |     }
```
```java
 225 |     private Material createLitColor(AssetManager assetManager, ColorRGBA color) {
 226 |         Material mat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
 227 |         mat.setBoolean("UseMaterialColors", true);
 228 |         mat.setColor("Diffuse", color);
 229 |         mat.setColor("Ambient", color.mult(0.8f));
 230 |         return mat;
 231 |     }
```
```java
 233 |     private Material createUnshadedColor(AssetManager assetManager, ColorRGBA color) {
 234 |         Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
 235 |         mat.setColor("Color", color);
 236 |         return mat;
 237 |     }
```
- **`buildGridLines` :** trace uniquement de fines lignes blanches de séparation et des tirets jaunes sur la ligne de sortie afin de laisser les **pavés PBR** visibles sur tout le sol du parking.
- **`buildEastSplitWall` :** coupe le muret Est en deux morceaux (au Nord et au Sud de `EXIT_ROW = 2`) afin de laisser un passage réel ouvert vers la sortie.
- **`buildExitMarker` :** ajoute une marque verte au sol au niveau de l'ouverture pour guider visuellement le joueur.

- **Piège classique :** Mettre un muret Est continu bloquerait visuellement la sortie de la voiture rouge ; oublier `cellCenter` décalerait les voitures d'une demi-case.
- **Comment le voir à l'écran :** Parking `6×6` dallé de vrais pavés en relief (`paving_*`), fines lignes blanches par place, murets continus sur 3 côtés et brèche verte à droite sur la ligne 2.

---

## 5.4 `scene/VehicleNode.java` (T4.3)

- **Rôle :** Représenter un véhicule dans le graphe de scène 3D en regroupant son modèle (`modelRoot`) et son halo lumineux de sélection (`selectionHalo`).
- **Pourquoi ce fichier existe :** Permettre à la caméra, au sélecteur (`VehicleSelector`) et au contrôleur de conduite (`VehicleDriveControl`) de manipuler un seul nœud unifié par véhicule.
- **Package / Couche :** `ma.estk.gridlock3d.scene`.
- **Concept(s) POO illustré(s) :** Héritage (`extends Node`), composition (`modelRoot` + `selectionHalo`), encapsulation (`final` + getters).

### Imports, attributs et constructeur
```java
   1 | package ma.estk.gridlock3d.scene;
   2 | 
   3 | import com.jme3.asset.AssetManager;
   4 | import com.jme3.material.Material;
   5 | import com.jme3.math.ColorRGBA;
   6 | import com.jme3.scene.Geometry;
   7 | import com.jme3.scene.Node;
   8 | import com.jme3.scene.Spatial;
   9 | import com.jme3.scene.shape.Box;
  10 | import ma.estk.gridlock3d.util.Constants;
```
```java
  19 |     private static final ColorRGBA HALO_COLOR = new ColorRGBA(0.15f, 0.85f, 1.0f, 1.0f);
  20 |     private final String vehicleId;
  21 |     private final int length;
  22 |     private final boolean horizontal;
  23 |     private final boolean target;
  24 |     private final Node modelRoot;
  25 |     private final Geometry selectionHalo;
```

| Attribut | Type | Rôle | Pourquoi privé / final |
|---|---|---|---|
| `vehicleId` | `String` | Identifiant du véhicule (`"R"`, `"A"`…) | Immuable après création |
| `length` | `int` | Taille en cases (`2` ou `3`) | Ne change jamais |
| `horizontal` | `boolean` | Vrai si orienté Est-Ouest | L'axe d'un véhicule est fixe |
| `target` | `boolean` | Vrai si c'est la voiture rouge cible | Évite tout `instanceof` côté vue |
| `modelRoot` | `Node` | Contient le `.glb` ou la boîte | Permet secousse/tangage sans bouger le halo |
| `selectionHalo` | `Geometry` | Cadre cyan au sol | Visibilité contrôlée uniquement par `setSelected` |

```java
  39 |     public VehicleNode(String vehicleId, int length, boolean horizontal, boolean target,
  40 |                        Spatial visualModel, AssetManager assetManager) {
  41 |         super("Vehicle_" + vehicleId);
  42 |         this.vehicleId = vehicleId;
  43 |         this.length = length;
  44 |         this.horizontal = horizontal;
  45 |         this.target = target;
  46 |         this.modelRoot = new Node("ModelRoot_" + vehicleId);
  47 |         this.modelRoot.attachChild(visualModel);
  48 |         attachChild(this.modelRoot);
  49 | 
  50 |         this.selectionHalo = buildSelectionHalo(assetManager);
  51 |         this.selectionHalo.setCullHint(CullHint.Always);
  52 |         attachChild(this.selectionHalo);
  53 |     }
```
```java
  55 |     private Geometry buildSelectionHalo(AssetManager assetManager) {
  56 |         float halfWidth = (Constants.CELL * 0.44f);
  57 |         float halfLen = (length * Constants.CELL - Constants.VEHICLE_MARGIN) * 0.52f;
  58 |         Geometry halo = new Geometry("Halo_" + vehicleId, new Box(halfWidth, 0.025f, halfLen));
  59 |         Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
  60 |         mat.setColor("Color", HALO_COLOR);
  61 |         halo.setMaterial(mat);
  62 |         halo.setLocalTranslation(0f, 0.03f, 0f);
  63 |         return halo;
  64 |     }
```
- **`selectionHalo.setCullHint(CullHint.Always)` :** masque le halo au départ sans le détacher du graphe, ce qui rend son affichage instantané.

### Méthodes publiques
```java
  71 |     public void setSelected(boolean selected) {
  72 |         selectionHalo.setCullHint(selected ? CullHint.Inherit : CullHint.Always);
  73 |     }
```
```java
  76 |     public String getVehicleId() {
  77 |         return vehicleId;
  78 |     }
```
```java
  81 |     public int getLength() {
  82 |         return length;
  83 |     }
```
```java
  86 |     public boolean isHorizontal() {
  87 |         return horizontal;
  88 |     }
```
```java
  91 |     public boolean isTarget() {
  92 |         return target;
  93 |     }
```
```java
  96 |     public Node getModelRoot() {
  97 |         return modelRoot;
  98 |     }
```

- **Piège classique :** Secouer directement `VehicleNode` au lieu de `modelRoot` déplacerait aussi le halo de sélection au sol.
- **Comment le voir à l'écran :** Cliquer sur une voiture fait apparaître un rectangle lumineux cyan exactement sous son châssis.

---

## 5.5 `scene/VehicleFactory.java` (T4.3 & T7.1)

- **Rôle :** Fabriquer et positionner automatiquement un `VehicleNode` prêt à l'emploi à partir d'un objet `Vehicle` de Membre A.
- **Pourquoi ce fichier existe :** Centraliser en un seul point le choix du modèle (`car_red.glb`, `car_01..10.glb`, `truck_01..04.glb` ou boîte colorée), sa mise à l'échelle et sa rotation `+90°` si horizontal.
- **Package / Couche :** `ma.estk.gridlock3d.scene` (pont fabrique vers `model.Vehicle`).
- **Concept(s) POO illustré(s) :** Patron Fabrique (*Factory*), composition avec `ModelCatalog`.

### Imports, attributs et constructeurs
```java
   1 | package ma.estk.gridlock3d.scene;
   2 | 
   3 | import com.jme3.asset.AssetManager;
   4 | import com.jme3.material.Material;
   5 | import com.jme3.math.ColorRGBA;
   6 | import com.jme3.math.FastMath;
   7 | import com.jme3.math.Quaternion;
   8 | import com.jme3.math.Vector3f;
   9 | import com.jme3.scene.Geometry;
  10 | import com.jme3.scene.Spatial;
  11 | import com.jme3.scene.shape.Box;
  12 | import ma.estk.gridlock3d.model.Orientation;
  13 | import ma.estk.gridlock3d.model.Vehicle;
  14 | import ma.estk.gridlock3d.util.Constants;
```
```java
  24 |     private static final ColorRGBA TARGET_COLOR = new ColorRGBA(0.88f, 0.14f, 0.14f, 1.0f);
  25 |     private final AssetManager assetManager;
  26 |     private final ModelCatalog catalog;
  27 |     private final boolean useRealModels;
```
```java
  35 |     public VehicleFactory(AssetManager assetManager) {
  36 |         this(assetManager, new ModelCatalog(assetManager), true);
  37 |     }
  38 | 
  39 |     public VehicleFactory(AssetManager assetManager, ModelCatalog catalog, boolean useRealModels) {
  40 |         this.assetManager = assetManager;
  41 |         this.catalog = catalog;
  42 |         this.useRealModels = useRealModels;
  43 |     }
```

### Méthodes `create` et `createBoxFallback`
```java
  59 |     public VehicleNode create(Vehicle vehicle) {
  60 |         String id = String.valueOf(vehicle.getId());
  61 |         boolean horizontal = vehicle.getOrientation() == Orientation.HORIZONTAL;
  62 |         int length = vehicle.getLength();
  63 |         boolean target = vehicle.isTarget();
  64 | 
  65 |         Spatial visual = useRealModels
  66 |                 ? catalog.loadVehicle(id, length, target)
  67 |                 : createBoxFallback(id, length, target);
  68 | 
  69 |         VehicleNode node = new VehicleNode(id, length, horizontal, target,
  70 |                 visual, assetManager);
  71 |         Vector3f worldPos = BoardNode.vehicleCenter(vehicle.getRow(), vehicle.getCol(), length, horizontal);
  72 |         node.setLocalTranslation(worldPos);
  73 |         if (horizontal) {
  74 |             node.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_Y));
  75 |         }
  76 |         return node;
  77 |     }
```
- **`useRealModels ? catalog.loadVehicle(...) : createBoxFallback(...)` :** permet de basculer facilement entre le mode prototype « boîtes » (P4) et les vrais `.glb` (P7).
- **`BoardNode.vehicleCenter(...)` :** place exactement le centre du véhicule à cheval sur ses 2 ou 3 cases.
- **`fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_Y)` :** comme tous nos `.glb` pointent vers `+Z`, une rotation de `+90°` autour de `Y` aligne l'avant `+Z` vers `+X` (Est, face à la sortie !).

```java
  79 |     private Spatial createBoxFallback(String id, int length, boolean target) {
  80 |         float halfWidth = Constants.CELL * 0.38f;
  81 |         float height = (length >= 3) ? Constants.VEHICLE_HEIGHT * 1.35f : Constants.VEHICLE_HEIGHT;
  82 |         float halfLength = (length * Constants.CELL - Constants.VEHICLE_MARGIN) / 2.0f;
  83 |         Geometry box = new Geometry("Box_" + id, new Box(halfWidth, height / 2f, halfLength));
  84 |         Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
  85 |         mat.setColor("Color", target ? TARGET_COLOR : ColorRGBA.Cyan);
  86 |         box.setMaterial(mat);
  87 |         box.setLocalTranslation(0f, height / 2f, 0f);
  88 |         return box;
  89 |     }
```

- **Piège classique :** Inverser `+HALF_PI` et `-HALF_PI` ferait regarder la voiture rouge vers le mur Ouest au lieu de la sortie Est.
- **Comment le voir à l'écran :** Tous les véhicules s'alignent proprement dans leurs cases ; la voiture cible rouge est tournée face à la sortie Est.

---

## 5.6 `control/CameraController.java` (T4.5)

- **Rôle :** Piloter la caméra orbitale autour du parking (clic droit + souris, molette pour zoom, `V` vue du dessus, travelling d'intro 2 s, captures `F12`), avec bornes anti-sous-sol garanties.
- **Pourquoi ce fichier existe :** Offrir une vue agréable et incassable à 360° à la place de `flyCam`.
- **Package / Couche :** `ma.estk.gridlock3d.control`.
- **Concept(s) POO illustré(s) :** Encapsulation forte (cibles privées `targetYaw/Pitch/Distance`, accesseur contrôlé `getYaw()`), interfaces d'écoute `ActionListener` et `AnalogListener`.

### Imports, attributs et constructeur
```java
   1 | package ma.estk.gridlock3d.control;
   2 | 
   3 | import com.jme3.app.SimpleApplication;
   4 | import com.jme3.app.state.ScreenshotAppState;
   5 | import com.jme3.input.InputManager;
   6 | import com.jme3.input.KeyInput;
   7 | import com.jme3.input.MouseInput;
   8 | import com.jme3.input.controls.ActionListener;
   9 | import com.jme3.input.controls.AnalogListener;
  10 | import com.jme3.input.controls.KeyTrigger;
  11 | import com.jme3.input.controls.MouseAxisTrigger;
  12 | import com.jme3.input.controls.MouseButtonTrigger;
  13 | import com.jme3.math.FastMath;
  14 | import com.jme3.math.Vector3f;
  15 | import com.jme3.renderer.Camera;
  16 | import ma.estk.gridlock3d.util.Constants;
```
```java
  26 |     private static final String MAP_ORBIT_TOGGLE = "CamOrbitToggle";
  27 |     private static final String MAP_ORBIT_LEFT = "CamOrbitLeft";
  28 |     private static final String MAP_ORBIT_RIGHT = "CamOrbitRight";
  29 |     private static final String MAP_ORBIT_UP = "CamOrbitUp";
  30 |     private static final String MAP_ORBIT_DOWN = "CamOrbitDown";
  31 |     private static final String MAP_ZOOM_IN = "CamZoomIn";
  32 |     private static final String MAP_ZOOM_OUT = "CamZoomOut";
  33 |     private static final String MAP_TOP_VIEW = "CamTopView";
  34 |     private static final String MAP_SKY_VIEW = "CamSkyView";
  35 |     private static final String MAP_PITCH_UP_KEY = "CamPitchUpKey";
  36 |     private static final String MAP_PITCH_DOWN_KEY = "CamPitchDownKey";
  37 |     private static final String MAP_SCREENSHOT = "CamDebugScreenshot";
  38 |     private static final float ORBIT_SENSITIVITY = 2.4f;
  39 |     private static final float KEY_PITCH_SENSITIVITY = 1.2f;
  40 |     private static final float ZOOM_STEP = 1.8f;
  41 |     private static final float HORIZON_PITCH_RAD = 4.0f * FastMath.DEG_TO_RAD;
  42 |     private final Camera camera;
  43 |     private final InputManager inputManager;
  44 |     private final Vector3f target = new Vector3f(0f, 0.9f, 0f);
  45 |     private float yaw;
  46 |     private float pitch;
  47 |     private float distance;
  48 |     private float targetYaw;
  49 |     private float targetPitch;
  50 |     private float targetDistance;
  51 |     private boolean enabled = true;
  52 |     private boolean orbiting = false;
  53 |     private boolean topViewActive = false;
  54 |     private boolean skyViewActive = false;
  55 |     private float savedPitchBeforeTop;
  56 |     private float savedPitchBeforeSky;
  57 |     private float introElapsed = 0f;
  58 |     private boolean introPlaying = true;
  59 |     private ScreenshotAppState screenshotState;
```
```java
  71 |     public CameraController(SimpleApplication app) {
  72 |         this.camera = app.getCamera();
  73 |         this.inputManager = app.getInputManager();
  74 |         app.getFlyByCamera().setEnabled(false);
  75 |         this.inputManager.setCursorVisible(true);
  76 | 
  77 |         resetToDefault();
  78 |         registerInputs();
  79 |         setupScreenshots(app);
  80 |         applyCameraTransform();
  81 |     }
```
```java
  83 |     private void resetToDefault() {
  84 |         this.targetYaw = Constants.CAM_DEFAULT_YAW_DEG * FastMath.DEG_TO_RAD;
  85 |         this.targetPitch = Constants.CAM_DEFAULT_PITCH_DEG * FastMath.DEG_TO_RAD;
  86 |         this.targetDistance = Constants.CAM_DEFAULT_DIST;
  87 |         this.yaw = this.targetYaw - 0.6f;
  88 |         this.pitch = this.targetPitch;
  89 |         this.distance = this.targetDistance + 4.0f;
  90 |         this.savedPitchBeforeTop = this.targetPitch;
  91 |     }
```
```java
  93 |     private void registerInputs() {
  94 |         inputManager.addMapping(MAP_ORBIT_TOGGLE, new MouseButtonTrigger(MouseInput.BUTTON_RIGHT));
  95 |         inputManager.addMapping(MAP_ORBIT_LEFT, new MouseAxisTrigger(MouseInput.AXIS_X, true));
  96 |         inputManager.addMapping(MAP_ORBIT_RIGHT, new MouseAxisTrigger(MouseInput.AXIS_X, false));
  97 |         inputManager.addMapping(MAP_ORBIT_UP, new MouseAxisTrigger(MouseInput.AXIS_Y, false));
  98 |         inputManager.addMapping(MAP_ORBIT_DOWN, new MouseAxisTrigger(MouseInput.AXIS_Y, true));
  99 |         inputManager.addMapping(MAP_ZOOM_IN, new MouseAxisTrigger(MouseInput.AXIS_WHEEL, false));
 100 |         inputManager.addMapping(MAP_ZOOM_OUT, new MouseAxisTrigger(MouseInput.AXIS_WHEEL, true));
 101 |         inputManager.addMapping(MAP_TOP_VIEW, new KeyTrigger(KeyInput.KEY_V));
 102 |         inputManager.addMapping(MAP_SKY_VIEW, new KeyTrigger(KeyInput.KEY_C));
 103 |         inputManager.addMapping(MAP_PITCH_UP_KEY, new KeyTrigger(KeyInput.KEY_PGUP));
 104 |         inputManager.addMapping(MAP_PITCH_DOWN_KEY, new KeyTrigger(KeyInput.KEY_PGDN));
 105 |         inputManager.addMapping(MAP_SCREENSHOT, new KeyTrigger(KeyInput.KEY_F12));
 106 | 
 107 |         inputManager.addListener(this, MAP_ORBIT_TOGGLE, MAP_TOP_VIEW, MAP_SKY_VIEW, MAP_SCREENSHOT);
 108 |         inputManager.addListener(this, MAP_ORBIT_LEFT, MAP_ORBIT_RIGHT, MAP_ORBIT_UP,
 109 |                 MAP_ORBIT_DOWN, MAP_PITCH_UP_KEY, MAP_PITCH_DOWN_KEY, MAP_ZOOM_IN, MAP_ZOOM_OUT);
 110 |     }
```
```java
 112 |     private void setupScreenshots(SimpleApplication app) {
 113 |         java.io.File dir = new java.io.File(Constants.CAPTURE_DIR);
 114 |         if (!dir.exists()) {
 115 |             dir.mkdirs();
 116 |         }
 117 |         this.screenshotState = new ScreenshotAppState(Constants.CAPTURE_DIR);
 118 |         app.getStateManager().attach(screenshotState);
 119 |     }
```
- **`app.getFlyByCamera().setEnabled(false)` :** garantit qu'aucune caméra parasite ne déplace la vue.
- **`resetToDefault()` :** démarre légèrement décalé (`yaw - 0.6f`, `distance + 4f`) pour produire automatiquement un travelling d'accueil fluide de 2 secondes vers la vue optimale.

### Boucle par frame et sécurité anti-passage sous le sol
```java
 153 |     public void update(float tpf) {
 154 |         if (introPlaying) {
 155 |             introElapsed += tpf;
 156 |             if (introElapsed >= Constants.CAM_INTRO_DURATION) {
 157 |                 introPlaying = false;
 158 |             }
 159 |         }
 160 |         float alpha = FastMath.clamp(tpf * Constants.CAM_SMOOTH_SPEED, 0f, 1f);
 161 |         yaw = interpolateAngle(yaw, targetYaw, alpha);
 162 |         pitch = FastMath.interpolateLinear(alpha, pitch, targetPitch);
 163 |         distance = FastMath.interpolateLinear(alpha, distance, targetDistance);
 164 |         applyCameraTransform();
 165 |     }
```
```java
 167 |     private void applyCameraTransform() {
 168 |         float minPitch = Constants.CAM_MIN_PITCH_DEG * FastMath.DEG_TO_RAD;
 169 |         float maxPitch = topViewActive
 170 |                 ? Constants.CAM_TOP_PITCH_DEG * FastMath.DEG_TO_RAD
 171 |                 : Constants.CAM_MAX_PITCH_DEG * FastMath.DEG_TO_RAD;
 172 |         pitch = FastMath.clamp(pitch, minPitch, maxPitch);
 173 |         distance = FastMath.clamp(distance, Constants.CAM_MIN_DIST, Constants.CAM_MAX_DIST);
 174 | 
 175 |         float orbitPitch = Math.max(pitch, HORIZON_PITCH_RAD);
 176 |         float cosPitch = FastMath.cos(orbitPitch);
 177 |         float x = target.x + distance * cosPitch * FastMath.sin(yaw);
 178 |         float y = target.y + distance * FastMath.sin(orbitPitch);
 179 |         float z = target.z + distance * cosPitch * FastMath.cos(yaw);
 180 | 
 181 |         // Sécurité absolue : impossible de passer sous le sol même en regardant vers le ciel
 182 |         y = Math.max(y, Constants.CAM_MIN_HEIGHT);
 183 |         camera.setLocation(new Vector3f(x, y, z));
 184 | 
 185 |         float lookUpOffset = (pitch < HORIZON_PITCH_RAD)
 186 |                 ? distance * FastMath.sin(HORIZON_PITCH_RAD - pitch) * 1.15f
 187 |                 : 0f;
 188 |         Vector3f lookPoint = new Vector3f(target.x, target.y + lookUpOffset, target.z);
 189 |         camera.lookAt(lookPoint, Vector3f.UNIT_Y);
 190 |     }
```
- **`FastMath.clamp(pitch, minPitch, maxPitch)` :** autorise l'inclinaison de `-18°` (vue basse vers le ciel) à `82°` (ou `89°` si `topViewActive` via touche `V`).
- **`orbitPitch = Math.max(pitch, HORIZON_PITCH_RAD)` :** quand le joueur descend sous `4°`, la caméra reste à hauteur de rue et incline son point visé (`lookAt`) vers le haut pour admirer le ciel HDRI sans passer sous le terrain.
- **`y = Math.max(y, Constants.CAM_MIN_HEIGHT)` :** filet de sécurité mathématique absolu ; la caméra reste toujours au moins à `0.75` unité au-dessus du sol.

```java
 192 |     private float interpolateAngle(float current, float goal, float alpha) {
 193 |         float diff = normalizeAngle(goal - current);
 194 |         return normalizeAngle(current + diff * alpha);
 195 |     }
```
```java
 197 |     private float normalizeAngle(float angle) {
 198 |         while (angle > FastMath.PI) {
 199 |             angle -= FastMath.TWO_PI;
 200 |         }
 201 |         while (angle < -FastMath.PI) {
 202 |             angle += FastMath.TWO_PI;
 203 |         }
 204 |         return angle;
 205 |     }
```
- **`normalizeAngle` :** ramène toujours `yaw` dans `[-π, π]` pour éviter tout « grand tour » à 360° lors de l'interpolation entre `+179°` et `-179°`.

### Événements souris/clavier, vue dessus et nettoyage
```java
 207 |     @Override
 208 |     public void onAction(String name, boolean isPressed, float tpf) {
 209 |         if (MAP_SCREENSHOT.equals(name) && isPressed && screenshotState != null) {
 210 |             screenshotState.takeScreenshot();
 211 |             return;
 212 |         }
 213 |         if (!enabled || introPlaying) {
 214 |             orbiting = false;
 215 |             return;
 216 |         }
 217 |         if (MAP_ORBIT_TOGGLE.equals(name)) {
 218 |             orbiting = isPressed;
 219 |         } else if (MAP_TOP_VIEW.equals(name) && isPressed) {
 220 |             toggleTopView();
 221 |         } else if (MAP_SKY_VIEW.equals(name) && isPressed) {
 222 |             toggleSkyView();
 223 |         }
 224 |     }
```
```java
 226 |     private void toggleTopView() {
 227 |         topViewActive = !topViewActive;
 228 |         if (topViewActive) {
 229 |             skyViewActive = false;
 230 |             savedPitchBeforeTop = targetPitch;
 231 |             targetPitch = Constants.CAM_TOP_PITCH_DEG * FastMath.DEG_TO_RAD;
 232 |         } else {
 233 |             targetPitch = savedPitchBeforeTop;
 234 |         }
 235 |     }
```
```java
 237 |     private void toggleSkyView() {
 238 |         skyViewActive = !skyViewActive;
 239 |         if (skyViewActive) {
 240 |             topViewActive = false;
 241 |             savedPitchBeforeSky = targetPitch;
 242 |             targetPitch = -8.0f * FastMath.DEG_TO_RAD;
 243 |         } else {
 244 |             targetPitch = Math.max(savedPitchBeforeSky, 20.0f * FastMath.DEG_TO_RAD);
 245 |         }
 246 |     }
```
```java
 248 |     @Override
 249 |     public void onAnalog(String name, float value, float tpf) {
 250 |         if (!enabled || introPlaying) {
 251 |             return;
 252 |         }
 253 |         if (MAP_ZOOM_IN.equals(name)) {
 254 |             targetDistance = FastMath.clamp(targetDistance - ZOOM_STEP,
 255 |                     Constants.CAM_MIN_DIST, Constants.CAM_MAX_DIST);
 256 |         } else if (MAP_ZOOM_OUT.equals(name)) {
 257 |             targetDistance = FastMath.clamp(targetDistance + ZOOM_STEP,
 258 |                     Constants.CAM_MIN_DIST, Constants.CAM_MAX_DIST);
 259 |         } else if (MAP_PITCH_UP_KEY.equals(name) && !topViewActive) {
 260 |             skyViewActive = false;
 261 |             float min = Constants.CAM_MIN_PITCH_DEG * FastMath.DEG_TO_RAD;
 262 |             float max = Constants.CAM_MAX_PITCH_DEG * FastMath.DEG_TO_RAD;
 263 |             targetPitch = FastMath.clamp(targetPitch + value * KEY_PITCH_SENSITIVITY, min, max);
 264 |         } else if (MAP_PITCH_DOWN_KEY.equals(name) && !topViewActive) {
 265 |             skyViewActive = false;
 266 |             float min = Constants.CAM_MIN_PITCH_DEG * FastMath.DEG_TO_RAD;
 267 |             float max = Constants.CAM_MAX_PITCH_DEG * FastMath.DEG_TO_RAD;
 268 |             targetPitch = FastMath.clamp(targetPitch - value * KEY_PITCH_SENSITIVITY, min, max);
 269 |         } else if (orbiting) {
 270 |             handleOrbitAnalog(name, value);
 271 |         }
 272 |     }
```
```java
 274 |     private void handleOrbitAnalog(String name, float value) {
 275 |         if (MAP_ORBIT_LEFT.equals(name)) {
 276 |             targetYaw = normalizeAngle(targetYaw + value * ORBIT_SENSITIVITY);
 277 |         } else if (MAP_ORBIT_RIGHT.equals(name)) {
 278 |             targetYaw = normalizeAngle(targetYaw - value * ORBIT_SENSITIVITY);
 279 |         } else if (MAP_ORBIT_UP.equals(name) && !topViewActive) {
 280 |             skyViewActive = false;
 281 |             float min = Constants.CAM_MIN_PITCH_DEG * FastMath.DEG_TO_RAD;
 282 |             float max = Constants.CAM_MAX_PITCH_DEG * FastMath.DEG_TO_RAD;
 283 |             targetPitch = FastMath.clamp(targetPitch + value * ORBIT_SENSITIVITY, min, max);
 284 |         } else if (MAP_ORBIT_DOWN.equals(name) && !topViewActive) {
 285 |             skyViewActive = false;
 286 |             float min = Constants.CAM_MIN_PITCH_DEG * FastMath.DEG_TO_RAD;
 287 |             float max = Constants.CAM_MAX_PITCH_DEG * FastMath.DEG_TO_RAD;
 288 |             targetPitch = FastMath.clamp(targetPitch - value * ORBIT_SENSITIVITY, min, max);
 289 |         }
 290 |     }
```
```java
 128 |     public void setPoseImmediate(float yawDeg, float pitchDeg, float dist) {
 129 |         this.introPlaying = false;
 130 |         this.targetYaw = normalizeAngle(yawDeg * FastMath.DEG_TO_RAD);
 131 |         this.targetPitch = pitchDeg * FastMath.DEG_TO_RAD;
 132 |         this.targetDistance = dist;
 133 |         this.yaw = this.targetYaw;
 134 |         this.pitch = this.targetPitch;
 135 |         this.distance = this.targetDistance;
 136 |         applyCameraTransform();
 137 |     }
```
```java
 142 |     public void captureScreenshot() {
 143 |         if (screenshotState != null) {
 144 |             screenshotState.takeScreenshot();
 145 |         }
 146 |     }
```
```java
 297 |     public float getYaw() {
 298 |         return yaw;
 299 |     }
```
```java
 306 |     public void setEnabled(boolean enabled) {
 307 |         this.enabled = enabled;
 308 |         if (!enabled) {
 309 |             this.orbiting = false;
 310 |         }
 311 |     }
```
```java
 314 |     public boolean isIntroPlaying() {
 315 |         return introPlaying;
 316 |     }
```
```java
 323 |     public void cleanup(SimpleApplication app) {
 324 |         String[] mappings = {
 325 |             MAP_ORBIT_TOGGLE, MAP_ORBIT_LEFT, MAP_ORBIT_RIGHT,
 326 |             MAP_ORBIT_UP, MAP_ORBIT_DOWN, MAP_PITCH_UP_KEY, MAP_PITCH_DOWN_KEY,
 327 |             MAP_ZOOM_IN, MAP_ZOOM_OUT, MAP_TOP_VIEW, MAP_SKY_VIEW, MAP_SCREENSHOT
 328 |         };
 329 |         for (String mapping : mappings) {
 330 |             if (inputManager.hasMapping(mapping)) {
 331 |                 inputManager.deleteMapping(mapping);
 332 |             }
 333 |         }
 334 |         inputManager.removeListener(this);
 335 |         if (screenshotState != null) {
 336 |             app.getStateManager().detach(screenshotState);
 337 |         }
 338 |     }
```

- **Piège classique :** Oublier de détacher `ScreenshotAppState` ou les mappings dans `cleanup` provoque des collisions de touches ou fuites mémoire au changement de niveau.
- **Comment le voir à l'écran :** Maintenir le clic droit et glisser vers le bas (ou appuyer sur `C` / `PageDown`) fait descendre la caméra à hauteur de voiture pour admirer le ciel et les façades sans jamais passer sous le sol ; la molette zoome ; `V` bascule vers la vue du dessus.

> **À retenir**  
> Le socle (`Constants`, `Main`, `BoardNode`, `VehicleNode`, `VehicleFactory`, `CameraController`) met en place toute la géométrie et une caméra incassable avant même d'ajouter les entrées de conduite.


---

# 5. Étude détaillée fichier par fichier (Partie 2 : interactions & cinématique)

> **Résumé du chapitre (3 lignes)**  
> Cette deuxième partie détaille les 5 classes qui rendent le stage véritablement jouable.  
> Elle couvre `VehicleSelector`, `KeyLayout`, `InputMapper`, `VehicleDriveControl` et `ExitCutscene`.  
> Vous y verrez comment la sélection, l'orientation clavier selon la caméra et la machine à états fonctionnent.

---

## 5.7 `control/VehicleSelector.java` (T4.6)

- **Rôle :** Détecter quel véhicule le joueur clique avec le bouton gauche via un rayon 3D (`Ray`), allumer son halo de sélection et démarrer le chronomètre au tout premier clic.
- **Pourquoi ce fichier existe :** Isoler la logique de *ray picking* jME hors de `GameState`.
- **Package / Couche :** `ma.estk.gridlock3d.control`.
- **Concept(s) POO illustré(s) :** Encapsulation, interface `ActionListener` et délégation par callbacks (`Consumer<VehicleNode>`, `Runnable`).

### Imports, attributs et constructeur
```java
   1 | package ma.estk.gridlock3d.control;
   2 | 
   3 | import com.jme3.collision.CollisionResult;
   4 | import com.jme3.collision.CollisionResults;
   5 | import com.jme3.input.InputManager;
   6 | import com.jme3.input.MouseInput;
   7 | import com.jme3.input.controls.ActionListener;
   8 | import com.jme3.input.controls.MouseButtonTrigger;
   9 | import com.jme3.math.Ray;
  10 | import com.jme3.math.Vector2f;
  11 | import com.jme3.math.Vector3f;
  12 | import com.jme3.renderer.Camera;
  13 | import com.jme3.scene.Node;
  14 | import com.jme3.scene.Spatial;
  15 | import java.util.function.Consumer;
  16 | import ma.estk.gridlock3d.scene.VehicleNode;
```
```java
  26 |     private static final String MAP_SELECT = "VehicleLeftClickSelect";
  27 |     private final Camera camera;
  28 |     private final InputManager inputManager;
  29 |     private final Node vehiclesRoot;
  30 |     private final Consumer<VehicleNode> onVehicleSelected;
  31 |     private VehicleNode selectedNode;
  32 |     private boolean enabled = true;
  33 |     private boolean firstClickFired = false;
  34 |     private Runnable onFirstSelection;
```
```java
  47 |     public VehicleSelector(Camera camera, InputManager inputManager, Node vehiclesRoot,
  48 |                            Consumer<VehicleNode> onVehicleSelected) {
  49 |         this.camera = camera;
  50 |         this.inputManager = inputManager;
  51 |         this.vehiclesRoot = vehiclesRoot;
  52 |         this.onVehicleSelected = onVehicleSelected;
  53 |         registerInput();
  54 |     }
```
```java
  56 |     private void registerInput() {
  57 |         inputManager.addMapping(MAP_SELECT, new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
  58 |         inputManager.addListener(this, MAP_SELECT);
  59 |     }
```
```java
  66 |     public void setOnFirstSelection(Runnable onFirstSelection) {
  67 |         this.onFirstSelection = onFirstSelection;
  68 |     }
```

### Méthode `onAction` et lancer de rayon (`pickVehicleAtCursor`)
```java
  70 |     @Override
  71 |     public void onAction(String name, boolean isPressed, float tpf) {
  72 |         if (!enabled || !isPressed || !MAP_SELECT.equals(name)) {
  73 |             return;
  74 |         }
  75 |         VehicleNode hit = pickVehicleAtCursor();
  76 |         if (hit != null) {
  77 |             select(hit);
  78 |         }
  79 |     }
```
```java
  81 |     private VehicleNode pickVehicleAtCursor() {
  82 |         Vector2f cursor = inputManager.getCursorPosition();
  83 |         Vector3f origin = camera.getWorldCoordinates(cursor, 0f);
  84 |         Vector3f farPoint = camera.getWorldCoordinates(cursor, 1f);
  85 |         Vector3f direction = farPoint.subtractLocal(origin).normalizeLocal();
  86 |         Ray ray = new Ray(origin, direction);
  87 | 
  88 |         CollisionResults results = new CollisionResults();
  89 |         vehiclesRoot.collideWith(ray, results);
  90 |         if (results.size() == 0) {
  91 |             return null;
  92 |         }
  93 |         CollisionResult closest = results.getClosestCollision();
  94 |         return findParentVehicleNode(closest.getGeometry());
  95 |     }
```
```java
  97 |     private VehicleNode findParentVehicleNode(Spatial spatial) {
  98 |         Spatial current = spatial;
  99 |         while (current != null) {
 100 |             if (current instanceof VehicleNode vehicleNode) {
 101 |                 return vehicleNode;
 102 |             }
 103 |             current = current.getParent();
 104 |         }
 105 |         return null;
 106 |     }
```
- **`camera.getWorldCoordinates(cursor, 0f)` puis `1f` :** projette le point 2D de la souris vers deux points 3D (plan proche et plan lointain) pour former la direction du rayon invisible.
- **`vehiclesRoot.collideWith(ray, results)` :** ne teste l'intersection **que** sur le sous-arbre des véhicules (jamais sur les centaines d'arbres du décor), garantissant une réponse instantanée.
- **`findParentVehicleNode` :** le rayon frappe une sous-géométrie (`Mesh`) à l'intérieur du `.glb` ; on remonte donc les parents avec `getParent()` jusqu'à trouver le `VehicleNode` complet.

### Sélection, désélection et nettoyage
```java
 113 |     public void select(VehicleNode node) {
 114 |         if (selectedNode != null) {
 115 |             selectedNode.setSelected(false);
 116 |         }
 117 |         selectedNode = node;
 118 |         if (selectedNode != null) {
 119 |             selectedNode.setSelected(true);
 120 |             if (!firstClickFired) {
 121 |                 firstClickFired = true;
 122 |                 if (onFirstSelection != null) {
 123 |                     onFirstSelection.run();
 124 |                 }
 125 |             }
 126 |         }
 127 |         if (onVehicleSelected != null) {
 128 |             onVehicleSelected.accept(selectedNode);
 129 |         }
 130 |     }
```
```java
 133 |     public VehicleNode getSelectedNode() {
 134 |         return selectedNode;
 135 |     }
```
```java
 142 |     public void setEnabled(boolean enabled) {
 143 |         this.enabled = enabled;
 144 |     }
```
```java
 149 |     public void cleanup() {
 150 |         if (inputManager.hasMapping(MAP_SELECT)) {
 151 |             inputManager.deleteMapping(MAP_SELECT);
 152 |         }
 153 |         inputManager.removeListener(this);
 154 |         selectedNode = null;
 155 |     }
```
- **Ligne `if (!firstClickFired)` :** garantit que `onFirstSelection.run()` (`gameSession.startTimer()`) n'est exécuté qu'au **premier** clic sur une voiture, conformément au cahier des charges.

- **Piège classique :** Tester `collideWith` sur `rootNode` entier sélectionnerait le sol ou les murets à la place des véhicules.
- **Comment le voir à l'écran :** Cliquer sur une voiture allume son halo cyan ; cliquer sur une autre éteint l'ancien halo et allume le nouveau.

---

## 5.8 `control/KeyLayout.java` (T4.7)

- **Rôle :** Définir les touches de direction pour les claviers `AZERTY`, `QWERTY` ou `AUTO` (qui accepte simultanément ZQSD et WASD).
- **Pourquoi ce fichier existe :** Éviter les `if/else` dispersés dans `InputMapper` et faciliter un futur sélecteur de clavier dans les paramètres de B.
- **Package / Couche :** `ma.estk.gridlock3d.control`.
- **Concept(s) POO illustré(s) :** `enum` riche avec attributs privés, constructeur d'énumération et copies défensives (`clone()`).

```java
   1 | package ma.estk.gridlock3d.control;
   2 | 
   3 | import com.jme3.input.KeyInput;
```
```java
  20 |     private final String label;
  21 |     private final int[] upKeys;
  22 |     private final int[] leftKeys;
  23 |     private final int[] downKeys;
  24 |     private final int[] rightKeys;
```
```java
  26 |     KeyLayout(String label, int[] upKeys, int[] leftKeys, int[] downKeys, int[] rightKeys) {
  27 |         this.label = label;
  28 |         this.upKeys = upKeys;
  29 |         this.leftKeys = leftKeys;
  30 |         this.downKeys = downKeys;
  31 |         this.rightKeys = rightKeys;
  32 |     }
```
```java
  35 |     public String getLabel() {
  36 |         return label;
  37 |     }
```
```java
  40 |     public int[] getUpKeys() {
  41 |         return upKeys.clone();
  42 |     }
```
```java
  45 |     public int[] getLeftKeys() {
  46 |         return leftKeys.clone();
  47 |     }
```
```java
  50 |     public int[] getDownKeys() {
  51 |         return downKeys.clone();
  52 |     }
```
```java
  55 |     public int[] getRightKeys() {
  56 |         return rightKeys.clone();
  57 |     }
```
- **`upKeys.clone()` :** copie défensive ; empêche un code appelant de modifier le tableau interne de l'énumération.

- **Piège classique :** Associer uniquement `Z` bloquerait les utilisateurs sur clavier QWERTY (d'où `AUTO` qui déclare `{KEY_Z, KEY_W}` et `{KEY_Q, KEY_A}`).
- **Comment le voir à l'écran :** `Z`, `W` et `↑` produisent exactement le même mouvement vers le haut de l'écran.

---

## 5.9 `control/InputMapper.java` (T4.7)

- **Rôle :** Convertir une direction écran (`↑`, `↓`, `←`, `→` ou ZQSD/WASD) en `Direction` logique de la grille selon l'angle horizontal (`yaw`) de la caméra, tout en ignorant `Ctrl+Z`.
- **Pourquoi ce fichier existe :** Sans ce calcul, tourner la caméra de 180° inverserait toutes les commandes pour le joueur.
- **Package / Couche :** `ma.estk.gridlock3d.control`.
- **Concept(s) POO illustré(s) :** Composition (`CameraController`, `KeyLayout`), interface imbriquée (`DriveInputListener`), encapsulation.

### Imports, attributs et constructeur
```java
   1 | package ma.estk.gridlock3d.control;
   2 | 
   3 | import com.jme3.input.InputManager;
   4 | import com.jme3.input.KeyInput;
   5 | import com.jme3.input.controls.ActionListener;
   6 | import com.jme3.input.controls.KeyTrigger;
   7 | import com.jme3.math.FastMath;
   8 | import ma.estk.gridlock3d.model.Direction;
```
```java
  18 |     private static final String MAP_UP = "DriveScreenUp";
  19 |     private static final String MAP_DOWN = "DriveScreenDown";
  20 |     private static final String MAP_LEFT = "DriveScreenLeft";
  21 |     private static final String MAP_RIGHT = "DriveScreenRight";
  22 |     private static final String MAP_CTRL_L = "DriveModifierLCtrl";
  23 |     private static final String MAP_CTRL_R = "DriveModifierRCtrl";
  24 |     private final InputManager inputManager;
  25 |     private final CameraController cameraController;
  26 |     private final KeyLayout keyLayout;
  27 |     private final DriveInputListener listener;
  28 |     private boolean ctrlHeld = false;
  29 |     private boolean enabled = true;
  30 |     private String activeMapping = null;
  31 |     public InputMapper(InputManager inputManager, CameraController cameraController,
```
```java
  48 |     public InputMapper(InputManager inputManager, CameraController cameraController,
  49 |                        KeyLayout keyLayout, DriveInputListener listener) {
  50 |         this.inputManager = inputManager;
  51 |         this.cameraController = cameraController;
  52 |         this.keyLayout = keyLayout;
  53 |         this.listener = listener;
  54 |         registerMappings();
  55 |     }
```
```java
  57 |     private void registerMappings() {
  58 |         addDirectionMapping(MAP_UP, KeyInput.KEY_UP, keyLayout.getUpKeys());
  59 |         addDirectionMapping(MAP_DOWN, KeyInput.KEY_DOWN, keyLayout.getDownKeys());
  60 |         addDirectionMapping(MAP_LEFT, KeyInput.KEY_LEFT, keyLayout.getLeftKeys());
  61 |         addDirectionMapping(MAP_RIGHT, KeyInput.KEY_RIGHT, keyLayout.getRightKeys());
  62 |         inputManager.addMapping(MAP_CTRL_L, new KeyTrigger(KeyInput.KEY_LCONTROL));
  63 |         inputManager.addMapping(MAP_CTRL_R, new KeyTrigger(KeyInput.KEY_RCONTROL));
  64 |         inputManager.addListener(this, MAP_UP, MAP_DOWN, MAP_LEFT, MAP_RIGHT, MAP_CTRL_L, MAP_CTRL_R);
  65 |     }
```
```java
  67 |     private void addDirectionMapping(String mapping, int arrowKey, int[] layoutKeys) {
  68 |         inputManager.addMapping(mapping, new KeyTrigger(arrowKey));
  69 |         for (int key : layoutKeys) {
  70 |             inputManager.addMapping(mapping, new KeyTrigger(key));
  71 |         }
  72 |     }
```

### Écoute clavier et conversion selon le quadrant caméra
```java
  74 |     @Override
  75 |     public void onAction(String name, boolean isPressed, float tpf) {
  76 |         if (MAP_CTRL_L.equals(name) || MAP_CTRL_R.equals(name)) {
  77 |             ctrlHeld = isPressed;
  78 |             return;
  79 |         }
  80 |         if (!enabled || (isPressed && ctrlHeld)) {
  81 |             return;
  82 |         }
  83 |         if (isPressed && activeMapping == null) {
  84 |             activeMapping = name;
  85 |             Direction dir = toBoardDirection(name, cameraController.getYaw());
  86 |             if (dir != null && listener != null) {
  87 |                 listener.onDirectionPressed(dir);
  88 |             }
  89 |         } else if (!isPressed && name.equals(activeMapping)) {
  90 |             activeMapping = null;
  91 |             if (listener != null) {
  92 |                 listener.onDirectionReleased();
  93 |             }
  94 |         }
  95 |     }
```
- **`if (!enabled || (isPressed && ctrlHeld)) return;` :** si la touche `Ctrl` est enfoncée (pour `Ctrl+Z` Annuler géré par A/B), `InputMapper` ignore l'appui pour ne pas faire reculer la voiture par erreur !
- **`activeMapping` :** mémorise quelle touche est maintenue afin que seul son relâchement arrête la conduite.

```java
 105 |     public Direction toBoardDirection(String mapping, float yawRad) {
 106 |         int quadrant = Math.round(yawRad / FastMath.HALF_PI);
 107 |         float snappedYaw = quadrant * FastMath.HALF_PI;
 108 |         float sin = FastMath.sin(snappedYaw);
 109 |         float cos = FastMath.cos(snappedYaw);
 110 | 
 111 |         float worldDx;
 112 |         float worldDz;
 113 |         switch (mapping) {
 114 |             case MAP_UP -> { worldDx = -sin; worldDz = -cos; }
 115 |             case MAP_DOWN -> { worldDx = sin; worldDz = cos; }
 116 |             case MAP_RIGHT -> { worldDx = cos; worldDz = -sin; }
 117 |             case MAP_LEFT -> { worldDx = -cos; worldDz = sin; }
 118 |             default -> { return null; }
 119 |         }
 120 |         return (Math.abs(worldDx) > Math.abs(worldDz))
 121 |                 ? (worldDx > 0f ? Direction.RIGHT : Direction.LEFT)
 122 |                 : (worldDz > 0f ? Direction.DOWN : Direction.UP);
 123 |     }
```
- **`int quadrant = Math.round(yawRad / FastMath.HALF_PI);` :** arrondit l'angle libre de la caméra au multiple de `90°` le plus proche (`0°`, `90°`, `180°`, `-90°`).
- **Projection `(worldDx, worldDz)` :** calcule où pointe le « haut de l'écran » en coordonnées du parking, puis retourne `Direction.UP`, `DOWN`, `LEFT` ou `RIGHT`.

```java
 130 |     public void setEnabled(boolean enabled) {
 131 |         this.enabled = enabled;
 132 |         if (!enabled && activeMapping != null) {
 133 |             activeMapping = null;
 134 |             if (listener != null) {
 135 |                 listener.onDirectionReleased();
 136 |             }
 137 |         }
 138 |     }
```
```java
 143 |     public void cleanup() {
 144 |         String[] mappings = {MAP_UP, MAP_DOWN, MAP_LEFT, MAP_RIGHT, MAP_CTRL_L, MAP_CTRL_R};
 145 |         for (String mapping : mappings) {
 146 |             if (inputManager.hasMapping(mapping)) {
 147 |                 inputManager.deleteMapping(mapping);
 148 |             }
 149 |         }
 150 |         inputManager.removeListener(this);
 151 |     }
```

- **Piège classique :** Utiliser directement les degrés sans convertir en radians ou oublier de libérer `activeMapping` quand on désactive les entrées.
- **Comment le voir à l'écran :** Faites pivoter la caméra à 90° ou 180° puis appuyez sur `↑` : la voiture avance toujours vers le fond de votre écran.

---

## 5.10 `control/VehicleDriveControl.java` (T4.7)

- **Rôle :** Gérer la conduite continue d'un véhicule le long de son axe sur le plateau pendant qu'une touche est maintenue, l'aimantation sur la case la plus proche au relâchement et l'envoi d'un unique coup à `GameSession`.
- **Pourquoi ce fichier existe :** Porter l'animation fluide et la machine à états directement sur chaque `VehicleNode` sans dupliquer de règles de collision.
- **Package / Couche :** `ma.estk.gridlock3d.control`.
- **Concept(s) POO illustré(s) :** Héritage de classe abstraite (`extends AbstractControl`), patron État (`DriveState { IDLE, DRIVING, SNAPPING }`), interface callback (`MoveCommitListener`).

### Imports, machine à états, attributs et constructeur
```java
   1 | package ma.estk.gridlock3d.control;
   2 | 
   3 | import com.jme3.math.FastMath;
   4 | import com.jme3.math.Vector3f;
   5 | import com.jme3.renderer.RenderManager;
   6 | import com.jme3.renderer.ViewPort;
   7 | import com.jme3.scene.control.AbstractControl;
   8 | import ma.estk.gridlock3d.model.Board;
   9 | import ma.estk.gridlock3d.model.Direction;
  10 | import ma.estk.gridlock3d.model.Orientation;
  11 | import ma.estk.gridlock3d.model.Vehicle;
  12 | import ma.estk.gridlock3d.scene.BoardNode;
  13 | import ma.estk.gridlock3d.scene.VehicleNode;
  14 | import ma.estk.gridlock3d.util.Constants;
```
```java
  36 |     private static final float SHAKE_DURATION = 0.22f;
  37 |     private static final float SHAKE_AMPLITUDE = 0.14f;
  38 |     private final VehicleNode vehicleNode;
  39 |     private final Vehicle vehicle;
  40 |     private final Board board;
  41 |     private final MoveCommitListener commitListener;
  42 |     private DriveState state = DriveState.IDLE;
  43 |     private Direction activeDirection;
  44 |     private float currentStepOffset = 0f;
  45 |     private float maxForwardSteps = 0f;
  46 |     private int snapTargetSteps = 0;
  47 |     private float shakeRemaining = 0f;
  48 |     public VehicleDriveControl(VehicleNode vehicleNode, Vehicle vehicle,
```
```java
  59 |     public VehicleDriveControl(VehicleNode vehicleNode, Vehicle vehicle,
  60 |                                Board board, MoveCommitListener commitListener) {
  61 |         this.vehicleNode = vehicleNode;
  62 |         this.vehicle = vehicle;
  63 |         this.board = board;
  64 |         this.commitListener = commitListener;
  65 |     }
```

### Déclenchement (`startDrive`) et freinage (`stopDrive`)
```java
  73 |     public void startDrive(Direction direction) {
  74 |         if (state != DriveState.IDLE) {
  75 |             return;
  76 |         }
  77 |         if (!matchesVehicleAxis(direction)) {
  78 |             shakeRemaining = SHAKE_DURATION;
  79 |             // TODO(B) : appeler SoundManager pour le son de refus (bump.wav)
  80 |             return;
  81 |         }
  82 |         this.activeDirection = direction;
  83 |         this.currentStepOffset = 0f;
  84 |         this.maxForwardSteps = computeFreeStepsFromBoard(direction);
  85 |         if (this.maxForwardSteps <= 0f) {
  86 |             shakeRemaining = SHAKE_DURATION;
  87 |             // TODO(B) : appeler SoundManager pour le son de choc/blocage (bump.wav)
  88 |             return;
  89 |         }
  90 |         this.state = DriveState.DRIVING;
  91 |     }
```
- **Règle R3 (`!matchesVehicleAxis`) :** si l'utilisateur appuie perpendiculairement à l'axe du véhicule, aucun déplacement n'a lieu : `shakeRemaining = SHAKE_DURATION` fait vibrer la carrosserie et un `TODO(B)` prépare le son de refus.
- **Règle R4 (`computeFreeStepsFromBoard`) :** interroge `Board.getMinDelta` / `getMaxDelta` sur une copie pour connaître le nombre exact de cases libres devant le véhicule et passe dans l'état `DriveState.DRIVING`.

```java
  96 |     public void stopDrive() {
  97 |         if (state != DriveState.DRIVING) {
  98 |             return;
  99 |         }
 100 |         this.snapTargetSteps = Math.max(0, Math.min(Math.round(currentStepOffset), (int) maxForwardSteps));
 101 |         this.state = DriveState.SNAPPING;
 102 |         // TODO(B) : appeler SoundManager pour le son de freinage (brake.wav)
 103 |     }
```
- **`Math.round(currentStepOffset)` :** arrondit la progression visuelle vers la case entière la plus proche et passe en `DriveState.SNAPPING`.

### Boucle d'animation (`controlUpdate`) et calcul des bornes via `Board`
```java
 105 |     @Override
 106 |     protected void controlUpdate(float tpf) {
 107 |         updateWrongAxisShake(tpf);
 108 |         if (state == DriveState.DRIVING) {
 109 |             float speedCells = Constants.DRIVE_SPEED / Constants.CELL;
 110 |             currentStepOffset = Math.min(maxForwardSteps, currentStepOffset + speedCells * tpf);
 111 |             applyVisualTranslation(currentStepOffset);
 112 |         } else if (state == DriveState.SNAPPING) {
 113 |             float alpha = FastMath.clamp(tpf * Constants.SNAP_SPEED, 0f, 1f);
 114 |             currentStepOffset = FastMath.interpolateLinear(alpha, currentStepOffset, snapTargetSteps);
 115 |             applyVisualTranslation(currentStepOffset);
 116 |             if (Math.abs(currentStepOffset - snapTargetSteps) < 0.01f) {
 117 |                 finishSnap();
 118 |             }
 119 |         }
 120 |     }
```
```java
 122 |     private void finishSnap() {
 123 |         currentStepOffset = snapTargetSteps;
 124 |         applyVisualTranslation(currentStepOffset);
 125 |         state = DriveState.IDLE;
 126 |         if (snapTargetSteps > 0 && commitListener != null) {
 127 |             commitListener.onMoveCommitted(vehicle, activeDirection, snapTargetSteps);
 128 |         }
 129 |         currentStepOffset = 0f;
 130 |         snapTargetSteps = 0;
 131 |     }
```
```java
 133 |     private void updateWrongAxisShake(float tpf) {
 134 |         if (shakeRemaining <= 0f) {
 135 |             return;
 136 |         }
 137 |         shakeRemaining = Math.max(0f, shakeRemaining - tpf);
 138 |         float offset = (shakeRemaining > 0f)
 139 |                 ? FastMath.sin(shakeRemaining * 55f) * SHAKE_AMPLITUDE
 140 |                 : 0f;
 141 |         vehicleNode.getModelRoot().setLocalTranslation(offset, 0f, 0f);
 142 |     }
```
```java
 144 |     private void applyVisualTranslation(float stepsAlongDirection) {
 145 |         boolean horiz = vehicle.getOrientation() == Orientation.HORIZONTAL;
 146 |         Vector3f origin = BoardNode.vehicleCenter(vehicle.getRow(), vehicle.getCol(), vehicle.getLength(), horiz);
 147 |         float dx = directionDeltaCol(activeDirection) * stepsAlongDirection * Constants.CELL;
 148 |         float dz = directionDeltaRow(activeDirection) * stepsAlongDirection * Constants.CELL;
 149 |         vehicleNode.setLocalTranslation(origin.x + dx, origin.y, origin.z + dz);
 150 |     }
```
```java
 152 |     private float computeFreeStepsFromBoard(Direction dir) {
 153 |         // Règle n°2 : on interroge exclusivement une copie de Board pour connaître les bornes légales
 154 |         Board probe = board.copy();
 155 |         Vehicle probeVehicle = probe.getVehicleById(vehicle.getId());
 156 |         if (probeVehicle == null) {
 157 |             return 0f;
 158 |         }
 159 |         return switch (dir) {
 160 |             case LEFT, UP -> Math.max(0, -probe.getMinDelta(probeVehicle));
 161 |             case RIGHT, DOWN -> Math.max(0, probe.getMaxDelta(probeVehicle));
 162 |         };
 163 |     }
```
```java
 165 |     private boolean matchesVehicleAxis(Direction dir) {
 166 |         if (vehicle.getOrientation() == Orientation.HORIZONTAL) {
 167 |             return dir == Direction.LEFT || dir == Direction.RIGHT;
 168 |         }
 169 |         return dir == Direction.UP || dir == Direction.DOWN;
 170 |     }
```
```java
 172 |     private int directionDeltaCol(Direction dir) {
 173 |         return switch (dir) {
 174 |             case RIGHT -> 1;
 175 |             case LEFT -> -1;
 176 |             default -> 0;
 177 |         };
 178 |     }
```
```java
 180 |     private int directionDeltaRow(Direction dir) {
 181 |         return switch (dir) {
 182 |             case DOWN -> 1;
 183 |             case UP -> -1;
 184 |             default -> 0;
 185 |         };
 186 |     }
```
```java
 189 |     public DriveState getState() {
 190 |         return state;
 191 |     }
```
```java
 193 |     @Override
 194 |     protected void controlRender(RenderManager rm, ViewPort vp) {
 195 |         // Aucun rendu personnalisé requis
 196 |     }
```
- **`Board probe = board.copy();` :** règle n°2 respectée à 100 % — nous n'écrivons jamais de logique de collision dans `control/` ; nous lisons directement `probe.getMinDelta(...)` et `probe.getMaxDelta(...)` via `probe.getVehicleById(vehicle.getId())`.
- **`finishSnap()` :** appelle `commitListener.onMoveCommitted(...)` une seule fois lorsque la voiture est bien calée sur sa case finale.

- **Piège classique :** Déplacer directement l'entité `Vehicle` pendant le glissement corromprait les bornes retournées par `getMinDelta`/`getMaxDelta` ; tout reste purement visuel jusqu'à `finishSnap()`.
- **Comment le voir à l'écran :** Maintenir une flèche fait glisser la voiture jusqu'au prochain obstacle ; relâcher la fait se caler sur la case exacte ; appuyer dans le mauvais sens provoque un bref tremblement latéral.

---

## 5.11 `cutscene/ExitCutscene.java` (T5.2)

- **Rôle :** Jouer la cinématique automatique de victoire : la voiture rouge sort par l'Est sur un `MotionPath`, la caméra la suit en poursuite, un fondu noir (`FadeFilter`) s'applique puis le rappel `onFinished` ouvre l'écran de résultat.
- **Pourquoi ce fichier existe :** Donner une récompense visuelle fluide dès que la voie est libre (règle R5) tout en gardant `GameState` propre et court.
- **Package / Couche :** `ma.estk.gridlock3d.cutscene`.
- **Concept(s) POO illustré(s) :** Encapsulation, délégation par `Runnable` (zéro couplage direct avec l'UI de résultat du Membre B).

### Imports, attributs et constructeur
```java
   1 | package ma.estk.gridlock3d.cutscene;
   2 | 
   3 | import com.jme3.animation.LoopMode;
   4 | import com.jme3.app.SimpleApplication;
   5 | import com.jme3.cinematic.MotionPath;
   6 | import com.jme3.cinematic.events.MotionEvent;
   7 | import com.jme3.math.FastMath;
   8 | import com.jme3.math.Vector3f;
   9 | import com.jme3.post.FilterPostProcessor;
  10 | import com.jme3.post.filters.FadeFilter;
  11 | import com.jme3.renderer.Camera;
  12 | import ma.estk.gridlock3d.scene.VehicleNode;
  13 | import ma.estk.gridlock3d.util.Constants;
```
```java
  23 |     private static final float EXIT_DRIVE_DURATION = 2.6f;
  24 |     private static final float FADE_DURATION = 0.8f;
  25 |     private static final float EXIT_DISTANCE_X = 24.0f;
  26 |     private final SimpleApplication app;
  27 |     private final VehicleNode targetCarNode;
  28 |     private final Runnable onFinished;
  29 |     private MotionEvent motionEvent;
  30 |     private FilterPostProcessor postProcessor;
  31 |     private FadeFilter fadeFilter;
  32 |     private float elapsed = 0f;
  33 |     private boolean fadeStarted = false;
  34 |     private boolean finished = false;
```
```java
  45 |     public ExitCutscene(SimpleApplication app, VehicleNode targetCarNode, Runnable onFinished) {
  46 |         this.app = app;
  47 |         this.targetCarNode = targetCarNode;
  48 |         this.onFinished = onFinished;
  49 |     }
```

### Démarrage, trajectoire, poursuite et fondu
```java
  54 |     public void start() {
  55 |         setupFadeFilter();
  56 |         MotionPath path = buildExitPath();
  57 |         this.motionEvent = new MotionEvent(targetCarNode, path, EXIT_DRIVE_DURATION, LoopMode.DontLoop);
  58 |         this.motionEvent.setDirectionType(MotionEvent.Direction.Path);
  59 |         targetCarNode.addControl(motionEvent);
  60 |         this.motionEvent.play();
  61 |     }
```
```java
  63 |     private MotionPath buildExitPath() {
  64 |         Vector3f startPos = targetCarNode.getLocalTranslation().clone();
  65 |         float exitZ = startPos.z;
  66 |         MotionPath path = new MotionPath();
  67 |         path.addWayPoint(startPos);
  68 |         path.addWayPoint(new Vector3f(Constants.BOARD_WORLD_SIZE / 2.0f + 4.0f, 0f, exitZ));
  69 |         path.addWayPoint(new Vector3f(startPos.x + EXIT_DISTANCE_X, 0f, exitZ));
  70 |         path.setCurveTension(0.2f);
  71 |         return path;
  72 |     }
```
```java
  74 |     private void setupFadeFilter() {
  75 |         this.postProcessor = new FilterPostProcessor(app.getAssetManager());
  76 |         this.postProcessor.setNumSamples(Constants.MSAA_SAMPLES);
  77 |         this.fadeFilter = new FadeFilter(FADE_DURATION);
  78 |         this.fadeFilter.setValue(1.0f);
  79 |         this.postProcessor.addFilter(fadeFilter);
  80 |         app.getViewPort().addProcessor(postProcessor);
  81 |     }
```
```java
  88 |     public void update(float tpf) {
  89 |         if (finished) {
  90 |             return;
  91 |         }
  92 |         elapsed += tpf;
  93 |         updateChaseCamera(tpf);
  94 | 
  95 |         if (!fadeStarted && elapsed >= EXIT_DRIVE_DURATION - FADE_DURATION) {
  96 |             fadeStarted = true;
  97 |             fadeFilter.fadeOut();
  98 |         }
  99 |         if (elapsed >= EXIT_DRIVE_DURATION + 0.1f) {
 100 |             finished = true;
 101 |             if (onFinished != null) {
 102 |                 onFinished.run();
 103 |             }
 104 |         }
 105 |     }
```
```java
 107 |     private void updateChaseCamera(float tpf) {
 108 |         Camera cam = app.getCamera();
 109 |         Vector3f carPos = targetCarNode.getLocalTranslation();
 110 |         Vector3f desiredCamPos = new Vector3f(carPos.x - 8.5f, Constants.CAM_MIN_HEIGHT + 2.5f, carPos.z + 5.5f);
 111 |         float alpha = FastMath.clamp(tpf * 4.5f, 0f, 1f);
 112 |         cam.setLocation(cam.getLocation().interpolateLocal(desiredCamPos, alpha));
 113 |         cam.lookAt(carPos.add(2.0f, 0.5f, 0f), Vector3f.UNIT_Y);
 114 |     }
```
```java
 119 |     public void cleanup() {
 120 |         if (motionEvent != null && targetCarNode != null) {
 121 |             motionEvent.stop();
 122 |             targetCarNode.removeControl(motionEvent);
 123 |             motionEvent = null;
 124 |         }
 125 |         if (postProcessor != null) {
 126 |             app.getViewPort().removeProcessor(postProcessor);
 127 |             postProcessor.cleanup();
 128 |             postProcessor = null;
 129 |         }
 130 |     }
```
- **`MotionPath` + `MotionEvent` :** crée un trajet fluide en 3 points vers `+X` avec orientation automatique sur la tangente (`Direction.Path`).
- **`FadeFilter` + `FilterPostProcessor` :** assombrit progressivement l'écran sur les dernières `0.8 s`.
- **`cleanup()` :** retire impérativement le `FilterPostProcessor` du `ViewPort` pour ne laisser aucun filtre actif sur le stage suivant.

- **Piège classique :** Oublier `app.getViewPort().removeProcessor(postProcessor)` laisserait un écran noir permanent quand le joueur lance le niveau suivant !
- **Comment le voir à l'écran :** Dès que la voiture cible a la voie libre jusqu'au bord Est, elle accélère hors du parking suivie par la caméra puis l'écran s'assombrit en fondu.

> **À retenir**  
> Les classes de `control/` et `cutscene/` assurent une jouabilité complète : sélection par rayon, clavier adaptatif selon l'angle caméra, conduite bornée par `Board` et cinématique finale.


---

# 5. Étude détaillée fichier par fichier (Partie 3 : modèles glTF, thèmes & `GameState`)

> **Résumé du chapitre (3 lignes)**  
> Cette troisième partie présente les 11 classes de l'habillage 3D réaliste (P7), `GameState` et le lanceur autonome `WorldPreviewApp`.  
> Elle couvre `ModelCatalog`, `Sky`, `BasicLights`, `Quality`, `Theme`, `DecorScatter`, `GardenTheme`, `TownTheme`, `AmbientTraffic`, `Effects`, `GameState` et `WorldPreviewApp`.  
> Elle montre comment tous nos patrons POO s'assemblent sans fuite mémoire entre les niveaux.

---

## 5.12 `scene/ModelCatalog.java` (T7.1)

- **Rôle :** Charger les fichiers `.glb` de véhicules et décors une seule fois en mémoire (`Map<String, Spatial>`), les normaliser à la bonne taille via leur `BoundingBox`, ajouter les phares/feux émissifs et fournir un repli en boîte colorée si un asset manque.
- **Pourquoi ce fichier existe :** Éviter de relire 100 fois le même arbre ou la même maison depuis le disque et empêcher tout plantage en cas d'asset absent ou corrompu.
- **Package / Couche :** `ma.estk.gridlock3d.scene` (aucun import de `model/`).
- **Concept(s) POO illustré(s) :** Collections génériques (`Map<String, Spatial>`), gestion d'erreurs (`try/catch` + `Logger.warning`), encapsulation.

### Imports, attributs et constructeur
```java
   1 | package ma.estk.gridlock3d.scene;
   2 | 
   3 | import com.jme3.asset.AssetManager;
   4 | import com.jme3.bounding.BoundingBox;
   5 | import com.jme3.material.Material;
   6 | import com.jme3.math.ColorRGBA;
   7 | import com.jme3.math.Vector3f;
   8 | import com.jme3.scene.Geometry;
   9 | import com.jme3.scene.Node;
  10 | import com.jme3.scene.Spatial;
  11 | import com.jme3.scene.shape.Box;
  12 | import com.jme3.scene.shape.Sphere;
  13 | import java.util.HashMap;
  14 | import java.util.Map;
  15 | import java.util.logging.Level;
  16 | import java.util.logging.Logger;
  17 | import ma.estk.gridlock3d.util.Constants;
```
```java
  27 |     private static final Logger LOGGER = Logger.getLogger(ModelCatalog.class.getName());
  28 |     private final AssetManager assetManager;
  29 |     private final Map<String, Spatial> cache = new HashMap<>();
```
```java
  45 |     public ModelCatalog(AssetManager assetManager) {
  46 |         this.assetManager = assetManager;
  47 |     }
```

### Chargement mis en cache et normalisation par `BoundingBox`
```java
  56 |     public Spatial loadNormalizedByHeight(String assetPath, float targetHeight) {
  57 |         String key = assetPath + "#h" + targetHeight;
  58 |         Spatial prototype = cache.get(key);
  59 |         if (prototype == null) {
  60 |             prototype = tryLoadAndScaleByHeight(assetPath, targetHeight);
  61 |             cache.put(key, prototype);
  62 |         }
  63 |         return prototype.clone();
  64 |     }
```
```java
  73 |     public Spatial loadWithScale(String assetPath, float uniformScale) {
  74 |         String key = assetPath + "#s" + uniformScale;
  75 |         Spatial prototype = cache.get(key);
  76 |         if (prototype == null) {
  77 |             prototype = tryLoadRaw(assetPath, uniformScale);
  78 |             cache.put(key, prototype);
  79 |         }
  80 |         return prototype.clone();
  81 |     }
```
```java
  92 |     public Spatial loadVehicle(String vehicleId, int length, boolean target) {
  93 |         String file = pickVehicleFile(vehicleId, length, target);
  94 |         String key = Constants.MODEL_DIR + file + "#L" + length;
  95 |         Spatial prototype = cache.get(key);
  96 |         if (prototype == null) {
  97 |             prototype = buildVehiclePrototype(Constants.MODEL_DIR + file, length, target);
  98 |             cache.put(key, prototype);
  99 |         }
 100 |         return prototype.clone();
 101 |     }
```
```java
 103 |     private String pickVehicleFile(String vehicleId, int length, boolean target) {
 104 |         if (target) {
 105 |             return "car_red.glb";
 106 |         }
 107 |         int idx = Math.abs(vehicleId.hashCode());
 108 |         if (length >= 3) {
 109 |             return TRUCK_MODELS[idx % TRUCK_MODELS.length];
 110 |         }
 111 |         return CAR_MODELS[idx % CAR_MODELS.length];
 112 |     }
```
```java
 114 |     private Spatial buildVehiclePrototype(String path, int length, boolean target) {
 115 |         float targetWorldLen = (length * Constants.CELL - Constants.VEHICLE_MARGIN) * 0.90f;
 116 |         try {
 117 |             // POO : gestion d'erreurs — try/catch autour du chargement glTF
 118 |             Spatial model = assetManager.loadModel(path);
 119 |             model.updateGeometricState();
 120 |             BoundingBox box = (BoundingBox) model.getWorldBound();
 121 |             float dimZ = Math.max(0.01f, box.getZExtent() * 2.0f);
 122 |             float scale = targetWorldLen / dimZ;
 123 |             model.setLocalScale(scale);
 124 |             model.updateGeometricState();
 125 | 
 126 |             Node wrapper = new Node("CarProto_" + path);
 127 |             wrapper.attachChild(model);
 128 |             attachVehicleLights(wrapper, (BoundingBox) model.getWorldBound());
 129 |             return wrapper;
 130 |         } catch (Exception ex) {
 131 |             LOGGER.log(Level.WARNING, "Modèle véhicule introuvable ou invalide : " + path, ex);
 132 |             ColorRGBA color = target ? new ColorRGBA(0.88f, 0.14f, 0.14f, 1f) : ColorRGBA.Gray;
 133 |             return createFallbackBox(path + "_placeholder", Constants.CELL * 0.7f,
 134 |                     Constants.VEHICLE_HEIGHT, targetWorldLen, color);
 135 |         }
 136 |     }
```
- **`prototype.clone()` :** duplique très rapidement le modèle déjà préparé sans recharger les textures depuis le disque.
- **`BoundingBox` :** mesure l'encombrement réel du modèle `.glb` puis calcule le facteur d'échelle pour que la voiture mesure exactement `(longueur * CELL - marge) * 0.90`.

### Phares émissifs et gestion d'erreur sans plantage
```java
 138 |     private void attachVehicleLights(Node wrapper, BoundingBox bounds) {
 139 |         float xOff = bounds.getXExtent() * 0.68f;
 140 |         float yOff = Math.max(0.25f, bounds.getYExtent() * 0.65f);
 141 |         float zFront = bounds.getZExtent() * 0.96f;
 142 | 
 143 |         Node headlights = new Node("Headlights");
 144 |         headlights.attachChild(createLightSphere("HeadL", new Vector3f(-xOff, yOff, zFront), ColorRGBA.Yellow));
 145 |         headlights.attachChild(createLightSphere("HeadR", new Vector3f(xOff, yOff, zFront), ColorRGBA.Yellow));
 146 |         wrapper.attachChild(headlights);
 147 | 
 148 |         Node brakeLights = new Node("BrakeLights");
 149 |         brakeLights.attachChild(createLightSphere("BrakeL", new Vector3f(-xOff, yOff, -zFront), ColorRGBA.Red));
 150 |         brakeLights.attachChild(createLightSphere("BrakeR", new Vector3f(xOff, yOff, -zFront), ColorRGBA.Red));
 151 |         wrapper.attachChild(brakeLights);
 152 |     }
```
```java
 154 |     private Geometry createLightSphere(String name, Vector3f pos, ColorRGBA color) {
 155 |         Geometry bulb = new Geometry(name, new Sphere(8, 8, 0.09f));
 156 |         Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
 157 |         mat.setColor("Color", color);
 158 |         bulb.setMaterial(mat);
 159 |         bulb.setLocalTranslation(pos);
 160 |         return bulb;
 161 |     }
```
```java
 163 |     private Spatial tryLoadAndScaleByHeight(String assetPath, float targetHeight) {
 164 |         try {
 165 |             Spatial model = assetManager.loadModel(assetPath);
 166 |             model.updateGeometricState();
 167 |             BoundingBox box = (BoundingBox) model.getWorldBound();
 168 |             float currentHeight = Math.max(0.01f, box.getYExtent() * 2.0f);
 169 |             return centerAndGround(model, targetHeight / currentHeight);
 170 |         } catch (Exception ex) {
 171 |             LOGGER.log(Level.WARNING, "Modèle décor manquant : " + assetPath, ex);
 172 |             return createFallbackBox(assetPath + "_placeholder",
 173 |                     targetHeight * 0.5f, targetHeight, targetHeight * 0.5f, ColorRGBA.Brown);
 174 |         }
 175 |     }
```
```java
 177 |     private Spatial tryLoadRaw(String assetPath, float uniformScale) {
 178 |         try {
 179 |             Spatial model = assetManager.loadModel(assetPath);
 180 |             return centerAndGround(model, uniformScale);
 181 |         } catch (Exception ex) {
 182 |             LOGGER.log(Level.WARNING, "Modèle décor manquant : " + assetPath, ex);
 183 |             return createFallbackBox(assetPath + "_placeholder", 1.5f, 2.0f, 1.5f, ColorRGBA.DarkGray);
 184 |         }
 185 |     }
```
```java
 187 |     private Node centerAndGround(Spatial model, float uniformScale) {
 188 |         model.setLocalScale(uniformScale);
 189 |         model.updateGeometricState();
 190 |         BoundingBox box = (BoundingBox) model.getWorldBound();
 191 |         Vector3f center = box.getCenter();
 192 |         float minY = center.y - box.getYExtent();
 193 |         model.setLocalTranslation(-center.x, -minY, -center.z);
 194 |         Node wrapper = new Node(model.getName() + "_Centered");
 195 |         wrapper.attachChild(model);
 196 |         return wrapper;
 197 |     }
```
```java
 199 |     private Geometry createFallbackBox(String name, float sizeX, float sizeY, float sizeZ, ColorRGBA color) {
 200 |         Geometry box = new Geometry(name, new Box(sizeX / 2f, sizeY / 2f, sizeZ / 2f));
 201 |         Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
 202 |         mat.setColor("Color", color);
 203 |         box.setMaterial(mat);
 204 |         box.setLocalTranslation(0f, sizeY / 2f, 0f);
 205 |         return box;
 206 |     }
```
```java
 209 |     public void clear() {
 210 |         cache.clear();
 211 |     }
```
- **`centerAndGround` :** certains modèles `.glb` exportés depuis Blender ont un pivot décalé de plusieurs mètres ; cette méthode recentre chaque maillage en `(0, 0, 0)` avec sa base collée exactement à `minY = 0`.

- **Piège classique :** Retourner directement l'instance du cache au lieu de `.clone()` déplacerait le même objet unique d'une position à une autre !
- **Comment le voir à l'écran :** Les voitures rétro `.glb` remplies dans `assets/Models/cars/` remplacent les boîtes colorées, avec phares jaunes devant (`+Z`) et feux rouges derrière (`-Z`).

---

## 5.13 `scene/Sky.java` (Ajout C)

- **Rôle :** Charger le ciel HDRI équirectangulaire (`garden_day.hdr`, ou `town_afternoon.hdr` s'il existe) et colorer l'horizon pour fondre le sol lointain.
- **Pourquoi ce fichier existe :** Éviter un ciel uni plat ou une « boîte » de ciel visible quand on tourne à 360°.
- **Package / Couche :** `ma.estk.gridlock3d.scene`.

```java
   1 | package ma.estk.gridlock3d.scene;
   2 | 
   3 | import com.jme3.asset.AssetManager;
   4 | import com.jme3.math.ColorRGBA;
   5 | import com.jme3.renderer.ViewPort;
   6 | import com.jme3.scene.Node;
   7 | import com.jme3.scene.Spatial;
   8 | import com.jme3.texture.Texture;
   9 | import com.jme3.util.SkyFactory;
  10 | import java.util.logging.Level;
  11 | import java.util.logging.Logger;
  12 | import ma.estk.gridlock3d.util.Constants;
```
```java
  21 |     private static final Logger LOGGER = Logger.getLogger(Sky.class.getName());
  22 |     private Spatial skySpatial;
```
```java
  34 |     public void attach(Node stageNode, AssetManager assetManager, ViewPort viewPort,
  35 |                        boolean townWorld, ColorRGBA horizonColor) {
  36 |         cleanup(stageNode);
  37 |         viewPort.setBackgroundColor(horizonColor);
  38 | 
  39 |         String hdrPath = resolveHdrPath(assetManager, townWorld);
  40 |         try {
  41 |             Texture envTex = assetManager.loadTexture(hdrPath);
  42 |             this.skySpatial = SkyFactory.createSky(assetManager, envTex, SkyFactory.EnvMapType.EquirectMap);
  43 |             stageNode.attachChild(skySpatial);
  44 |         } catch (Exception ex) {
  45 |             LOGGER.log(Level.WARNING, "Impossible de charger le ciel HDRI : " + hdrPath, ex);
  46 |         }
  47 |     }
```
```java
  49 |     private String resolveHdrPath(AssetManager assetManager, boolean townWorld) {
  50 |         if (!townWorld) {
  51 |             return Constants.SKY_GARDEN_HDR;
  52 |         }
  53 |         if (assetManager.locateAsset(new com.jme3.asset.AssetKey<>(Constants.SKY_TOWN_HDR)) != null) {
  54 |             return Constants.SKY_TOWN_HDR;
  55 |         }
  56 |         // TODO(asset) : ajouter assets/Textures/sky/town_afternoon.hdr (cf. docs/ASSETS_MANQUANTS.md)
  57 |         return Constants.SKY_GARDEN_HDR;
  58 |     }
```
```java
  65 |     public void cleanup(Node stageNode) {
  66 |         if (skySpatial != null && stageNode != null) {
  67 |             stageNode.detachChild(skySpatial);
  68 |             skySpatial = null;
  69 |         }
  70 |     }
```
- **`SkyFactory.EnvMapType.EquirectMap` :** projette la texture panoramique 2:1 sur toute la sphère céleste.
- **`TODO(asset)` :** si `town_afternoon.hdr` n'est pas encore dans `assets/Textures/sky/`, `resolveHdrPath` retombe proprement sur `garden_day.hdr`.

---

## 5.14 `scene/BasicLights.java` (Ajout C)

- **Rôle :** Fournir un soleil directionnel et une lumière ambiante provisoires afin que les scènes restent éclairées avant la passe finale `Lighting`/`PostFx` du Membre B.
- **Package / Couche :** `ma.estk.gridlock3d.scene`.

```java
   1 | package ma.estk.gridlock3d.scene;
   2 | 
   3 | import com.jme3.light.AmbientLight;
   4 | import com.jme3.light.DirectionalLight;
   5 | import com.jme3.math.ColorRGBA;
   6 | import com.jme3.math.Vector3f;
   7 | import com.jme3.scene.Node;
```
```java
  18 |     private DirectionalLight sunLight;
  19 |     private AmbientLight ambientLight;
```
```java
  27 |     public void attach(Node stageNode, ColorRGBA sunColor) {
  28 |         cleanup(stageNode);
  29 |         this.sunLight = new DirectionalLight();
  30 |         this.sunLight.setDirection(new Vector3f(-0.45f, -0.75f, -0.45f).normalizeLocal());
  31 |         this.sunLight.setColor(sunColor);
  32 | 
  33 |         this.ambientLight = new AmbientLight();
  34 |         this.ambientLight.setColor(new ColorRGBA(0.45f, 0.45f, 0.48f, 1.0f));
  35 | 
  36 |         stageNode.addLight(sunLight);
  37 |         stageNode.addLight(ambientLight);
  38 |     }
```
```java
  45 |     public void cleanup(Node stageNode) {
  46 |         if (stageNode == null) {
  47 |             return;
  48 |         }
  49 |         if (sunLight != null) {
  50 |             stageNode.removeLight(sunLight);
  51 |             sunLight = null;
  52 |         }
  53 |         if (ambientLight != null) {
  54 |             stageNode.removeLight(ambientLight);
  55 |             ambientLight = null;
  56 |         }
  57 |     }
```
- **`cleanup(stageNode)` :** retire explicitement `sunLight` et `ambientLight` pour éviter que les lumières ne s'empilent d'un stage à l'autre.

---

## 5.15 `scene/Quality.java` et `scene/Theme.java` (T7.2)

- **`Quality` :** énumération avec multiplicateur de densité (`LOW = 0.4f`, `MEDIUM = 0.7f`, `HIGH = 1.0f`) utilisée par `DecorScatter` et `Effects`.
- **`Theme` :** interface commune implémentée par `GardenTheme` et `TownTheme`.

```java
   1 | package ma.estk.gridlock3d.scene;
```
```java
  11 |     LOW("BAS", 0.4f),
  12 |     MEDIUM("MOYEN", 0.7f),
  13 |     HIGH("HAUT", 1.0f);
  14 |     private final String label;
  15 |     private final float densityMultiplier;
```
```java
  18 |     Quality(String label, float densityMultiplier) {
  19 |         this.label = label;
  20 |         this.densityMultiplier = densityMultiplier;
  21 |     }
```
```java
  24 |     public String getLabel() {
  25 |         return label;
  26 |     }
```
```java
  29 |     public float getDensityMultiplier() {
  30 |         return densityMultiplier;
  31 |     }
```

```java
   1 | package ma.estk.gridlock3d.scene;
   2 | 
   3 | import com.jme3.asset.AssetManager;
   4 | import com.jme3.math.ColorRGBA;
   5 | import com.jme3.renderer.ViewPort;
   6 | import com.jme3.scene.Node;
```
```java
  26 |     void apply(Node stageNode, AssetManager assetManager, ViewPort viewPort, long seed, Quality quality);
  27 |     ColorRGBA sunColor();
  28 |     ColorRGBA horizonColor();
  29 |     boolean isTown();
  30 |     void cleanup(Node stageNode);
```

---

## 5.16 `scene/DecorScatter.java` (T7.2)

- **Rôle :** Disposer de manière déterministe (`Random(seed)`) des centaines d'éléments décoratifs en anneaux concentriques autour du parking, sans aucun chevauchement ni intrusion dans le parking ou sa sortie, puis les fusionner via `BatchNode`.
- **Pourquoi ce fichier existe :** Éviter les grilles répétitives artificielles et préserver ≥ 30 FPS grâce au *batching* GPU.
- **Package / Couche :** `ma.estk.gridlock3d.scene` (zéro import de `model/`).
- **Concept(s) POO illustré(s) :** Collections (`List<Vector2f>`, `List<Spatial>`), encapsulation, algorithme de dispersion avec graine stable.

```java
   1 | package ma.estk.gridlock3d.scene;
   2 | 
   3 | import com.jme3.math.FastMath;
   4 | import com.jme3.math.Vector2f;
   5 | import com.jme3.math.Vector3f;
   6 | import com.jme3.scene.BatchNode;
   7 | import com.jme3.scene.Node;
   8 | import com.jme3.scene.Spatial;
   9 | import java.util.ArrayList;
  10 | import java.util.List;
  11 | import java.util.Random;
  12 | import ma.estk.gridlock3d.util.Constants;
```
```java
  22 |     private static final float PARKING_SAFE_HALF = (Constants.BOARD_WORLD_SIZE / 2.0f) + 2.2f;
  23 |     private static final float EXIT_CORRIDOR_HALF_Z = Constants.CELL * 1.9f;
  24 |     private static final int MAX_ATTEMPTS_PER_OBJECT = 18;
  25 |     private final Random random;
  26 |     private final BatchNode batchNode;
  27 |     private final List<Vector2f> placedPositions = new ArrayList<>();
  28 |     private final List<Spatial> placedObjects = new ArrayList<>();
  29 |     private final float exitCenterZ;
```
```java
  38 |     public DecorScatter(long seed) {
  39 |         this.random = new Random(seed * 9973L + 31L);
  40 |         this.batchNode = new BatchNode("DecorBatchNode");
  41 |         this.exitCenterZ = BoardNode.cellCenter(Constants.EXIT_ROW, Constants.BOARD_SIZE - 1).z;
  42 |     }
```
```java
  58 |     public void scatterRing(ModelCatalog catalog, String[] assetPaths,
  59 |                             float targetHeight, float uniformScale,
  60 |                             float minRadius, float maxRadius,
  61 |                             int baseCount, float minSpacing, Quality quality) {
  62 |         int count = Math.max(1, Math.round(baseCount * quality.getDensityMultiplier()));
  63 |         for (int i = 0; i < count; i++) {
  64 |             Vector2f pos = pickValidPosition(minRadius, maxRadius, minSpacing);
  65 |             if (pos == null) {
  66 |                 continue;
  67 |             }
  68 |             String path = assetPaths[random.nextInt(assetPaths.length)];
  69 |             Spatial item = (targetHeight > 0f)
  70 |                     ? catalog.loadNormalizedByHeight(path, targetHeight)
  71 |                     : catalog.loadWithScale(path, uniformScale);
  72 | 
  73 |             float scaleJitter = 0.85f + random.nextFloat() * 0.30f;
  74 |             item.scale(scaleJitter);
  75 |             item.rotate(0f, random.nextFloat() * FastMath.TWO_PI, 0f);
  76 |             item.setLocalTranslation(pos.x, 0f, pos.y);
  77 |             attachStatic(item);
  78 |             placedPositions.add(pos);
  79 |         }
  80 |     }
```
```java
  88 |     public void placeExact(Spatial spatial, Vector3f pos) {
  89 |         spatial.setLocalTranslation(pos);
  90 |         attachStatic(spatial);
  91 |         placedPositions.add(new Vector2f(pos.x, pos.z));
  92 |     }
```
```java
  94 |     private void attachStatic(Spatial spatial) {
  95 |         batchNode.attachChild(spatial);
  96 |         placedObjects.add(spatial);
  97 |     }
```
```java
  99 |     private Vector2f pickValidPosition(float minRadius, float maxRadius, float minSpacing) {
 100 |         for (int attempt = 0; attempt < MAX_ATTEMPTS_PER_OBJECT; attempt++) {
 101 |             float angle = random.nextFloat() * FastMath.TWO_PI;
 102 |             float r = FastMath.sqrt(random.nextFloat() * (maxRadius * maxRadius - minRadius * minRadius)
 103 |                     + minRadius * minRadius);
 104 |             float x = r * FastMath.cos(angle);
 105 |             float z = r * FastMath.sin(angle);
 106 |             if (!isForbiddenZone(x, z) && !isTooClose(x, z, minSpacing)) {
 107 |                 return new Vector2f(x, z);
 108 |             }
 109 |         }
 110 |         return null;
 111 |     }
```
```java
 113 |     private boolean isForbiddenZone(float x, float z) {
 114 |         if (Math.abs(x) < PARKING_SAFE_HALF && Math.abs(z) < PARKING_SAFE_HALF) {
 115 |             return true;
 116 |         }
 117 |         return x >= PARKING_SAFE_HALF - 1.0f && Math.abs(z - exitCenterZ) < EXIT_CORRIDOR_HALF_Z;
 118 |     }
```
```java
 120 |     private boolean isTooClose(float x, float z, float minSpacing) {
 121 |         float minSq = minSpacing * minSpacing;
 122 |         for (Vector2f other : placedPositions) {
 123 |             float dx = x - other.x;
 124 |             float dz = z - other.y;
 125 |             if (dx * dx + dz * dz < minSq) {
 126 |                 return true;
 127 |             }
 128 |         }
 129 |         return false;
 130 |     }
```
```java
 137 |     public void finalizeBatch(Node parent) {
 138 |         batchNode.batch();
 139 |         parent.attachChild(batchNode);
 140 |     }
```
```java
 143 |     public int getPlacedCount() {
 144 |         return placedObjects.size();
 145 |     }
```
```java
 148 |     public Random getRandom() {
 149 |         return random;
 150 |     }
```
- **`FastMath.sqrt(random.nextFloat() * (R² - r²) + r²)` :** répartit uniformément les objets en surface sur l'anneau (évite qu'ils ne s'entassent près du centre).
- **`isForbiddenZone` :** exclut le carré du parking (`16.4×16.4`) plus tout le couloir de sortie à l'Est sur `EXIT_ROW`.
- **`batchNode.batch()` :** combine les géométries par matériau en un minimum de lots OpenGL.

---

## 5.17 `scene/GardenTheme.java` (T7.2)

- **Rôle :** Construire le décor structuré « Jardin verdoyant » (niveaux 1–10) : sol paysager `340×340`, parvis et allées en pavés PBR (`paving_*`), double rangée de fleurs et haies autour du parking, 8 bancs symétriques, 4 parterres gazonnés encadrés d'arbres et ceinture forestière continue jusqu'à 122 m sans aucune zone vide.
- **Concept(s) POO illustré(s) :** Polymorphisme (`implements Theme`), composition (`ModelCatalog`, `DecorScatter`).

```java
   1 | package ma.estk.gridlock3d.scene;
   2 | 
   3 | import com.jme3.asset.AssetManager;
   4 | import com.jme3.material.Material;
   5 | import com.jme3.math.ColorRGBA;
   6 | import com.jme3.math.FastMath;
   7 | import com.jme3.math.Quaternion;
   8 | import com.jme3.math.Vector2f;
   9 | import com.jme3.math.Vector3f;
  10 | import com.jme3.renderer.ViewPort;
  11 | import com.jme3.scene.Geometry;
  12 | import com.jme3.scene.Node;
  13 | import com.jme3.scene.Spatial;
  14 | import com.jme3.scene.shape.Box;
  15 | import com.jme3.scene.shape.Quad;
  16 | import ma.estk.gridlock3d.util.Constants;
```
```java
  27 |     private static final float GROUND_SIZE = 340f;
  28 |     private static final ColorRGBA GRASS_TINT = new ColorRGBA(0.24f, 0.43f, 0.19f, 1.0f);
  29 |     private static final ColorRGBA LAWN_PARTERRE_TINT = new ColorRGBA(0.28f, 0.49f, 0.22f, 1.0f);
  30 |     private static final ColorRGBA GARDEN_PAVING_TINT = new ColorRGBA(0.95f, 0.91f, 0.84f, 1.0f);
  31 |     private static final ColorRGBA CURB_STONE_COLOR = new ColorRGBA(0.76f, 0.72f, 0.65f, 1.0f);
  32 |     private static final ColorRGBA HORIZON_COLOR = new ColorRGBA(0.68f, 0.78f, 0.72f, 1.0f);
  33 |     private static final ColorRGBA SUN_COLOR = new ColorRGBA(1.0f, 0.91f, 0.74f, 1.0f);
  34 |     private final ModelCatalog catalog;
  35 |     private Node themeNode;
```
```java
  59 |     public GardenTheme(ModelCatalog catalog) {
  60 |         this.catalog = catalog;
  61 |     }
```
```java
  63 |     @Override
  64 |     public void apply(Node stageNode, AssetManager assetManager, ViewPort viewPort,
  65 |                       long seed, Quality quality) {
  66 |         cleanup(stageNode);
  67 |         this.themeNode = new Node("GardenThemeRoot");
  68 |         viewPort.setBackgroundColor(HORIZON_COLOR);
  69 | 
  70 |         float exitZ = BoardNode.cellCenter(Constants.EXIT_ROW, Constants.BOARD_SIZE - 1).z;
  71 |         buildMeadowGround(assetManager);
  72 |         buildStructuredPavingAndWalkways(assetManager, exitZ);
  73 | 
  74 |         DecorScatter scatter = new DecorScatter(seed);
  75 |         populateParkingBorderFlowerbeds(scatter, exitZ);
  76 |         populatePromenadeBenchesAndCorners(scatter, exitZ);
  77 |         populateTreeAvenues(scatter, exitZ, quality);
  78 |         populateBotanicalQuadrants(scatter, quality);
  79 |         populateOuterForestRings(scatter, quality);
  80 |         scatter.finalizeBatch(themeNode);
  81 | 
  82 |         stageNode.attachChild(themeNode);
  83 |     }
```
```java
  85 |     private void buildMeadowGround(AssetManager assetManager) {
  86 |         Quad quad = new Quad(GROUND_SIZE, GROUND_SIZE);
  87 |         quad.scaleTextureCoordinates(new Vector2f(60f, 60f));
  88 |         Geometry ground = new Geometry("GardenMeadowGround", quad);
  89 |         ground.setMaterial(createLitColor(assetManager, GRASS_TINT));
  90 |         ground.setLocalRotation(new Quaternion().fromAngleAxis(-FastMath.HALF_PI, Vector3f.UNIT_X));
  91 |         ground.setLocalTranslation(-GROUND_SIZE / 2f, -0.05f, GROUND_SIZE / 2f);
  92 |         themeNode.attachChild(ground);
  93 | 
  94 |         // 4 grands parterres gazonnés surélevés encadrant la promenade
  95 |         float[][] quadCenters = {{-24f, -24f}, {24f, -24f}, {-24f, 24f}, {24f, 24f}};
  96 |         for (int i = 0; i < quadCenters.length; i++) {
  97 |             Quad lawn = new Quad(18f, 18f);
  98 |             Geometry lawnGeom = new Geometry("GardenLawnParterre_" + i, lawn);
  99 |             lawnGeom.setMaterial(createLitColor(assetManager, LAWN_PARTERRE_TINT));
 100 |             lawnGeom.setLocalRotation(new Quaternion().fromAngleAxis(-FastMath.HALF_PI, Vector3f.UNIT_X));
 101 |             lawnGeom.setLocalTranslation(quadCenters[i][0] - 9f, -0.025f, quadCenters[i][1] + 9f);
 102 |             themeNode.attachChild(lawnGeom);
 103 |         }
 104 |     }
```
```java
 106 |     private void buildStructuredPavingAndWalkways(AssetManager assetManager, float exitZ) {
 107 |         // Parvis central en pavés PBR autour du plateau 6x6
 108 |         addPavingSlab(assetManager, "GardenCentralPlaza", 19.6f, 19.6f, 0f, 0f, -0.008f);
 109 | 
 110 |         // Anneau de promenade en pavés à ±12.5m
 111 |         addPavingSlab(assetManager, "WalkLoopN", 27.8f, 2.8f, 0f, -12.5f, -0.004f);
 112 |         addPavingSlab(assetManager, "WalkLoopS", 27.8f, 2.8f, 0f, 12.5f, -0.004f);
 113 |         addPavingSlab(assetManager, "WalkLoopW", 2.8f, 22.2f, -12.5f, 0f, -0.004f);
 114 |         addPavingSlab(assetManager, "WalkLoopE", 2.8f, 22.2f, 12.5f, 0f, -0.004f);
 115 | 
 116 |         // Grand anneau extérieur du parc à ±36m
 117 |         addPavingSlab(assetManager, "OuterWalkN", 74.6f, 2.6f, 0f, -36f, -0.006f);
 118 |         addPavingSlab(assetManager, "OuterWalkS", 74.6f, 2.6f, 0f, 36f, -0.006f);
 119 |         addPavingSlab(assetManager, "OuterWalkW", 2.6f, 69.4f, -36f, 0f, -0.006f);
 120 |         addPavingSlab(assetManager, "OuterWalkE", 2.6f, 69.4f, 36f, 0f, -0.006f);
 121 | 
 122 |         // 4 avenues cardinales en pavés (dont l'allée de sortie Est en face de la ligne 2)
 123 |         addPavingSlab(assetManager, "ExitDrivewayPaving", 78f, 3.4f, 45.3f, exitZ, 0.001f);
 124 |         addPavingSlab(assetManager, "WestAvenuePaving", 56f, 2.8f, -41.9f, 0f, -0.003f);
 125 |         addPavingSlab(assetManager, "NorthAvenuePaving", 2.8f, 56f, 0f, -41.9f, -0.003f);
 126 |         addPavingSlab(assetManager, "SouthAvenuePaving", 2.8f, 56f, 0f, 41.9f, -0.003f);
 127 | 
 128 |         // Bordures en pierre longeant l'allée de sortie Est
 129 |         Material curbMat = createLitColor(assetManager, CURB_STONE_COLOR);
 130 |         for (int side = -1; side <= 1; side += 2) {
 131 |             Geometry curb = new Geometry("ExitCurb_" + side, new Box(39f, 0.07f, 0.14f));
 132 |             curb.setMaterial(curbMat);
 133 |             curb.setLocalTranslation(45.3f, 0.07f, exitZ + side * 1.82f);
 134 |             themeNode.attachChild(curb);
 135 |         }
 136 |     }
```
```java
 138 |     private void addPavingSlab(AssetManager assetManager, String name,
 139 |                                float widthX, float lengthZ, float centerX, float centerZ, float yPos) {
 140 |         Geometry slab = BoardNode.createTiledPavingSurface(
 141 |                 assetManager, name, widthX, lengthZ, 2.5f, GARDEN_PAVING_TINT, yPos);
 142 |         slab.setLocalTranslation(centerX - widthX / 2f, yPos, centerZ + lengthZ / 2f);
 143 |         themeNode.attachChild(slab);
 144 |     }
```
```java
 146 |     private void populateParkingBorderFlowerbeds(DecorScatter scatter, float exitZ) {
 147 |         int idx = 0;
 148 |         // Rangées ordonnées de fleurs le long des bordures Nord et Sud du parking
 149 |         for (float x = -7.2f; x <= 7.2f; x += 1.2f) {
 150 |             placeScaled(scatter, FLOWERS[idx % FLOWERS.length], 0.55f, x, -7.2f, 0f);
 151 |             placeScaled(scatter, FLOWERS[(idx + 1) % FLOWERS.length], 0.55f, x, 7.2f, 0f);
 152 |             if (Math.abs(x) <= 6.2f) {
 153 |                 placeScaled(scatter, SHRUBS[idx % 2], 0.85f, x, -8.4f, (idx % 4) * FastMath.HALF_PI);
 154 |                 placeScaled(scatter, SHRUBS[(idx + 1) % 2], 0.85f, x, 8.4f, (idx % 4) * FastMath.HALF_PI);
 155 |             }
 156 |             idx++;
 157 |         }
 158 |         // Bordure Ouest + segments Est hors sortie
 159 |         for (float z = -6.0f; z <= 6.0f; z += 1.2f) {
 160 |             placeScaled(scatter, FLOWERS[idx % FLOWERS.length], 0.55f, -7.2f, z, 0f);
 161 |             if (Math.abs(z) <= 5.2f) {
 162 |                 placeScaled(scatter, SHRUBS[idx % 2], 0.85f, -8.4f, z, 0f);
 163 |             }
 164 |             if (Math.abs(z - exitZ) > 2.2f) {
 165 |                 placeScaled(scatter, FLOWERS[(idx + 2) % FLOWERS.length], 0.55f, 7.2f, z, 0f);
 166 |                 placeScaled(scatter, SHRUBS[idx % 2], 0.85f, 8.4f, z, 0f);
 167 |             }
 168 |             idx++;
 169 |         }
 170 |     }
```
```java
 172 |     private void populatePromenadeBenchesAndCorners(DecorScatter scatter, float exitZ) {
 173 |         // 8 bancs placés symétriquement sur le parvis, tournés vers l'allée/plateau
 174 |         placeBench(scatter, -4.0f, -10.5f, 0f);
 175 |         placeBench(scatter, 4.0f, -10.5f, 0f);
 176 |         placeBench(scatter, -4.0f, 10.5f, FastMath.PI);
 177 |         placeBench(scatter, 4.0f, 10.5f, FastMath.PI);
 178 |         placeBench(scatter, -10.5f, -4.0f, FastMath.HALF_PI);
 179 |         placeBench(scatter, -10.5f, 4.0f, FastMath.HALF_PI);
 180 |         placeBench(scatter, 10.5f, -5.5f, -FastMath.HALF_PI);
 181 |         placeBench(scatter, 10.5f, 4.5f, -FastMath.HALF_PI);
 182 | 
 183 |         // 4 rocailles décoratives aux angles du parvis et de la promenade
 184 |         float[][] corners = {{-9.2f, -9.2f}, {9.2f, -9.2f}, {-9.2f, 9.2f}, {9.2f, 9.2f}};
 185 |         for (int i = 0; i < corners.length; i++) {
 186 |             float cx = corners[i][0];
 187 |             float cz = corners[i][1];
 188 |             placeScaled(scatter, ROCKS[i % ROCKS.length], 1.15f, cx, cz, i * 0.9f);
 189 |             placeScaled(scatter, Constants.NATURE_DIR + "bush_1.glb", 1.55f,
 190 |                     cx + Math.signum(cx) * 1.1f, cz + Math.signum(cz) * 1.1f, 0f);
 191 |         }
 192 | 
 193 |         // Haies d'honneur le long des côtés extérieurs de la promenade (hors couloirs d'avenues)
 194 |         for (float d = 4.2f; d <= 10.2f; d += 2.0f) {
 195 |             for (int sx = -1; sx <= 1; sx += 2) {
 196 |                 for (int sz = -1; sz <= 1; sz += 2) {
 197 |                     placeScaled(scatter, Constants.NATURE_DIR + "bush_1.glb", 1.15f,
 198 |                             sx * d, sz * 14.3f, 0f);
 199 |                     if (sx < 0 || Math.abs(sz * d - exitZ) > 2.6f) {
 200 |                         placeScaled(scatter, Constants.NATURE_DIR + "bush_2.glb", 0.75f,
 201 |                                 sx * 14.3f, sz * d, 0f);
 202 |                     }
 203 |                 }
 204 |             }
 205 |         }
 206 |     }
```
```java
 208 |     private void populateTreeAvenues(DecorScatter scatter, float exitZ, Quality quality) {
 209 |         int step = (quality == Quality.LOW) ? 10 : 6;
 210 |         // Double rangée d'arbres longeant l'avenue de sortie Est
 211 |         for (int x = 16; x <= 72; x += step) {
 212 |             String tree = ((x / step) % 2 == 0)
 213 |                     ? Constants.NATURE_DIR + "tree_oak_2.glb"
 214 |                     : Constants.NATURE_DIR + "tree_pine_1.glb";
 215 |             float h = ((x / step) % 2 == 0) ? 5.6f : 7.8f;
 216 |             placeScaled(scatter, tree, h, x, exitZ - 3.6f, x * 0.3f);
 217 |             placeScaled(scatter, tree, h, x, exitZ + 3.6f, -x * 0.3f);
 218 |             placeScaled(scatter, FLOWERS[x % FLOWERS.length], 0.55f, x + 2.5f, exitZ - 2.3f, 0f);
 219 |             placeScaled(scatter, FLOWERS[(x + 1) % FLOWERS.length], 0.55f, x + 2.5f, exitZ + 2.3f, 0f);
 220 |         }
 221 | 
 222 |         // Rangées d'arbres bordant les avenues Ouest, Nord et Sud
 223 |         for (int d = 17; d <= 65; d += step) {
 224 |             String tree = ((d / step) % 2 == 0)
 225 |                     ? Constants.NATURE_DIR + "tree_oak_2.glb"
 226 |                     : Constants.NATURE_DIR + "tree_pine_1.glb";
 227 |             float h = ((d / step) % 2 == 0) ? 5.4f : 7.5f;
 228 |             placeScaled(scatter, tree, h, -d, -3.2f, d * 0.2f);
 229 |             placeScaled(scatter, tree, h, -d, 3.2f, -d * 0.2f);
 230 |             placeScaled(scatter, tree, h, -3.2f, -d, d * 0.4f);
 231 |             placeScaled(scatter, tree, h, 3.2f, -d, -d * 0.4f);
 232 |             placeScaled(scatter, tree, h, -3.2f, d, d * 0.6f);
 233 |             placeScaled(scatter, tree, h, 3.2f, d, -d * 0.6f);
 234 |         }
 235 |     }
```
```java
 237 |     private void populateBotanicalQuadrants(DecorScatter scatter, Quality quality) {
 238 |         // 4 grands chênes emblématiques (tree_oak_1 limité à 4 pour garder >= 45 FPS) au centre des 4 jardins
 239 |         float[][] heroCenters = {{-24f, -24f}, {24f, -24f}, {-24f, 24f}, {24f, 24f}};
 240 |         for (int q = 0; q < heroCenters.length; q++) {
 241 |             float cx = heroCenters[q][0];
 242 |             float cz = heroCenters[q][1];
 243 |             placeScaled(scatter, Constants.NATURE_DIR + "tree_oak_1.glb", 9.6f, cx, cz, q * 1.1f);
 244 | 
 245 |             // Cercle géométrique de rochers, fleurs et bancs autour de chaque grand chêne
 246 |             for (int k = 0; k < 8; k++) {
 247 |                 float angle = k * FastMath.QUARTER_PI;
 248 |                 placeScaled(scatter, FLOWERS[k % FLOWERS.length], 0.62f,
 249 |                         cx + 3.2f * FastMath.cos(angle), cz + 3.2f * FastMath.sin(angle), angle);
 250 |                 if (k % 2 == 0) {
 251 |                     placeScaled(scatter, ROCKS[k % ROCKS.length], 0.9f,
 252 |                             cx + 4.4f * FastMath.cos(angle + 0.2f), cz + 4.4f * FastMath.sin(angle + 0.2f), angle);
 253 |                 }
 254 |             }
 255 | 
 256 |             // Parterres géométriques de touffes d'herbe, buissons et arbres d'ornement dans tout le quadrant
 257 |             float gridStep = (quality == Quality.LOW) ? 6.0f : 4.2f;
 258 |             for (float dx = -8.5f; dx <= 8.5f; dx += gridStep) {
 259 |                 for (float dz = -8.5f; dz <= 8.5f; dz += gridStep) {
 260 |                     if (Math.abs(dx) < 3.6f && Math.abs(dz) < 3.6f) {
 261 |                         continue;
 262 |                     }
 263 |                     float px = cx + dx;
 264 |                     float pz = cz + dz;
 265 |                     if (Math.abs(dx) >= 7.0f && Math.abs(dz) >= 7.0f) {
 266 |                         String cornerTree = ((Math.round(px + pz)) % 2 == 0)
 267 |                                 ? Constants.NATURE_DIR + "tree_pine_1.glb"
 268 |                                 : Constants.NATURE_DIR + "tree_oak_2.glb";
 269 |                         placeScaled(scatter, cornerTree, 6.8f, px, pz, (px + pz) * 0.1f);
 270 |                     } else if (((int) Math.abs(Math.round(dx + dz))) % 2 == 0) {
 271 |                         placeScaled(scatter, SHRUBS[((int) Math.abs(Math.round(dx))) % SHRUBS.length],
 272 |                                 0.95f, px, pz, dx * 0.5f);
 273 |                     } else {
 274 |                         placeScaled(scatter, Constants.NATURE_DIR + "grass_tuft.glb",
 275 |                                 0.55f, px, pz, dz * 0.4f);
 276 |                     }
 277 |                 }
 278 |             }
 279 |         }
 280 |     }
```
```java
 282 |     private void populateOuterForestRings(DecorScatter scatter, Quality quality) {
 283 |         // Anneaux forestiers structurés jusqu'à 126m pour ne laisser aucune zone vide vers le ciel
 284 |         float[] radii = {43f, 52f, 62f, 74f, 88f, 104f, 122f};
 285 |         float exitZ = BoardNode.cellCenter(Constants.EXIT_ROW, Constants.BOARD_SIZE - 1).z;
 286 | 
 287 |         for (int rIdx = 0; rIdx < radii.length; rIdx++) {
 288 |             float radius = radii[rIdx];
 289 |             int segments = Math.round((24 + rIdx * 10) * Math.max(0.55f, quality.getDensityMultiplier()));
 290 |             float treeHeight = 8.2f + rIdx * 0.85f;
 291 |             for (int i = 0; i < segments; i++) {
 292 |                 float angle = (FastMath.TWO_PI * i) / segments + (rIdx % 2) * (FastMath.PI / segments);
 293 |                 float x = radius * FastMath.cos(angle);
 294 |                 float z = radius * FastMath.sin(angle);
 295 |                 // Ne jamais bloquer les 4 avenues cardinales
 296 |                 if (Math.abs(x) < 4.5f || (x > 0 && Math.abs(z - exitZ) < 4.8f) || (x < 0 && Math.abs(z) < 4.5f)) {
 297 |                     continue;
 298 |                 }
 299 |                 String path = ((i + rIdx) % 2 == 0)
 300 |                         ? Constants.NATURE_DIR + "tree_pine_1.glb"
 301 |                         : Constants.NATURE_DIR + "tree_oak_2.glb";
 302 |                 placeScaled(scatter, path, treeHeight, x, z, angle);
 303 | 
 304 |                 if (rIdx < 3 && i % 2 == 0) {
 305 |                     placeScaled(scatter, Constants.NATURE_DIR + "bush_1.glb", 1.8f,
 306 |                             (radius - 2.6f) * FastMath.cos(angle), (radius - 2.6f) * FastMath.sin(angle), angle);
 307 |                 }
 308 |             }
 309 |         }
 310 |     }
```
```java
 312 |     private void placeBench(DecorScatter scatter, float x, float z, float rotY) {
 313 |         Spatial bench = catalog.loadNormalizedByHeight(Constants.NATURE_DIR + "bench.glb", 0.95f);
 314 |         bench.rotate(0f, rotY, 0f);
 315 |         scatter.placeExact(bench, new Vector3f(x, 0f, z));
 316 |     }
```
```java
 318 |     private void placeScaled(DecorScatter scatter, String assetPath, float height,
 319 |                              float x, float z, float rotY) {
 320 |         Spatial item = catalog.loadNormalizedByHeight(assetPath, height);
 321 |         if (rotY != 0f) {
 322 |             item.rotate(0f, rotY, 0f);
 323 |         }
 324 |         scatter.placeExact(item, new Vector3f(x, 0f, z));
 325 |     }
```
```java
 327 |     private Material createLitColor(AssetManager assetManager, ColorRGBA color) {
 328 |         Material mat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
 329 |         mat.setBoolean("UseMaterialColors", true);
 330 |         mat.setColor("Diffuse", color);
 331 |         mat.setColor("Ambient", color.mult(0.82f));
 332 |         return mat;
 333 |     }
```
```java
 335 |     @Override
 336 |     public ColorRGBA sunColor() {
 337 |         return SUN_COLOR;
 338 |     }
```
```java
 340 |     @Override
 341 |     public ColorRGBA horizonColor() {
 342 |         return HORIZON_COLOR;
 343 |     }
```
```java
 345 |     @Override
 346 |     public boolean isTown() {
 347 |         return false;
 348 |     }
```
```java
 350 |     @Override
 351 |     public void cleanup(Node stageNode) {
 352 |         if (themeNode != null && stageNode != null) {
 353 |             stageNode.detachChild(themeNode);
 354 |             themeNode.detachAllChildren();
 355 |             themeNode = null;
 356 |         }
 357 |     }
```

---

## 5.18 `scene/TownTheme.java` (T7.3)

- **Rôle :** Construire un vrai quartier « Petite Ville » structuré (niveaux 11–20) : parvis central et trottoirs en pavés PBR, réseau complet de rues et carrefours (`road_straight`, `road_crossing`), murets `wall_low` continus sauf à la sortie Est, feux, panneaux, lampadaires, îlots de maisons `house_1..6` alignés face aux rues et variante coucher de soleil pour les niveaux 18–20.
- **Concept(s) POO illustré(s) :** Polymorphisme (`implements Theme`), composition (`ModelCatalog`, `DecorScatter`).

```java
   1 | package ma.estk.gridlock3d.scene;
   2 | 
   3 | import com.jme3.asset.AssetManager;
   4 | import com.jme3.material.Material;
   5 | import com.jme3.math.ColorRGBA;
   6 | import com.jme3.math.FastMath;
   7 | import com.jme3.math.Quaternion;
   8 | import com.jme3.math.Vector2f;
   9 | import com.jme3.math.Vector3f;
  10 | import com.jme3.renderer.ViewPort;
  11 | import com.jme3.scene.Geometry;
  12 | import com.jme3.scene.Node;
  13 | import com.jme3.scene.Spatial;
  14 | import com.jme3.scene.shape.Box;
  15 | import com.jme3.scene.shape.Quad;
  16 | import ma.estk.gridlock3d.util.Constants;
```
```java
  27 |     private static final float GROUND_SIZE = 340f;
  28 |     private static final float ROAD_SCALE = 0.30f;
  29 |     private static final float HOUSE_SCALE = 0.012f;
  30 |     private static final float TALL_HOUSE_SCALE = 0.015f;
  31 |     private static final float WALL_SCALE = 0.01f;
  32 |     private static final ColorRGBA CITY_BASE_GROUND = new ColorRGBA(0.24f, 0.28f, 0.23f, 1.0f);
  33 |     private static final ColorRGBA TOWN_PAVING_TINT = new ColorRGBA(0.84f, 0.85f, 0.87f, 1.0f);
  34 |     private static final ColorRGBA BLOCK_PAVING_TINT = new ColorRGBA(0.76f, 0.77f, 0.79f, 1.0f);
  35 |     private static final ColorRGBA DAY_SUN = new ColorRGBA(0.98f, 0.96f, 0.90f, 1.0f);
  36 |     private static final ColorRGBA SUNSET_SUN = new ColorRGBA(1.0f, 0.72f, 0.48f, 1.0f);
  37 |     private static final ColorRGBA DAY_HORIZON = new ColorRGBA(0.66f, 0.76f, 0.86f, 1.0f);
  38 |     private static final ColorRGBA SUNSET_HORIZON = new ColorRGBA(0.84f, 0.62f, 0.56f, 1.0f);
  39 |     private final ModelCatalog catalog;
  40 |     private Node themeNode;
  41 |     private boolean sunsetVariant = false;
```
```java
  60 |     public TownTheme(ModelCatalog catalog) {
  61 |         this.catalog = catalog;
  62 |     }
```
```java
  64 |     @Override
  65 |     public void apply(Node stageNode, AssetManager assetManager, ViewPort viewPort,
  66 |                       long seed, Quality quality) {
  67 |         cleanup(stageNode);
  68 |         this.sunsetVariant = seed >= 18;
  69 |         this.themeNode = new Node("TownThemeRoot");
  70 |         viewPort.setBackgroundColor(horizonColor());
  71 | 
  72 |         float exitZ = BoardNode.cellCenter(Constants.EXIT_ROW, Constants.BOARD_SIZE - 1).z;
  73 |         buildGroundAndCentralPlaza(assetManager, exitZ);
  74 | 
  75 |         DecorScatter scatter = new DecorScatter(seed);
  76 |         buildRoadGrid(scatter, quality);
  77 |         populateCentralPlazaAndWalls(scatter, assetManager, exitZ);
  78 |         populateInnerUrbanBlocks(scatter, assetManager, quality);
  79 |         populateOuterCitySkyline(scatter, assetManager, quality);
  80 |         scatter.finalizeBatch(themeNode);
  81 | 
  82 |         stageNode.attachChild(themeNode);
  83 |     }
```
```java
  85 |     private void buildGroundAndCentralPlaza(AssetManager assetManager, float exitZ) {
  86 |         Quad groundQuad = new Quad(GROUND_SIZE, GROUND_SIZE);
  87 |         groundQuad.scaleTextureCoordinates(new Vector2f(60f, 60f));
  88 |         Geometry ground = new Geometry("TownCityGround", groundQuad);
  89 |         ground.setMaterial(createLitColor(assetManager, CITY_BASE_GROUND));
  90 |         ground.setLocalRotation(new Quaternion().fromAngleAxis(-FastMath.HALF_PI, Vector3f.UNIT_X));
  91 |         ground.setLocalTranslation(-GROUND_SIZE / 2f, -0.05f, GROUND_SIZE / 2f);
  92 |         themeNode.attachChild(ground);
  93 | 
  94 |         // Parvis central du parking en pavés PBR jusqu'aux trottoirs du boulevard (±14,1 m)
  95 |         addPavingPlaza(assetManager, "TownCentralParkingPlaza", 28.2f, 28.2f, 0f, 0f, -0.008f, TOWN_PAVING_TINT);
  96 | 
  97 |         // Voie de sortie en pavés PBR reliant la sortie Est au boulevard Est (+16,9 m)
  98 |         addPavingPlaza(assetManager, "TownExitDriveway", 8.2f, 3.4f, 10.2f, exitZ, 0.002f, TOWN_PAVING_TINT);
  99 | 
 100 |         // Marquage jaune de sortie devant le portail Est
 101 |         Material lineMat = createUnshadedColor(assetManager, new ColorRGBA(0.95f, 0.80f, 0.24f, 1f));
 102 |         for (int i = 0; i < 3; i++) {
 103 |             Geometry dash = new Geometry("TownExitDash_" + i, new Box(0.55f, 0.006f, 0.08f));
 104 |             dash.setMaterial(lineMat);
 105 |             dash.setLocalTranslation(7.8f + i * 2.1f, 0.014f, exitZ);
 106 |             themeNode.attachChild(dash);
 107 |         }
 108 |     }
```
```java
 110 |     private void buildRoadGrid(DecorScatter scatter, Quality quality) {
 111 |         int maxGrid = (quality == Quality.LOW) ? 6 : 8;
 112 |         for (int gx = -maxGrid; gx <= maxGrid; gx++) {
 113 |             for (int gz = -maxGrid; gz <= maxGrid; gz++) {
 114 |                 boolean isXRoad = isRoadIndex(gx);
 115 |                 boolean isZRoad = isRoadIndex(gz);
 116 |                 if (!isXRoad && !isZRoad) {
 117 |                     continue;
 118 |                 }
 119 |                 // Ne pas couper l'intérieur du bloc central [-1, +1]
 120 |                 if (Math.abs(gx) <= 1 && Math.abs(gz) <= 1) {
 121 |                     continue;
 122 |                 }
 123 |                 float wx = gx * GRID_STEP;
 124 |                 float wz = gz * GRID_STEP;
 125 |                 if (isXRoad && isZRoad) {
 126 |                     Spatial crossing = catalog.loadWithScale(Constants.TOWN_DIR + "road_crossing.glb", ROAD_SCALE);
 127 |                     scatter.placeExact(crossing, new Vector3f(wx, 0f, wz));
 128 |                 } else if (isXRoad) {
 129 |                     Spatial road = catalog.loadWithScale(Constants.TOWN_DIR + "road_straight.glb", ROAD_SCALE);
 130 |                     scatter.placeExact(road, new Vector3f(wx, 0f, wz));
 131 |                 } else {
 132 |                     Spatial road = catalog.loadWithScale(Constants.TOWN_DIR + "road_straight.glb", ROAD_SCALE);
 133 |                     road.rotate(0f, FastMath.HALF_PI, 0f);
 134 |                     scatter.placeExact(road, new Vector3f(wx, 0f, wz));
 135 |                 }
 136 |             }
 137 |         }
 138 |     }
```
```java
 140 |     private boolean isRoadIndex(int idx) {
 141 |         int a = Math.abs(idx);
 142 |         return a == 2 || a == 4 || a == 6;
 143 |     }
```
```java
 145 |     private void populateCentralPlazaAndWalls(DecorScatter scatter, AssetManager assetManager, float exitZ) {
 146 |         // Murets réalistes wall_low encadrant le parking (en laissant la sortie Est ouverte)
 147 |         for (float x = -5.5f; x <= 5.5f; x += 2.2f) {
 148 |             placeWall(scatter, x, -6.7f, 0f);
 149 |             placeWall(scatter, x, 6.7f, 0f);
 150 |         }
 151 |         for (float z = -5.5f; z <= 5.5f; z += 2.2f) {
 152 |             placeWall(scatter, -6.7f, z, FastMath.HALF_PI);
 153 |             if (Math.abs(z - exitZ) > 2.05f) {
 154 |                 placeWall(scatter, 6.7f, z, FastMath.HALF_PI);
 155 |             }
 156 |         }
 157 | 
 158 |         // Dalles sidewalk décoratives aux 4 coins de la place centrale
 159 |         float sidewalkScale = 0.24f;
 160 |         float[][] cornerPads = {{-10.8f, -10.8f}, {10.8f, -10.8f}, {-10.8f, 10.8f}, {10.8f, 10.8f}};
 161 |         for (float[] cp : cornerPads) {
 162 |             Spatial sw = catalog.loadWithScale(Constants.TOWN_DIR + "sidewalk.glb", sidewalkScale);
 163 |             scatter.placeExact(sw, new Vector3f(cp[0], -0.02f, cp[1]));
 164 |         }
 165 | 
 166 |         // Feux tricolores et panneaux aux 4 carrefours centraux et à la sortie du parking
 167 |         float ringEdge = 2f * GRID_STEP - 3.3f; // ~13,6 m au coin intérieur du carrefour
 168 |         placeProp(scatter, Constants.TOWN_DIR + "traffic_light.glb", 4.1f, ringEdge, -ringEdge, -FastMath.HALF_PI);
 169 |         placeProp(scatter, Constants.TOWN_DIR + "traffic_light.glb", 4.1f, ringEdge, ringEdge, FastMath.PI);
 170 |         placeProp(scatter, Constants.TOWN_DIR + "traffic_light.glb", 4.1f, -ringEdge, -ringEdge, 0f);
 171 |         placeProp(scatter, Constants.TOWN_DIR + "traffic_light.glb", 4.1f, -ringEdge, ringEdge, FastMath.HALF_PI);
 172 | 
 173 |         placeProp(scatter, Constants.TOWN_DIR + "traffic_light.glb", 4.1f, 13.6f, exitZ - 2.3f, FastMath.HALF_PI);
 174 |         placeProp(scatter, Constants.TOWN_DIR + "sign_1.glb", 3.1f, 13.6f, exitZ + 2.3f, FastMath.HALF_PI);
 175 |         placeProp(scatter, Constants.TOWN_DIR + "sign_1.glb", 3.1f, -13.6f, 0f, -FastMath.HALF_PI);
 176 | 
 177 |         // Bancs publics et arbres d'alignement autour de la place en pavés
 178 |         placeProp(scatter, Constants.TOWN_DIR + "bench.glb", 0.95f, -4.0f, -9.2f, 0f);
 179 |         placeProp(scatter, Constants.TOWN_DIR + "bench.glb", 0.95f, 4.0f, -9.2f, 0f);
 180 |         placeProp(scatter, Constants.TOWN_DIR + "bench.glb", 0.95f, -4.0f, 9.2f, FastMath.PI);
 181 |         placeProp(scatter, Constants.TOWN_DIR + "bench.glb", 0.95f, 4.0f, 9.2f, FastMath.PI);
 182 |         placeProp(scatter, Constants.TOWN_DIR + "bench.glb", 0.95f, -9.2f, 0f, FastMath.HALF_PI);
 183 | 
 184 |         float[] treeOffsets = {-9.5f, -3.5f, 3.5f, 9.5f};
 185 |         for (float t : treeOffsets) {
 186 |             placeProp(scatter, Constants.NATURE_DIR + "tree_oak_2.glb", 4.8f, t, -12.6f, t * 0.2f);
 187 |             placeProp(scatter, Constants.NATURE_DIR + "tree_oak_2.glb", 4.8f, t, 12.6f, -t * 0.2f);
 188 |             placeProp(scatter, Constants.NATURE_DIR + "tree_oak_2.glb", 4.8f, -12.6f, t, t * 0.3f);
 189 |             if (Math.abs(t - exitZ) > 2.8f) {
 190 |                 placeProp(scatter, Constants.NATURE_DIR + "tree_oak_2.glb", 4.8f, 12.6f, t, -t * 0.3f);
 191 |             }
 192 |         }
 193 | 
 194 |         // Lampadaires structurés bordant les trottoirs du boulevard central
 195 |         for (float p = -10.5f; p <= 10.5f; p += 7.0f) {
 196 |             placeStreetLamp(scatter, assetManager, p, -13.6f, 0f);
 197 |             placeStreetLamp(scatter, assetManager, p, 13.6f, FastMath.PI);
 198 |             placeStreetLamp(scatter, assetManager, -13.6f, p, FastMath.HALF_PI);
 199 |             if (Math.abs(p - exitZ) > 2.2f) {
 200 |                 placeStreetLamp(scatter, assetManager, 13.6f, p, -FastMath.HALF_PI);
 201 |             }
 202 |         }
 203 |     }
```
```java
 205 |     private void populateInnerUrbanBlocks(DecorScatter scatter, AssetManager assetManager, Quality quality) {
 206 |         // 4 grands îlots face au parking (centre à ±3 * GRID_STEP = ±25,36 m)
 207 |         float blockOffset = 3f * GRID_STEP; // 25,36 m
 208 |         float spanWide = 28.2f;
 209 |         float spanDeep = 11.4f;
 210 | 
 211 |         // Îlot Nord et Îlot Sud : bâtiments alignés face aux boulevards Nord/Sud
 212 |         populateHorizontalStreetBlock(scatter, assetManager, 0f, -blockOffset, spanWide, spanDeep, true, 0);
 213 |         populateHorizontalStreetBlock(scatter, assetManager, 0f, blockOffset, spanWide, spanDeep, false, 3);
 214 | 
 215 |         // Îlot Est et Îlot Ouest : bâtiments alignés face aux avenues Est/Ouest
 216 |         populateVerticalStreetBlock(scatter, assetManager, blockOffset, 0f, spanDeep, spanWide, false, 1);
 217 |         populateVerticalStreetBlock(scatter, assetManager, -blockOffset, 0f, spanDeep, spanWide, true, 4);
 218 | 
 219 |         // 4 îlots d'angle (±25,36 m, ±25,36 m) avec pavés + immeuble d'angle + square arboré
 220 |         int cornerIdx = 0;
 221 |         for (int sx = -1; sx <= 1; sx += 2) {
 222 |             for (int sz = -1; sz <= 1; sz += 2) {
 223 |                 float cx = sx * blockOffset;
 224 |                 float cz = sz * blockOffset;
 225 |                 addPavingPlaza(assetManager, "CornerBlockPaving_" + sx + "_" + sz,
 226 |                         spanDeep, spanDeep, cx, cz, -0.002f, BLOCK_PAVING_TINT);
 227 | 
 228 |                 float rotY = (sz < 0) ? 0f : FastMath.PI;
 229 |                 placeHouse(scatter, (cornerIdx * 2) % HOUSES.length, HOUSE_SCALE,
 230 |                         cx - sx * 1.2f, cz - sz * 1.0f, rotY);
 231 |                 placeProp(scatter, Constants.NATURE_DIR + "tree_oak_2.glb", 5.2f,
 232 |                         cx + sx * 3.5f, cz + sz * 3.2f, cornerIdx);
 233 |                 placeProp(scatter, Constants.NATURE_DIR + "bush_1.glb", 1.2f,
 234 |                         cx + sx * 3.2f, cz - sz * 3.4f, 0f);
 235 |                 if (quality != Quality.LOW) {
 236 |                     placeProp(scatter, Constants.TOWN_DIR + "bench.glb", 0.95f,
 237 |                             cx + sx * 1.2f, cz + sz * 3.6f, rotY);
 238 |                 }
 239 |                 cornerIdx++;
 240 |             }
 241 |         }
 242 |     }
```
```java
 244 |     private void populateHorizontalStreetBlock(DecorScatter scatter, AssetManager assetManager,
 245 |                                                float cx, float cz, float widthX, float depthZ,
 246 |                                                boolean northSideOfParking, int seedOffset) {
 247 |         addPavingPlaza(assetManager, "HBlock_" + cx + "_" + cz,
 248 |                 widthX, depthZ, cx, cz, -0.002f, BLOCK_PAVING_TINT);
 249 | 
 250 |         // Rangée côté parking (+Z si Nord, -Z si Sud) + rangée côté rue extérieure
 251 |         float faceParkingRot = northSideOfParking ? 0f : FastMath.PI;
 252 |         float faceOuterRot = northSideOfParking ? FastMath.PI : 0f;
 253 |         float innerZ = cz + (northSideOfParking ? 2.6f : -2.6f);
 254 |         float outerZ = cz + (northSideOfParking ? -2.7f : 2.7f);
 255 | 
 256 |         int idx = seedOffset;
 257 |         for (float x = cx - 9.8f; x <= cx + 9.9f; x += 9.8f) {
 258 |             placeHouse(scatter, idx % HOUSES.length, HOUSE_SCALE, x, innerZ, faceParkingRot);
 259 |             placeHouse(scatter, (idx + 2) % HOUSES.length, HOUSE_SCALE, x, outerZ, faceOuterRot);
 260 |             placeProp(scatter, Constants.NATURE_DIR + "tree_oak_2.glb", 4.6f,
 261 |                     x + 4.8f, cz, idx * 0.5f);
 262 |             idx++;
 263 |         }
 264 |     }
```
```java
 266 |     private void populateVerticalStreetBlock(DecorScatter scatter, AssetManager assetManager,
 267 |                                              float cx, float cz, float depthX, float widthZ,
 268 |                                              boolean westSideOfParking, int seedOffset) {
 269 |         addPavingPlaza(assetManager, "VBlock_" + cx + "_" + cz,
 270 |                 depthX, widthZ, cx, cz, -0.002f, BLOCK_PAVING_TINT);
 271 | 
 272 |         float faceParkingRot = westSideOfParking ? FastMath.HALF_PI : -FastMath.HALF_PI;
 273 |         float faceOuterRot = westSideOfParking ? -FastMath.HALF_PI : FastMath.HALF_PI;
 274 |         float innerX = cx + (westSideOfParking ? 2.6f : -2.6f);
 275 |         float outerX = cx + (westSideOfParking ? -2.7f : 2.7f);
 276 | 
 277 |         int idx = seedOffset;
 278 |         for (float z = cz - 9.8f; z <= cz + 9.9f; z += 9.8f) {
 279 |             placeHouse(scatter, idx % HOUSES.length, HOUSE_SCALE, innerX, z, faceParkingRot);
 280 |             placeHouse(scatter, (idx + 3) % HOUSES.length, HOUSE_SCALE, outerX, z, faceOuterRot);
 281 |             placeProp(scatter, Constants.NATURE_DIR + "tree_oak_2.glb", 4.6f,
 282 |                     cx, z + 4.8f, idx * 0.5f);
 283 |             idx++;
 284 |         }
 285 |     }
```
```java
 287 |     private void populateOuterCitySkyline(DecorScatter scatter, AssetManager assetManager, Quality quality) {
 288 |         // Îlots de deuxième couronne (±5*GRID_STEP = ±42,27 m) et troisième couronne (±7*GRID_STEP = ±59,18 m)
 289 |         int[] blockCoords = {-7, -5, -3, -1, 1, 3, 5, 7};
 290 |         int idx = 0;
 291 |         for (int bx : blockCoords) {
 292 |             for (int bz : blockCoords) {
 293 |                 int ax = Math.abs(bx);
 294 |                 int az = Math.abs(bz);
 295 |                 // Exclure le bloc central [-3..3] déjà détaillé
 296 |                 if (ax <= 3 && az <= 3) {
 297 |                     continue;
 298 |                 }
 299 |                 if (quality == Quality.LOW && ((ax == 7 && az >= 5) || (az == 7 && ax >= 5))) {
 300 |                     continue;
 301 |                 }
 302 |                 float cx = (bx == -1) ? -7.05f : (bx == 1 ? 7.05f : bx * GRID_STEP);
 303 |                 float cz = (bz == -1) ? -7.05f : (bz == 1 ? 7.05f : bz * GRID_STEP);
 304 |                 float spanX = (ax == 1) ? 14.1f : 11.4f;
 305 |                 float spanZ = (az == 1) ? 14.1f : 11.4f;
 306 |                 addPavingPlaza(assetManager, "OuterBlock_" + bx + "_" + bz,
 307 |                         spanX, spanZ, cx, cz, -0.004f, BLOCK_PAVING_TINT);
 308 | 
 309 |                 float rotY = resolveFacingCenterAngle(cx, cz);
 310 |                 float scale = ((ax >= 5 || az >= 5) && idx % 2 == 0) ? TALL_HOUSE_SCALE : HOUSE_SCALE;
 311 |                 placeHouse(scatter, idx % HOUSES.length, scale, cx, cz, rotY);
 312 | 
 313 |                 if (idx % 2 == 0) {
 314 |                     placeProp(scatter, Constants.NATURE_DIR + "tree_oak_2.glb", 5.4f,
 315 |                             cx + 4.1f, cz - 3.9f, idx);
 316 |                 } else {
 317 |                     placeProp(scatter, Constants.NATURE_DIR + "tree_pine_1.glb", 7.2f,
 318 |                             cx - 4.1f, cz + 3.9f, idx);
 319 |                 }
 320 |                 idx++;
 321 |             }
 322 |         }
 323 | 
 324 |         // Ligne d'horizon urbaine lointaine (82 m -> 112 m) pour boucher tout vide vers le ciel
 325 |         float[] skylineRadii = {76f, 92f, 110f};
 326 |         for (int r = 0; r < skylineRadii.length; r++) {
 327 |             float radius = skylineRadii[r];
 328 |             int count = (quality == Quality.LOW) ? 20 : (28 + r * 8);
 329 |             for (int i = 0; i < count; i++) {
 330 |                 float angle = (FastMath.TWO_PI * i) / count + r * 0.14f;
 331 |                 float x = radius * FastMath.cos(angle);
 332 |                 float z = radius * FastMath.sin(angle);
 333 |                 float facing = FastMath.atan2(-x, -z);
 334 |                 if (i % 3 == 0) {
 335 |                     placeProp(scatter, Constants.NATURE_DIR + "tree_pine_1.glb", 9.5f, x, z, angle);
 336 |                 } else {
 337 |                     placeHouse(scatter, (i + r) % HOUSES.length, TALL_HOUSE_SCALE, x, z, facing);
 338 |                 }
 339 |             }
 340 |         }
 341 |     }
```
```java
 343 |     private float resolveFacingCenterAngle(float x, float z) {
 344 |         if (Math.abs(x) > Math.abs(z)) {
 345 |             return (x > 0f) ? -FastMath.HALF_PI : FastMath.HALF_PI;
 346 |         }
 347 |         return (z > 0f) ? FastMath.PI : 0f;
 348 |     }
```
```java
 350 |     private void addPavingPlaza(AssetManager assetManager, String name,
 351 |                                 float widthX, float lengthZ, float centerX, float centerZ,
 352 |                                 float yPos, ColorRGBA tint) {
 353 |         Geometry slab = BoardNode.createTiledPavingSurface(
 354 |                 assetManager, name, widthX, lengthZ, 2.4f, tint, yPos);
 355 |         slab.setLocalTranslation(centerX - widthX / 2f, yPos, centerZ + lengthZ / 2f);
 356 |         themeNode.attachChild(slab);
 357 |     }
```
```java
 359 |     private void placeHouse(DecorScatter scatter, int houseIdx, float scale,
 360 |                             float x, float z, float rotY) {
 361 |         Spatial house = catalog.loadWithScale(HOUSES[houseIdx], scale);
 362 |         house.rotate(0f, rotY, 0f);
 363 |         scatter.placeExact(house, new Vector3f(x, 0f, z));
 364 |     }
```
```java
 366 |     private void placeWall(DecorScatter scatter, float x, float z, float rotY) {
 367 |         Spatial wall = catalog.loadWithScale(Constants.TOWN_DIR + "wall_low.glb", WALL_SCALE);
 368 |         wall.rotate(0f, rotY, 0f);
 369 |         scatter.placeExact(wall, new Vector3f(x, 0f, z));
 370 |     }
```
```java
 372 |     private void placeProp(DecorScatter scatter, String assetPath, float height,
 373 |                            float x, float z, float rotY) {
 374 |         Spatial prop = catalog.loadNormalizedByHeight(assetPath, height);
 375 |         prop.rotate(0f, rotY, 0f);
 376 |         scatter.placeExact(prop, new Vector3f(x, 0f, z));
 377 |     }
```
```java
 379 |     private void placeStreetLamp(DecorScatter scatter, AssetManager assetManager,
 380 |                                  float x, float z, float rotY) {
 381 |         Node lamp = new Node("StreetLamp");
 382 |         Material poleMat = createLitColor(assetManager, new ColorRGBA(0.22f, 0.24f, 0.27f, 1f));
 383 |         Geometry pole = new Geometry("LampPole", new Box(0.07f, 2.1f, 0.07f));
 384 |         pole.setMaterial(poleMat);
 385 |         pole.setLocalTranslation(0f, 2.1f, 0f);
 386 |         lamp.attachChild(pole);
 387 | 
 388 |         Geometry arm = new Geometry("LampArm", new Box(0.06f, 0.06f, 0.45f));
 389 |         arm.setMaterial(poleMat);
 390 |         arm.setLocalTranslation(0f, 4.15f, -0.35f);
 391 |         lamp.attachChild(arm);
 392 | 
 393 |         Geometry bulb = new Geometry("LampBulb", new Box(0.16f, 0.05f, 0.22f));
 394 |         bulb.setMaterial(createUnshadedColor(assetManager, new ColorRGBA(1.0f, 0.94f, 0.72f, 1f)));
 395 |         bulb.setLocalTranslation(0f, 4.08f, -0.68f);
 396 |         lamp.attachChild(bulb);
 397 | 
 398 |         lamp.rotate(0f, rotY, 0f);
 399 |         scatter.placeExact(lamp, new Vector3f(x, 0f, z));
 400 |     }
```
```java
 402 |     private Material createLitColor(AssetManager assetManager, ColorRGBA color) {
 403 |         Material mat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
 404 |         mat.setBoolean("UseMaterialColors", true);
 405 |         mat.setColor("Diffuse", color);
 406 |         mat.setColor("Ambient", color.mult(0.8f));
 407 |         return mat;
 408 |     }
```
```java
 410 |     private Material createUnshadedColor(AssetManager assetManager, ColorRGBA color) {
 411 |         Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
 412 |         mat.setColor("Color", color);
 413 |         return mat;
 414 |     }
```
```java
 416 |     @Override
 417 |     public ColorRGBA sunColor() {
 418 |         return sunsetVariant ? SUNSET_SUN : DAY_SUN;
 419 |     }
```
```java
 421 |     @Override
 422 |     public ColorRGBA horizonColor() {
 423 |         return sunsetVariant ? SUNSET_HORIZON : DAY_HORIZON;
 424 |     }
```
```java
 426 |     @Override
 427 |     public boolean isTown() {
 428 |         return true;
 429 |     }
```
```java
 431 |     @Override
 432 |     public void cleanup(Node stageNode) {
 433 |         if (themeNode != null && stageNode != null) {
 434 |             stageNode.detachChild(themeNode);
 435 |             themeNode.detachAllChildren();
 436 |             themeNode = null;
 437 |         }
 438 |     }
```

---

## 5.19 `scene/AmbientTraffic.java` (T7.5)

- **Rôle :** Faire circuler 6 voitures décoratives en boucle fermée (`MotionPath.setCycle(true)`) dans les deux sens directement sur les deux voies d'asphalte du boulevard périphérique (`±17,90 m` et `±15,90 m`), sans collision ni interaction avec `Board`.

```java
   1 | package ma.estk.gridlock3d.scene;
   2 | 
   3 | import com.jme3.animation.LoopMode;
   4 | import com.jme3.cinematic.MotionPath;
   5 | import com.jme3.cinematic.events.MotionEvent;
   6 | import com.jme3.math.Vector3f;
   7 | import com.jme3.scene.Node;
   8 | import com.jme3.scene.Spatial;
   9 | import java.util.ArrayList;
  10 | import java.util.List;
```
```java
  21 |     private static final float OUTER_LANE_HALF = 17.90f;
  22 |     private static final float INNER_LANE_HALF = 15.90f;
  23 |     private static final float ROAD_SURFACE_Y = 0.17f;
  24 |     private static final float OUTER_LOOP_SEC = 34.0f;
  25 |     private static final float INNER_LOOP_SEC = 30.0f;
  26 |     private final ModelCatalog catalog;
  27 |     private final List<MotionEvent> events = new ArrayList<>();
  28 |     private Node trafficNode;
```
```java
  39 |     public AmbientTraffic(ModelCatalog catalog) {
  40 |         this.catalog = catalog;
  41 |     }
```
```java
  48 |     public void attach(Node stageNode) {
  49 |         cleanup(stageNode);
  50 |         this.trafficNode = new Node("AmbientTrafficRoot");
  51 | 
  52 |         MotionPath outerPath = buildStreetLoopPath(OUTER_LANE_HALF, true);
  53 |         spawnLaneCars(OUTER_IDS, outerPath, OUTER_LOOP_SEC);
  54 | 
  55 |         MotionPath innerPath = buildStreetLoopPath(INNER_LANE_HALF, false);
  56 |         spawnLaneCars(INNER_IDS, innerPath, INNER_LOOP_SEC);
  57 | 
  58 |         stageNode.attachChild(trafficNode);
  59 |     }
```
```java
  61 |     private void spawnLaneCars(String[] ids, MotionPath path, float durationSec) {
  62 |         for (int i = 0; i < ids.length; i++) {
  63 |             Spatial car = catalog.loadVehicle(ids[i], 2, false);
  64 |             trafficNode.attachChild(car);
  65 | 
  66 |             MotionEvent event = new MotionEvent(car, path, durationSec, LoopMode.Loop);
  67 |             event.setDirectionType(MotionEvent.Direction.Path);
  68 |             car.addControl(event);
  69 |             event.play();
  70 |             event.setTime((durationSec / ids.length) * i);
  71 |             events.add(event);
  72 |         }
  73 |     }
```
```java
  75 |     private MotionPath buildStreetLoopPath(float half, boolean clockwise) {
  76 |         MotionPath path = new MotionPath();
  77 |         float cornerInset = half - 2.4f;
  78 |         float[][] cwPoints = {
  79 |             {-cornerInset, -half}, {0f, -half}, {cornerInset, -half},
  80 |             {half, -cornerInset}, {half, 0f}, {half, cornerInset},
  81 |             {cornerInset, half}, {0f, half}, {-cornerInset, half},
  82 |             {-half, cornerInset}, {-half, 0f}, {-half, -cornerInset}
  83 |         };
  84 |         if (clockwise) {
  85 |             for (float[] pt : cwPoints) {
  86 |                 path.addWayPoint(new Vector3f(pt[0], ROAD_SURFACE_Y, pt[1]));
  87 |             }
  88 |         } else {
  89 |             for (int i = cwPoints.length - 1; i >= 0; i--) {
  90 |                 path.addWayPoint(new Vector3f(cwPoints[i][0], ROAD_SURFACE_Y, cwPoints[i][1]));
  91 |             }
  92 |         }
  93 |         path.setCycle(true);
  94 |         path.setCurveTension(0.12f);
  95 |         return path;
  96 |     }
```
```java
 103 |     public void cleanup(Node stageNode) {
 104 |         for (MotionEvent event : events) {
 105 |             event.stop();
 106 |             if (event.getSpatial() != null) {
 107 |                 event.getSpatial().removeControl(event);
 108 |             }
 109 |         }
 110 |         events.clear();
 111 |         if (trafficNode != null && stageNode != null) {
 112 |             stageNode.detachChild(trafficNode);
 113 |             trafficNode.detachAllChildren();
 114 |             trafficNode = null;
 115 |         }
 116 |     }
```

---

## 5.20 `scene/Effects.java` (T7.6)

- **Rôle :** Gérer les effets optionnels (fumée d'échappement `ParticleEmitter`, projecteur `SpotLight` uniquement sur le véhicule sélectionné, léger rebond de suspension à l'arrêt), automatiquement coupés en qualité `LOW`.

```java
   1 | package ma.estk.gridlock3d.scene;
   2 | 
   3 | import com.jme3.asset.AssetManager;
   4 | import com.jme3.effect.ParticleEmitter;
   5 | import com.jme3.effect.ParticleMesh;
   6 | import com.jme3.light.SpotLight;
   7 | import com.jme3.material.Material;
   8 | import com.jme3.math.ColorRGBA;
   9 | import com.jme3.math.FastMath;
  10 | import com.jme3.math.Vector3f;
  11 | import com.jme3.scene.Node;
  12 | import com.jme3.scene.Spatial;
  13 | import ma.estk.gridlock3d.util.Constants;
```
```java
  23 |     private final AssetManager assetManager;
  24 |     private final boolean enabled;
  25 |     private SpotLight selectionSpot;
  26 |     private ParticleEmitter exhaustEmitter;
  27 |     private VehicleNode activeVehicle;
  28 |     private float bounceTimer = 0f;
```
```java
  37 |     public Effects(AssetManager assetManager, Quality quality) {
  38 |         this.assetManager = assetManager;
  39 |         this.enabled = (quality != Quality.LOW);
  40 |     }
```
```java
  47 |     public void attach(Node stageNode) {
  48 |         if (!enabled) {
  49 |             return;
  50 |         }
  51 |         setupSpotLight(stageNode);
  52 |         setupExhaustEmitter(stageNode);
  53 |     }
```
```java
  55 |     private void setupSpotLight(Node stageNode) {
  56 |         this.selectionSpot = new SpotLight();
  57 |         selectionSpot.setColor(ColorRGBA.White.mult(1.3f));
  58 |         selectionSpot.setSpotRange(16f);
  59 |         selectionSpot.setSpotInnerAngle(10f * FastMath.DEG_TO_RAD);
  60 |         selectionSpot.setSpotOuterAngle(22f * FastMath.DEG_TO_RAD);
  61 |         selectionSpot.setDirection(new Vector3f(0f, -1f, 0f));
  62 |         selectionSpot.setPosition(new Vector3f(0f, 8f, 0f));
  63 |         stageNode.addLight(selectionSpot);
  64 |     }
```
```java
  66 |     private void setupExhaustEmitter(Node stageNode) {
  67 |         this.exhaustEmitter = new ParticleEmitter("ExhaustSmoke", ParticleMesh.Type.Triangle, 24);
  68 |         Material mat = new Material(assetManager, "Common/MatDefs/Misc/Particle.j3md");
  69 |         try {
  70 |             mat.setTexture("Texture", assetManager.loadTexture(Constants.FX_SMOKE_TEX));
  71 |         } catch (Exception ignored) {
  72 |             // Repli discret si smoke.png absent
  73 |         }
  74 |         exhaustEmitter.setMaterial(mat);
  75 |         exhaustEmitter.setStartColor(new ColorRGBA(0.75f, 0.75f, 0.75f, 0.45f));
  76 |         exhaustEmitter.setEndColor(new ColorRGBA(0.85f, 0.85f, 0.85f, 0.0f));
  77 |         exhaustEmitter.setStartSize(0.16f);
  78 |         exhaustEmitter.setEndSize(0.55f);
  79 |         exhaustEmitter.setLowLife(0.45f);
  80 |         exhaustEmitter.setHighLife(0.85f);
  81 |         exhaustEmitter.getParticleInfluencer().setInitialVelocity(new Vector3f(0f, 0.65f, 0f));
  82 |         exhaustEmitter.setGravity(0f, 0.2f, 0f);
  83 |         exhaustEmitter.setParticlesPerSec(0f);
  84 |         stageNode.attachChild(exhaustEmitter);
  85 |     }
```
```java
  92 |     public void onVehicleSelected(VehicleNode vehicle) {
  93 |         this.activeVehicle = vehicle;
  94 |         if (!enabled || exhaustEmitter == null) {
  95 |             return;
  96 |         }
  97 |         exhaustEmitter.setParticlesPerSec(vehicle != null ? 5f : 0f);
  98 |     }
```
```java
 103 |     public void triggerSuspensionBounce() {
 104 |         if (enabled && activeVehicle != null) {
 105 |             this.bounceTimer = 0.28f;
 106 |         }
 107 |     }
```
```java
 114 |     public void update(float tpf) {
 115 |         if (!enabled || activeVehicle == null) {
 116 |             return;
 117 |         }
 118 |         Vector3f pos = activeVehicle.getLocalTranslation();
 119 |         if (selectionSpot != null) {
 120 |             selectionSpot.setPosition(new Vector3f(pos.x, 7.5f, pos.z));
 121 |             selectionSpot.setDirection(new Vector3f(0f, -1f, 0f));
 122 |         }
 123 |         if (exhaustEmitter != null) {
 124 |             exhaustEmitter.setLocalTranslation(pos.x, 0.28f, pos.z);
 125 |         }
 126 |         updateBounce(tpf);
 127 |     }
```
```java
 129 |     private void updateBounce(float tpf) {
 130 |         if (bounceTimer <= 0f) {
 131 |             return;
 132 |         }
 133 |         bounceTimer = Math.max(0f, bounceTimer - tpf);
 134 |         float pitchAngle = (bounceTimer > 0f) ? FastMath.sin(bounceTimer * 35f) * 0.03f : 0f;
 135 |         Spatial root = activeVehicle.getModelRoot();
 136 |         root.setLocalRotation(new com.jme3.math.Quaternion().fromAngleAxis(pitchAngle, Vector3f.UNIT_X));
 137 |     }
```
```java
 144 |     public void cleanup(Node stageNode) {
 145 |         if (stageNode == null) {
 146 |             return;
 147 |         }
 148 |         if (selectionSpot != null) {
 149 |             stageNode.removeLight(selectionSpot);
 150 |             selectionSpot = null;
 151 |         }
 152 |         if (exhaustEmitter != null) {
 153 |             exhaustEmitter.killAllParticles();
 154 |             stageNode.detachChild(exhaustEmitter);
 155 |             exhaustEmitter = null;
 156 |         }
 157 |         activeVehicle = null;
 158 |     }
```

---

## 5.21 `app/GameState.java` (T4.1, T4.4, T4.8, T4.9 & assemblage final)

- **Rôle :** Chef d'orchestre du stage 3D : charge le `.lvl` via `LevelParser`, crée `GameSession`, choisit le thème (`Theme`), instancie les véhicules (`VehicleFactory`), branche caméra/sélection/clavier/effets et lance `ExitCutscene` à la victoire, puis nettoie tout sans fuite.
- **Concept(s) POO illustré(s) :** Héritage (`extends BaseAppState`), interface Observateur (`implements GameListener`), polymorphisme (`Theme`), composition complète.

```java
   1 | package ma.estk.gridlock3d.app;
   2 | 
   3 | import com.jme3.app.Application;
   4 | import com.jme3.app.SimpleApplication;
   5 | import com.jme3.app.state.BaseAppState;
   6 | import com.jme3.math.Vector3f;
   7 | import com.jme3.scene.Node;
   8 | import java.util.HashMap;
   9 | import java.util.Map;
  10 | import ma.estk.gridlock3d.control.CameraController;
  11 | import ma.estk.gridlock3d.control.InputMapper;
  12 | import ma.estk.gridlock3d.control.KeyLayout;
  13 | import ma.estk.gridlock3d.control.VehicleDriveControl;
  14 | import ma.estk.gridlock3d.control.VehicleSelector;
  15 | import ma.estk.gridlock3d.cutscene.ExitCutscene;
  16 | import ma.estk.gridlock3d.io.LevelParser;
  17 | import ma.estk.gridlock3d.model.Board;
  18 | import ma.estk.gridlock3d.model.Direction;
  19 | import ma.estk.gridlock3d.model.GameListener;
  20 | import ma.estk.gridlock3d.model.GameSession;
  21 | import ma.estk.gridlock3d.model.Level;
  22 | import ma.estk.gridlock3d.model.Orientation;
  23 | import ma.estk.gridlock3d.model.Vehicle;
  24 | import ma.estk.gridlock3d.model.World;
  25 | import ma.estk.gridlock3d.scene.AmbientTraffic;
  26 | import ma.estk.gridlock3d.scene.BasicLights;
  27 | import ma.estk.gridlock3d.scene.BoardNode;
  28 | import ma.estk.gridlock3d.scene.Effects;
  29 | import ma.estk.gridlock3d.scene.GardenTheme;
  30 | import ma.estk.gridlock3d.scene.ModelCatalog;
  31 | import ma.estk.gridlock3d.scene.Quality;
  32 | import ma.estk.gridlock3d.scene.Sky;
  33 | import ma.estk.gridlock3d.scene.Theme;
  34 | import ma.estk.gridlock3d.scene.TownTheme;
  35 | import ma.estk.gridlock3d.scene.VehicleFactory;
  36 | import ma.estk.gridlock3d.scene.VehicleNode;
  37 | import ma.estk.gridlock3d.util.Constants;
```
```java
  47 |     private static final String DEFAULT_LEVEL = Constants.LEVEL_DIR + "garden/level-01.lvl";
  48 |     private final String levelPath;
  49 |     private final Quality quality;
  50 |     private final Runnable onLevelFinished;
  51 |     private final Map<String, VehicleNode> vehicleNodes = new HashMap<>();
  52 |     private SimpleApplication app;
  53 |     private Node stageNode;
  54 |     private Node vehiclesRoot;
  55 |     private BoardNode boardNode;
  56 |     private ModelCatalog modelCatalog;
  57 |     private VehicleFactory vehicleFactory;
  58 |     private Theme theme;
  59 |     private Sky sky;
  60 |     private BasicLights basicLights;
  61 |     private AmbientTraffic ambientTraffic;
  62 |     private Effects effects;
  63 |     private CameraController cameraController;
  64 |     private VehicleSelector vehicleSelector;
  65 |     private InputMapper inputMapper;
  66 |     private ExitCutscene exitCutscene;
  67 |     private Level level;
  68 |     private Board board;
  69 |     private GameSession gameSession;
  70 |     private VehicleNode targetCarNode;
  71 |     private boolean victoryTriggered = false;
```
```java
  80 |     public GameState() {
  81 |         this(DEFAULT_LEVEL, Quality.MEDIUM, null);
  82 |     }
  83 | 
  84 |     public GameState(String levelPath, Quality quality, Runnable onLevelFinished) {
  85 |         this.levelPath = levelPath;
  86 |         this.quality = quality;
  87 |         this.onLevelFinished = onLevelFinished;
  88 |     }
```
```java
  97 |     @Override
  98 |     protected void initialize(Application application) {
  99 |         this.app = (SimpleApplication) application;
 100 |         this.stageNode = new Node("GameStage");
 101 |         this.vehiclesRoot = new Node("VehiclesRoot");
 102 |         this.modelCatalog = new ModelCatalog(app.getAssetManager());
 103 | 
 104 |         this.level = LevelParser.parse(levelPath);
 105 |         this.board = level.board;
 106 |         this.gameSession = new GameSession(level);
 107 |         this.gameSession.addListener(this);
 108 | 
 109 |         initEnvironmentAndBoard();
 110 |         spawnVehicles();
 111 |         initControllers();
 112 |     }
```
```java
 114 |     private void initEnvironmentAndBoard() {
 115 |         boolean isTown = (level.world == World.TOWN);
 116 |         // POO : polymorphisme — Theme pointe vers GardenTheme ou TownTheme sans changer le reste du code
 117 |         this.theme = isTown ? new TownTheme(modelCatalog) : new GardenTheme(modelCatalog);
 118 |         this.theme.apply(stageNode, app.getAssetManager(), app.getViewPort(), level.id, quality);
 119 | 
 120 |         this.sky = new Sky();
 121 |         this.sky.attach(stageNode, app.getAssetManager(), app.getViewPort(), isTown, theme.horizonColor());
 122 | 
 123 |         this.basicLights = new BasicLights();
 124 |         this.basicLights.attach(stageNode, theme.sunColor());
 125 | 
 126 |         this.boardNode = new BoardNode(app.getAssetManager());
 127 |         this.stageNode.attachChild(boardNode);
 128 |         this.stageNode.attachChild(vehiclesRoot);
 129 | 
 130 |         if (isTown) {
 131 |             this.ambientTraffic = new AmbientTraffic(modelCatalog);
 132 |             this.ambientTraffic.attach(stageNode);
 133 |         }
 134 |         this.effects = new Effects(app.getAssetManager(), quality);
 135 |         this.effects.attach(stageNode);
 136 |     }
```
```java
 138 |     private void spawnVehicles() {
 139 |         this.vehicleFactory = new VehicleFactory(app.getAssetManager(), modelCatalog, true);
 140 |         for (Vehicle vehicle : board.getVehicles()) {
 141 |             VehicleNode node = vehicleFactory.create(vehicle);
 142 |             node.addControl(new VehicleDriveControl(node, vehicle, board, this::handleMoveCommitted));
 143 |             vehiclesRoot.attachChild(node);
 144 |             vehicleNodes.put(String.valueOf(vehicle.getId()), node);
 145 |             if (vehicle.isTarget()) {
 146 |                 this.targetCarNode = node;
 147 |             }
 148 |         }
 149 |     }
```
```java
 151 |     private void initControllers() {
 152 |         this.cameraController = new CameraController(app);
 153 |         this.vehicleSelector = new VehicleSelector(
 154 |                 app.getCamera(), app.getInputManager(), vehiclesRoot, this::onVehicleSelected);
 155 |         this.vehicleSelector.setOnFirstSelection(() -> gameSession.startTimer());
 156 |         this.inputMapper = new InputMapper(
 157 |                 app.getInputManager(), cameraController, KeyLayout.AUTO,
 158 |                 new InputMapper.DriveInputListener() {
 159 |                     @Override
 160 |                     public void onDirectionPressed(Direction direction) {
 161 |                         handleDrivePressed(direction);
 162 |                     }
 163 | 
 164 |                     @Override
 165 |                     public void onDirectionReleased() {
 166 |                         handleDriveReleased();
 167 |                     }
 168 |                 });
 169 |     }
```
```java
 171 |     private void onVehicleSelected(VehicleNode node) {
 172 |         if (effects != null) {
 173 |             effects.onVehicleSelected(node);
 174 |         }
 175 |         // TODO(B) : appeler SoundManager pour jouer engine_start.wav à la sélection
 176 |     }
```
```java
 178 |     private void handleDrivePressed(Direction direction) {
 179 |         VehicleNode selected = vehicleSelector.getSelectedNode();
 180 |         if (selected == null || victoryTriggered) {
 181 |             return;
 182 |         }
 183 |         VehicleDriveControl control = selected.getControl(VehicleDriveControl.class);
 184 |         if (control != null) {
 185 |             control.startDrive(direction);
 186 |         }
 187 |     }
```
```java
 189 |     private void handleDriveReleased() {
 190 |         VehicleNode selected = vehicleSelector.getSelectedNode();
 191 |         if (selected == null) {
 192 |             return;
 193 |         }
 194 |         VehicleDriveControl control = selected.getControl(VehicleDriveControl.class);
 195 |         if (control != null) {
 196 |             control.stopDrive();
 197 |         }
 198 |     }
```
```java
 200 |     private void handleMoveCommitted(Vehicle vehicle, Direction direction, int steps) {
 201 |         if (effects != null) {
 202 |             effects.triggerSuspensionBounce();
 203 |         }
 204 |         gameSession.tryMove(vehicle, direction);
 205 |         if (!victoryTriggered && (board.isSolved() || gameSession.checkVictory())) {
 206 |             onVictory();
 207 |         }
 208 |     }
```
```java
 211 |     @Override
 212 |     public void onMove() {
 213 |         for (Vehicle vehicle : board.getVehicles()) {
 214 |             VehicleNode node = vehicleNodes.get(String.valueOf(vehicle.getId()));
 215 |             if (node != null) {
 216 |                 boolean horiz = vehicle.getOrientation() == Orientation.HORIZONTAL;
 217 |                 Vector3f synced = BoardNode.vehicleCenter(
 218 |                         vehicle.getRow(), vehicle.getCol(), vehicle.getLength(), horiz);
 219 |                 node.setLocalTranslation(synced);
 220 |             }
 221 |         }
 222 |     }
```
```java
 224 |     @Override
 225 |     public void onVictory() {
 226 |         if (victoryTriggered || targetCarNode == null) {
 227 |             return;
 228 |         }
 229 |         victoryTriggered = true;
 230 |         cameraController.setEnabled(false);
 231 |         vehicleSelector.setEnabled(false);
 232 |         inputMapper.setEnabled(false);
 233 |         this.exitCutscene = new ExitCutscene(app, targetCarNode, onLevelFinished);
 234 |         this.exitCutscene.start();
 235 |     }
```
```java
 237 |     @Override
 238 |     protected void onEnable() {
 239 |         if (app != null && stageNode != null) {
 240 |             app.getRootNode().attachChild(stageNode);
 241 |         }
 242 |     }
```
```java
 244 |     @Override
 245 |     protected void onDisable() {
 246 |         if (app != null && stageNode != null) {
 247 |             app.getRootNode().detachChild(stageNode);
 248 |         }
 249 |     }
```
```java
 251 |     @Override
 252 |     public void update(float tpf) {
 253 |         if (cameraController != null && !victoryTriggered) {
 254 |             cameraController.update(tpf);
 255 |         }
 256 |         if (effects != null) {
 257 |             effects.update(tpf);
 258 |         }
 259 |         if (exitCutscene != null) {
 260 |             exitCutscene.update(tpf);
 261 |         }
 262 |     }
```
```java
 264 |     @Override
 265 |     protected void cleanup(Application application) {
 266 |         if (inputMapper != null) {
 267 |             inputMapper.cleanup();
 268 |         }
 269 |         if (vehicleSelector != null) {
 270 |             vehicleSelector.cleanup();
 271 |         }
 272 |         if (cameraController != null) {
 273 |             cameraController.cleanup(app);
 274 |         }
 275 |         if (exitCutscene != null) {
 276 |             exitCutscene.cleanup();
 277 |         }
 278 |         cleanupSceneNodes();
 279 |     }
```
```java
 281 |     private void cleanupSceneNodes() {
 282 |         if (effects != null) {
 283 |             effects.cleanup(stageNode);
 284 |         }
 285 |         if (ambientTraffic != null) {
 286 |             ambientTraffic.cleanup(stageNode);
 287 |         }
 288 |         if (basicLights != null) {
 289 |             basicLights.cleanup(stageNode);
 290 |         }
 291 |         if (sky != null) {
 292 |             sky.cleanup(stageNode);
 293 |         }
 294 |         if (theme != null) {
 295 |             theme.cleanup(stageNode);
 296 |         }
 297 |         if (modelCatalog != null) {
 298 |             modelCatalog.clear();
 299 |         }
 300 |         vehicleNodes.clear();
 301 |         if (stageNode != null) {
 302 |             stageNode.detachAllChildren();
 303 |             if (app != null) {
 304 |                 app.getRootNode().detachChild(stageNode);
 305 |             }
 306 |         }
 307 |     }
```
```java
 310 |     public Node getStageNode() {
 311 |         return stageNode;
 312 |     }
```
```java
 315 |     public BoardNode getBoardNode() {
 316 |         return boardNode;
 317 |     }
```
- **`cleanupSceneNodes()` :** détache systématiquement `Effects`, `AmbientTraffic`, `BasicLights`, `Sky`, `Theme`, `ModelCatalog`, `InputMapper`, `VehicleSelector`, `CameraController`, `ExitCutscene` et `stageNode`. Enchaîner 10 stages de suite ne laisse aucun objet résiduel.

---

## 5.22 `app/WorldPreviewApp.java` & profil `-Ppreview` (Aperçu autonome Membre C)

- **Rôle :** Permettre au Membre C de lancer et d'inspecter ses deux mondes 3D (**Jardin**, **Petite Ville** et **Ville coucher de soleil**) en direct sans attendre ni modifier les fichiers des Membres A et B.
- **Pourquoi ce fichier existe :** Gradle compile tout `src/main/java` par défaut ; 4 fichiers du Membre C (`GameState`, `VehicleFactory`, `InputMapper`, `VehicleDriveControl`) importent `model.*` / `io.LevelParser` (Membre A). Avec le profil conditionnel `-Ppreview` dans `build.gradle` (et le lanceur Windows `tools/preview.bat` qui active JDK 21), Gradle exclut temporairement ces 4 fichiers + `Main.java` et démarre directement `WorldPreviewApp`.
- **Concept(s) POO illustré(s) :** Héritage (`extends SimpleApplication`), polymorphisme (`Theme`), interface `ActionListener`.

```java
   1 | package ma.estk.gridlock3d.app;
   2 | 
   3 | import com.jme3.app.SimpleApplication;
   4 | import com.jme3.font.BitmapText;
   5 | import com.jme3.input.KeyInput;
   6 | import com.jme3.input.controls.ActionListener;
   7 | import com.jme3.input.controls.KeyTrigger;
   8 | import com.jme3.math.ColorRGBA;
   9 | import com.jme3.math.FastMath;
  10 | import com.jme3.math.Quaternion;
  11 | import com.jme3.math.Vector3f;
  12 | import com.jme3.scene.Node;
  13 | import com.jme3.scene.Spatial;
  14 | import com.jme3.system.AppSettings;
  15 | import ma.estk.gridlock3d.control.CameraController;
  16 | import ma.estk.gridlock3d.control.VehicleSelector;
  17 | import ma.estk.gridlock3d.scene.AmbientTraffic;
  18 | import ma.estk.gridlock3d.scene.BasicLights;
  19 | import ma.estk.gridlock3d.scene.BoardNode;
  20 | import ma.estk.gridlock3d.scene.Effects;
  21 | import ma.estk.gridlock3d.scene.GardenTheme;
  22 | import ma.estk.gridlock3d.scene.ModelCatalog;
  23 | import ma.estk.gridlock3d.scene.Quality;
  24 | import ma.estk.gridlock3d.scene.Sky;
  25 | import ma.estk.gridlock3d.scene.Theme;
  26 | import ma.estk.gridlock3d.scene.TownTheme;
  27 | import ma.estk.gridlock3d.scene.VehicleNode;
  28 | import ma.estk.gridlock3d.util.Constants;
```
```java
  38 |     private static final String MAP_GARDEN = "PreviewGarden";
  39 |     private static final String MAP_TOWN_DAY = "PreviewTownDay";
  40 |     private static final String MAP_TOWN_SUNSET = "PreviewTownSunset";
  41 |     private static final String MAP_NEXT_WORLD = "PreviewNextWorld";
  42 |     private static final String MAP_CYCLE_QUALITY = "PreviewCycleQuality";
  43 |     private Node stageNode;
  44 |     private Node vehiclesRoot;
  45 |     private ModelCatalog modelCatalog;
  46 |     private BoardNode boardNode;
  47 |     private Theme currentTheme;
  48 |     private Sky sky;
  49 |     private BasicLights basicLights;
  50 |     private AmbientTraffic ambientTraffic;
  51 |     private Effects effects;
  52 |     private CameraController cameraController;
  53 |     private VehicleSelector vehicleSelector;
  54 |     private BitmapText hudText;
  55 |     private WorldPreset activePreset = WorldPreset.GARDEN;
  56 |     private Quality quality = Quality.MEDIUM;
```
```java
  86 |     public static void main(String[] args) {
  87 |         WorldPreviewApp app = new WorldPreviewApp();
  88 |         AppSettings settings = new AppSettings(true);
  89 |         settings.setTitle(Constants.WINDOW_TITLE + " - Apercu des mondes (Membre C)");
  90 |         settings.setResolution(Constants.WINDOW_WIDTH, Constants.WINDOW_HEIGHT);
  91 |         settings.setSamples(Constants.MSAA_SAMPLES);
  92 |         settings.setResizable(true);
  93 |         app.setSettings(settings);
  94 |         app.setShowSettings(false);
  95 |         app.start();
  96 |     }
```
```java
  98 |     @Override
  99 |     public void simpleInitApp() {
 100 |         flyCam.setEnabled(false);
 101 |         inputManager.setCursorVisible(true);
 102 |         setDisplayFps(Constants.DEBUG_MODE);
 103 |         setDisplayStatView(false);
 104 | 
 105 |         this.stageNode = new Node("PreviewStage");
 106 |         this.vehiclesRoot = new Node("PreviewVehicles");
 107 |         this.modelCatalog = new ModelCatalog(assetManager);
 108 |         this.sky = new Sky();
 109 |         this.basicLights = new BasicLights();
 110 |         this.ambientTraffic = new AmbientTraffic(modelCatalog);
 111 |         this.boardNode = new BoardNode(assetManager);
 112 | 
 113 |         this.stageNode.attachChild(boardNode);
 114 |         this.stageNode.attachChild(vehiclesRoot);
 115 |         rootNode.attachChild(stageNode);
 116 | 
 117 |         spawnSampleVehicles();
 118 |         initControllers();
 119 |         initHud();
 120 |         registerPreviewKeys();
 121 |         applyPreset(WorldPreset.GARDEN);
 122 |     }
```
```java
 124 |     private void spawnSampleVehicles() {
 125 |         addPreviewVehicle("R", 2, 1, 2, true, true);
 126 |         addPreviewVehicle("A", 0, 0, 2, true, false);
 127 |         addPreviewVehicle("B", 0, 3, 3, false, false);
 128 |         addPreviewVehicle("C", 3, 0, 3, false, false);
 129 |         addPreviewVehicle("D", 4, 2, 2, true, false);
 130 |         addPreviewVehicle("E", 1, 5, 3, false, false);
 131 |     }
```
```java
 133 |     private void addPreviewVehicle(String id, int row, int col, int length,
 134 |                                    boolean horizontal, boolean target) {
 135 |         Spatial visual = modelCatalog.loadVehicle(id, length, target);
 136 |         VehicleNode node = new VehicleNode(id, length, horizontal, target, visual, assetManager);
 137 |         node.setLocalTranslation(BoardNode.vehicleCenter(row, col, length, horizontal));
 138 |         if (horizontal) {
 139 |             node.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_Y));
 140 |         }
 141 |         vehiclesRoot.attachChild(node);
 142 |     }
```
```java
 144 |     private void initControllers() {
 145 |         this.cameraController = new CameraController(this);
 146 |         this.vehicleSelector = new VehicleSelector(
 147 |                 cam, inputManager, vehiclesRoot,
 148 |                 selected -> {
 149 |                     if (effects != null) {
 150 |                         effects.onVehicleSelected(selected);
 151 |                     }
 152 |                 });
 153 |     }
```
```java
 155 |     private void initHud() {
 156 |         this.hudText = new BitmapText(guiFont);
 157 |         hudText.setSize(guiFont.getCharSet().getRenderedSize() * 1.15f);
 158 |         hudText.setColor(ColorRGBA.White);
 159 |         hudText.setLocalTranslation(16f, settings.getHeight() - 16f, 0f);
 160 |         guiNode.attachChild(hudText);
 161 |     }
```
```java
 163 |     private void registerPreviewKeys() {
 164 |         inputManager.addMapping(MAP_GARDEN, new KeyTrigger(KeyInput.KEY_1));
 165 |         inputManager.addMapping(MAP_TOWN_DAY, new KeyTrigger(KeyInput.KEY_2));
 166 |         inputManager.addMapping(MAP_TOWN_SUNSET, new KeyTrigger(KeyInput.KEY_3));
 167 |         inputManager.addMapping(MAP_NEXT_WORLD, new KeyTrigger(KeyInput.KEY_T));
 168 |         inputManager.addMapping(MAP_CYCLE_QUALITY, new KeyTrigger(KeyInput.KEY_Q));
 169 |         inputManager.addListener(this,
 170 |                 MAP_GARDEN, MAP_TOWN_DAY, MAP_TOWN_SUNSET, MAP_NEXT_WORLD, MAP_CYCLE_QUALITY);
 171 |     }
```
```java
 173 |     private void applyPreset(WorldPreset preset) {
 174 |         if (currentTheme != null) {
 175 |             currentTheme.cleanup(stageNode);
 176 |         }
 177 |         sky.cleanup(stageNode);
 178 |         basicLights.cleanup(stageNode);
 179 |         ambientTraffic.cleanup(stageNode);
 180 |         if (effects != null) {
 181 |             effects.cleanup(stageNode);
 182 |         }
 183 | 
 184 |         this.activePreset = preset;
 185 |         // POO : polymorphisme — Theme bascule dynamiquement entre GardenTheme et TownTheme
 186 |         this.currentTheme = preset.town ? new TownTheme(modelCatalog) : new GardenTheme(modelCatalog);
 187 |         this.currentTheme.apply(stageNode, assetManager, viewPort, preset.seed, quality);
 188 | 
 189 |         sky.attach(stageNode, assetManager, viewPort, preset.town, currentTheme.horizonColor());
 190 |         basicLights.attach(stageNode, currentTheme.sunColor());
 191 |         if (preset.town) {
 192 |             ambientTraffic.attach(stageNode);
 193 |         }
 194 |         this.effects = new Effects(assetManager, quality);
 195 |         this.effects.attach(stageNode);
 196 |         refreshHudText();
 197 |     }
```
```java
 199 |     private void refreshHudText() {
 200 |         if (hudText == null) {
 201 |             return;
 202 |         }
 203 |         hudText.setText(activePreset.label + "  |  Qualite : " + quality.name() + "\n"
 204 |                 + "[1] Jardin   [2] Ville   [3] Ville coucher de soleil   [T] Suivant   [Q] Qualite\n"
 205 |                 + "Clic droit + glisser bas : voir le ciel   |   [C] Vue basse ciel   |   [V] Vue dessus   |   Molette : zoom");
 206 |     }
```
```java
 208 |     @Override
 209 |     public void onAction(String name, boolean isPressed, float tpf) {
 210 |         if (!isPressed) {
 211 |             return;
 212 |         }
 213 |         if (MAP_GARDEN.equals(name)) {
 214 |             applyPreset(WorldPreset.GARDEN);
 215 |         } else if (MAP_TOWN_DAY.equals(name)) {
 216 |             applyPreset(WorldPreset.TOWN_DAY);
 217 |         } else if (MAP_TOWN_SUNSET.equals(name)) {
 218 |             applyPreset(WorldPreset.TOWN_SUNSET);
 219 |         } else if (MAP_NEXT_WORLD.equals(name)) {
 220 |             applyPreset(activePreset.next());
 221 |         } else if (MAP_CYCLE_QUALITY.equals(name)) {
 222 |             Quality[] all = Quality.values();
 223 |             this.quality = all[(quality.ordinal() + 1) % all.length];
 224 |             applyPreset(activePreset);
 225 |         }
 226 |     }
```
```java
 228 |     @Override
 229 |     public void simpleUpdate(float tpf) {
 230 |         if (cameraController != null) {
 231 |             cameraController.update(tpf);
 232 |         }
 233 |         if (effects != null) {
 234 |             effects.update(tpf);
 235 |         }
 236 |     }
```
```java
 238 |     @Override
 239 |     public void destroy() {
 240 |         if (cameraController != null) {
 241 |             cameraController.cleanup(this);
 242 |         }
 243 |         if (vehicleSelector != null) {
 244 |             vehicleSelector.cleanup();
 245 |         }
 246 |         super.destroy();
 247 |     }
```
- **Touches interactives dans l'aperçu :** `1` (Jardin), `2` (Ville après-midi), `3` (Ville coucher de soleil), `T` (suivant), `Q` (qualité `LOW`/`MEDIUM`/`HIGH`), `C` (vue basse vers le ciel), `V` (vue du dessus).

> **À retenir**  
> Tous nos fichiers restent courts, spécialisés et respectent strictement les 4 règles d'architecture du cahier des charges, tout en restant testables visuellement de façon autonome via `.\tools\preview.bat`.


---

# 6. Le design de la map expliqué

> **Résumé du chapitre (3 lignes)**  
> Notre décor est structuré comme un environnement réel, ordonné et sans aucune zone vide jusqu'à l'horizon.  
> Le parking et ses promenades utilisent les pavés PBR (`paving_*`), tandis que la Ville forme un vrai quadrillage de rues où circule le trafic.  
> Le centrage des modèles (`centerAndGround`) et le regroupement `BatchNode` assurent réalisme architectural et ≥ 30 FPS.

## 6.1 Intention artistique et composition
- **Le parking est le héros :** au centre exact `(0, 0, 0)`, dallé avec les textures PBR `paving_albedo` / `paving_normal` et des lignes fines par case pour rester immédiatement lisible.
- **Guidage du regard vers la sortie :** l'ouverture Est sur la ligne 2 (`EXIT_ROW = 2`) se prolonge directement par une allée de pavés bordée d'arbres (Jardin) ou par une voie d'accès pavée vers le boulevard Est protégée par feu tricolore et panneau (Ville).
- **Zéro surface vide :** terrain continu `340 × 340` unités relié au ciel HDRI 360° (`Sky.java`) et quadrillage dense de décors ordonnés dans toutes les directions (utile notamment lorsque le joueur baisse la caméra avec `C` pour admirer le ciel).

## 6.2 Structure ordonnée des deux mondes

| Zone | Monde 1 : Jardin (`GardenTheme`) | Monde 2 : Petite Ville (`TownTheme`) | Rôle visuel |
|---|---|---|---|
| **Plateau & parvis** | Pavés PBR (`BoardNode` + `GardenCentralPlaza`), bordures de fleurs et haies régulières | Pavés PBR (`BoardNode` + `TownCentralParkingPlaza`), murets continus `wall_low`, dalles `sidewalk` | Met en valeur le parking 6×6 tout en prolongeant la matière |
| **Promenade / Boulevard** | Boucle de promenade en pavés (`±12,5 m`), 8 bancs face aux allées, 4 rocailles d'angle | Réseau modulaire de routes (`road_straight` + `road_crossing`, pas `8,454 m`) et trafic 2 sens (`±17,9 m` / `±15,9 m`) | Circulation réelle sur la chaussée et circulation piétonne |
| **Plan moyen (`18–36 m`)** | 4 avenues cardinales arborées + 4 grands parterres gazonnés avec `tree_oak_1` au centre | 4 grands îlots et 4 îlots d'angle pavés avec `house_1..6` alignés face aux rues (`resolveFacingCenterAngle`) | Quartier ou parc lisible à échelle humaine |
| **Couronnes & horizon (`36–122 m`)** | Anneau en pavés à `±36 m` et rideaux réguliers de `tree_pine_1` / `tree_oak_2` jusqu'à `122 m` | Deuxième/troisième couronne d'îlots urbains pavés et skyline d'immeubles jusqu'à `110 m` | Aucune coupure visible entre le sol et le ciel |

## 6.3 Centrage glTF, graine `seed` et `BatchNode`
- **`centerAndGround` (`ModelCatalog`) :** annule les décalages d'origine internes des fichiers `.glb` (`house_1..6`, `road_*`, `wall_low`) pour que chaque route et chaque maison s'aligne au millimètre sur la grille `8,454 m`.
- **`BatchNode` (`DecorScatter.placeExact` + `finalizeBatch`) :** regroupe des centaines de géométries statiques par matériau en quelques lots OpenGL (tout en limitant `tree_oak_1.glb`, 42 103 triangles, aux 4 chênes centraux des parterres).

## 6.4 Ce que le décor attend du Membre B (`Lighting`, `PostFx`)
1. `BasicLights.java` est provisoire (`TODO(B)`) : le Membre B ajoutera les ombres portées (`DirectionalLightShadowRenderer`) et le post-traitement (SSAO/bloom/brume douce) dans `scene/Lighting.java` et `scene/PostFx.java`.
2. Notre interface `Theme` expose déjà `sunColor()` et `horizonColor()` pour que la lumière finale du Membre B s'adapte automatiquement au Jardin, à la Ville et au coucher de soleil (niveaux 18–20).

> **À retenir**  
> L'agencement structuré (allées et parterres en Jardin ; îlots pavés, carrefours et rues avec trafic dans les deux sens en Ville) remplace la dispersion aléatoire par des mondes crédibles et complets.


---

# 7. La caméra expliquée (`CameraController`)

> **Résumé du chapitre (3 lignes)**  
> Notre caméra orbite librement autour du centre `(0, 0.9, 0)` du parking grâce aux coordonnées sphériques.  
> Des bornes mathématiques empêchent de passer sous le sol tout en autorisant de descendre à hauteur de rue pour admirer le ciel HDRI.  
> Un amortissement linéaire rend chaque mouvement souris, clavier et molette fluide.

## 7.1 Coordonnées sphériques et vue basse vers le ciel
La caméra utilise un pivot central `target = (0, 0.9, 0)` et trois variables d'état privées :
- **`yaw`** (angle horizontal autour de l'axe vertical `Y`, normalisé dans `[-π, π]`)
- **`pitch`** (inclinaison verticale en radians, de `-18°` à `+82°`)
- **`distance`** (éloignement depuis le centre, entre `6` et `46` unités)

Dans `CameraController.applyCameraTransform()`, tant que `pitch >= 4°` (`HORIZON_PITCH_RAD`), la caméra orbite normalement autour de `target`. Quand le joueur descend sous `4°` (clic droit glissé vers le bas, `PageDown` ou bascule **`C`**), `orbitPitch` se bloque à `4°` pour garder la caméra au-dessus du sol, tandis que le point visé `lookPoint.y` remonte proportionnellement pour incliner le regard vers les façades, les arbres et le ciel.

## 7.2 Pourquoi il est impossible de passer sous le sol
Trois protections cumulées garantissent la robustesse :
1. **`pitch` borné entre `-18°` et `82°`** (`CAM_MIN_PITCH_DEG`, `CAM_MAX_PITCH_DEG`) — sauf exception volontaire de la touche `V` qui place temporairement le plafond à `89°` (`CAM_TOP_PITCH_DEG`).
2. **`distance` bornée entre `6` et `46` unités** (`CAM_MIN_DIST`, `CAM_MAX_DIST`).
3. **Filet absolu `y = Math.max(y, Constants.CAM_MIN_HEIGHT)` (`0.75f`)** appliqué juste avant `camera.setLocation(...)` : la caméra ne peut jamais descendre sous le niveau de la route.

## 7.3 Raccourcis, amortissement et captures
Au clic droit, à la molette ou avec `PageUp`/`PageDown`/`C`/`V`, l'utilisateur modifie uniquement `targetYaw`, `targetPitch` et `targetDistance`. À chaque frame, `update(tpf)` rapproche doucement les vraies variables avec `FastMath.interpolateLinear(...)`, et la touche `F12` déclenche `ScreenshotAppState` vers `docs/captures/camera/`.

> **À retenir**  
> Dissocier `orbitPitch` du point visé `lookPoint` permet à la fois une vue aérienne de jeu (`38°–89°`) et une contre-plongée vers le ciel (`-18°`) sans jamais traverser le sol.


---

# 8. La conduite expliquée (`InputMapper` + `VehicleDriveControl`)

> **Résumé du chapitre (3 lignes)**  
> La conduite suit une machine à 3 états explicites : `IDLE`, `DRIVING` et `SNAPPING`.  
> Pendant qu'une touche est maintenue, seule la position visuelle 3D bouge, bornée par une copie de `Board`.  
> Au relâchement, la voiture s'aimante sur la case la plus proche puis valide un seul coup auprès de `GameSession`.

## 8.1 Machine à états de `VehicleDriveControl`

```text
          startDrive(bon axe + >= 1 case libre)
   +-------------------------------------------------+
   |                                                 v
[ IDLE ]                                         [ DRIVING ]
   ^                                                 |
   |  distance < 0.01                                | stopDrive() (relâchement)
   |  + 1 seul appel GameSession.tryMove             v
   +-------------------------------------------- [ SNAPPING ]
```

*Cas particulier (R3)* : si le joueur appuie perpendiculairement à l'axe du véhicule (ou face à un mur), l'état reste `IDLE` et `updateWrongAxisShake(tpf)` fait osciller brièvement `modelRoot` sans rien déplacer.

## 8.2 Pourquoi la position reste visuelle jusqu'au relâchement
D'après la règle D-01 du cahier des charges, **pousser une voiture de 1, 2 ou 3 cases d'un seul geste = 1 seul coup**.  
Si nous appelions `GameSession.tryMove` à chaque case traversée pendant que la touche reste enfoncée, le joueur consommerait 3 coups au lieu d'1 seul et le compteur divergerait du solveur BFS !  
C'est pourquoi :
1. `computeFreeStepsFromBoard(dir)` simule le glissement sur `board.copy()` pour obtenir la borne légale exacte.
2. `DRIVING` fait glisser `VehicleNode` visuellement dans cet intervalle sans modifier le `Board` réel.
3. `SNAPPING` arrondit à la case entière la plus proche (`Math.round`), anime le calage, puis `GameState` appelle `gameSession.tryMove(vehicle, direction)` **exactement une fois**.

> **À retenir**  
> L'interface 3D anime de façon fluide et continue, mais la logique du jeu reste discrète (`6×6`), validée uniquement par `Board` et comptée coup par coup.


---

# 9. Lexique technique et index des classes

> **Résumé du chapitre (3 lignes)**  
> Ce chapitre rassemble tous les mots techniques employés dans le module 3D, définis en une phrase simple.  
> Il sert aussi d'index rapide pour retrouver dans quel fichier se trouve chaque classe du Membre C.  
> Idéal pour réviser les définitions avant l'oral de soutenance.

## 9.1 Lexique en une ligne

| Terme | Définition simple |
|---|---|
| **AppState (`BaseAppState`)** | Module autonome représentant un écran ou état du jeu dans jMonkeyEngine. |
| **AssetManager** | Service jME qui charge et met en cache modèles `.glb`, textures et matériaux depuis `assets/`. |
| **BatchNode** | Nœud jME fusionnant plusieurs maillages statiques pour accélérer le rendu GPU. |
| **BoundingBox** | Boîte englobante alignée sur les axes servant à mesurer largeur, hauteur et longueur d'un modèle 3D. |
| **Control (`AbstractControl`)** | Comportement attaché à un objet 3D et exécuté automatiquement à chaque image. |
| **Direction / Orientation** | Énums du Membre A décrivant le sens (`UP/DOWN/LEFT/RIGHT`) et l'axe (`HORIZONTAL/VERTICAL`). |
| **Draw call** | Ordre d'affichage envoyé du CPU vers la carte graphique pour dessiner un maillage. |
| **EquirectMap / HDRI** | Texture panoramique à grande gamme dynamique projetée à 360° pour former le ciel. |
| **FadeFilter** | Filtre de post-traitement assombrissant progressivement l'image (fondu de sortie). |
| **glTF / GLB** | Standard 3D moderne embarquant géométries et textures PBR dans un fichier binaire unique. |
| **InputManager** | Gestionnaire jME reliant touches/souris (`Trigger`) aux écouteurs (`ActionListener`, `AnalogListener`). |
| **MotionPath / MotionEvent** | Courbe 3D de points de passage et contrôleur faisant voyager un objet dessus. |
| **Node / Spatial / Geometry** | Hiérarchie du graphe de scène : `Spatial` est la base, `Node` regroupe, `Geometry` affiche un `Mesh`. |
| **ParticleEmitter** | Générateur de particules animées (ici la fumée d'échappement). |
| **PBR (*Physically Based Rendering*)** | Modèle de matériau réaliste combinant couleur (`albedo`), relief (`normal`) et rugosité (`rough`). |
| **Picking (`Ray`)** | Lancer de rayon invisible depuis la souris pour savoir quel objet 3D est cliqué. |
| **Pitch / Yaw** | Angles sphériques de la caméra : inclinaison verticale (`pitch`) et rotation horizontale (`yaw`). |
| **tpf (*Time Per Frame*)** | Temps écoulé en secondes entre deux images successives (~`0.016 s` à 60 FPS). |

## 9.2 Index des 23 fichiers Java du Membre C

| Package | Fichier | Tâche | Chapitre |
|---|---|---|---|
| `(racine)` | `Main.java` | T4.1 | §5.2 |
| `util` | `Constants.java` | T4.1 | §5.1 |
| `app` | `GameState.java`, `WorldPreviewApp.java` | T4.1, T4.4, T4.8, T4.9, Aperçu C | §5.21–5.22 |
| `scene` | `BoardNode.java`, `VehicleNode.java`, `VehicleFactory.java` | T4.2, T4.3, T7.1 | §5.3–5.5 |
| `scene` | `ModelCatalog.java`, `Sky.java`, `BasicLights.java` | T7.1, Ajouts C | §5.12–5.14 |
| `scene` | `Quality.java`, `Theme.java`, `DecorScatter.java`, `GardenTheme.java`, `TownTheme.java` | T7.2, T7.3 | §5.15–5.18 |
| `scene` | `AmbientTraffic.java`, `Effects.java` | T7.5, T7.6 | §5.19–5.20 |
| `control` | `CameraController.java`, `VehicleSelector.java`, `KeyLayout.java`, `InputMapper.java`, `VehicleDriveControl.java` | T4.5, T4.6, T4.7 | §5.6–5.10 |
| `cutscene` | `ExitCutscene.java` | T5.2 | §5.11 |

> **À retenir**  
> Aucun terme technique du code n'est laissé sans explication : ce lexique couvre l'ensemble du vocabulaire POO et 3D du module.


---

# 10. Questions probables de soutenance (avec réponses courtes)

> **Résumé du chapitre (3 lignes)**  
> Ce chapitre rassemble les 10 questions que posent le plus souvent les enseignants sur une partie 3D en POO.  
> Chaque réponse est courte, directe et cite exactement la classe concernée de notre projet.  
> Relisez-le 10 minutes avant votre passage oral.

1. **Pourquoi avoir choisi jMonkeyEngine au lieu de JavaFX 3D ?**  
   jME intègre nativement le chargement `.glb` (glTF), `SkyFactory` pour le ciel HDRI, le picking par `Ray`, `MotionPath`, `ParticleEmitter` et `BatchNode`, alors que JavaFX 3D oblige à tout coder à la main sans chargeur glTF intégré.
2. **Pourquoi `VehicleDriveControl` étend-il `AbstractControl` ?**  
   Un `Control` jME s'attache directement à un `VehicleNode` et reçoit automatiquement `controlUpdate(tpf)` à chaque frame ; cela encapsule l'état (`IDLE`, `DRIVING`, `SNAPPING`) de chaque véhicule hors de `GameState`.
3. **Pourquoi utiliser une interface `Theme` plutôt qu'un simple `if (isTown)` ?**  
   Le polymorphisme via `Theme` (`GardenTheme`, `TownTheme`) permet à `GameState` d'appliquer et nettoyer n'importe quel décor sans connaître ses détails, et d'ajouter un nouveau monde sans modifier `GameState`.
4. **Comment la caméra évite-t-elle de passer sous le sol tout en laissant voir le ciel ?**  
   Trois verrouillages combinés dans `CameraController` : `pitch` borné `[-18°, 82°]` (ou `89°` sur touche `V`), `distance` bornée `[6, 46]`, et plancher mathématique `y = Math.max(y, Constants.CAM_MIN_HEIGHT)` (`0.75f`). Sous `4°`, `orbitPitch` reste au-dessus du sol pendant que `lookAt` s'incline vers le ciel.
5. **Comment un coup est-il compté lors du maintien d'une flèche ?**  
   Tant que la touche reste appuyée, seul le visuel glisse dans l'intervalle autorisé par `Board.copy()`. Au relâchement (`SNAPPING -> IDLE`), `GameState` appelle `GameSession.tryMove(...)` **une seule fois** (règle D-01).
6. **Pourquoi la logique (`model/`) n'importe-t-elle jamais jMonkeyEngine ?**  
   Pour respecter la séparation des responsabilités : le solveur BFS (`solver/`), le serveur ou JUnit doivent pouvoir exécuter `Board` et `GameSession` sans fenêtre graphique ni dépendance OpenGL.
7. **Comment fonctionnent les flèches quand le joueur tourne la caméra à 180° ?**  
   `InputMapper.toBoardDirection` lit `cameraController.getYaw()`, l'arrondit au quadrant de `90°` le plus proche et projette la direction écran (ex. « haut écran ») vers la `Direction` logique correspondante.
8. **Que se passe-t-il si un fichier `.glb` ou une texture manque au lancement ?**  
   `ModelCatalog` et `Sky` encadrent le chargement d'un bloc `try/catch`, journalisent un `Logger.warning` et affichent une boîte de secours nommée `*_placeholder` sans jamais faire planter le jeu.
9. **Comment gardez-vous plus de 30 FPS avec des centaines d'arbres et maisons ?**  
   `ModelCatalog` met les modèles en cache puis les `.clone()`, `DecorScatter` fusionne les géométries statiques avec `BatchNode.batch()`, `tree_oak_1.glb` (42k tris) est limité aux 4 chênes centraux des parterres et `Quality` ajuste la densité.
10. **Comment garantissez-vous qu'enchaîner 10 stages ne provoque aucune fuite mémoire ?**  
    `GameState.cleanup()` retire explicitement tous les mappings d'`InputManager`, détache `ScreenshotAppState`, les `MotionEvent`, `FilterPostProcessor`, lumières (`BasicLights`, `Effects`), ciel (`Sky`), thème et vide `stageNode`.

> **À retenir**  
> Montrez au jury que chaque contrainte du jeu (caméra, compteur, FPS, propreté mémoire, collaboration A/B/C) possède une réponse technique précise dans votre code.


---

# 11. Annexes (contrats A/B, assets et génération)

> **Résumé du chapitre (3 lignes)**  
> Cette annexe liste exactement les classes des Membres A et B dont dépend le module 3D pour compiler.  
> Elle récapitule les assets utilisés, les commandes Gradle et la commande Python pour régénérer ce guide.  
> Elle sert de fiche de référence rapide lors de l'intégration finale entre les 3 membres.

## 11.1 Classes de A et B requises par le Membre C (état de compilation)

À ce stade, les packages `model/`, `io/` et `audio/` étant encore vides sur le dépôt local, `./gradlew compileJava` signale les éléments suivants à livrer par A et B :

| Membre | Package / Classe | Méthodes / Attributs utilisés par le Membre C |
|---|---|---|
| **A** | `model.Orientation` | `enum { HORIZONTAL, VERTICAL }` |
| **A** | `model.Direction` | `enum { UP, DOWN, LEFT, RIGHT }` |
| **A** | `model.Position` | `record Position(int row, int col)` → `row()`, `col()` |
| **A** | `model.Vehicle` (+ `Car`, `Truck`, `TargetCar`) | `char getId()`, `getRow()`, `getCol()`, `getOrientation()`, `getLength()`, `isTarget()`, `getCells()`, `moveBy(int)` |
| **A** | `model.Board` | `getVehicleById(char)`, `getMinDelta(Vehicle)`, `getMaxDelta(Vehicle)`, `canMove(char, int)`, `applyMove(Move)`, `legalMoves()`, `isSolved()`, `copy()`, `fromGridString(String)`, `getVehicles()` |
| **A** | `model.World` | `enum { GARDEN, TOWN }` |
| **A** | `model.Level` | `id`, `name`, `world`, `board`, `star3Seconds`, `star2Seconds` |
| **A** | `model.GameSession` | `GameSession(Level)`, `tryMove(Vehicle, Direction)`, `startTimer()`, `getElapsedTime()`, `checkVictory()`, `addListener(GameListener)` |
| **A** | `model.GameListener` | `onMove()`, `onVictory()` |
| **A** | `io.LevelParser` | `LevelParser.parse(String path)` retournant un `Level` |
| **B** | `audio.SoundManager` | Sons (`engine_start`, `brake`, `bump`, `win` — repérés `TODO(B)`) |
| **B** | `scene.Lighting` / `PostFx` | Remplacent `BasicLights` (repère `TODO(B)`) |

## 11.2 Assets utilisés et placeholders éventuels (`docs/ASSETS.md`)
- **Véhicules (`assets/Models/cars/`) :** `car_red.glb` (cible), `car_01..10.glb`, `truck_01..04.glb` (12 000 tris max, axe avant `+Z`).
- **Nature & Ville (`assets/Models/nature/`, `town/`) :** chênes, sapins, buissons, fleurs, rochers, bancs, maisons (`scale = 0.01f`), routes, feu, panneau.
- **Textures & Effets :** `Textures/ground/paving_*.jpg`, `Textures/sky/garden_day.hdr`, `Textures/fx/smoke.png` (générée par `tools/generate_smoke.py`).
- **Placeholders documentés (`TODO(asset)`) :** sol herbeux du Jardin (`GardenMeadowGround`), fond urbain hors pavés (`TownCityGround`) et ciel `town_afternoon.hdr` (repli sur `garden_day.hdr`) en attendant les textures listées dans `docs/ASSETS_MANQUANTS.md` ; les lampadaires de `TownTheme` utilisent un assemblage géométrique léger tant que `lamp.glb` manque.

## 11.3 Commandes utiles (aperçu autonome, build et régénération du PDF)
```powershell
# Lancer UNIQUEMENT l'aperçu 3D des 2 mondes (sans attendre Membre A/B, force JDK 21)
.\tools\preview.bat
# ou directement :
$env:JAVA_HOME = 'C:\Users\LEGION\.jdks\openjdk-21.0.2'; .\gradlew.bat run -Ppreview

# Compiler tout le projet (dès que A et B ont livré model/ et io/)
.\gradlew.bat build

# Lancer l'application complète via Main.java (après livraison de A et B)
.\gradlew.bat run

# Régénérer la texture de fumée si besoin
python tools/generate_smoke.py

# Régénérer docs/GUIDE_MEMBRE_C.md et docs/GUIDE_MEMBRE_C.pdf depuis le vrai code
python tools/build_guide_c.py
```

> **À retenir**  
> Ne jamais modifier `model/`, `solver/`, `io/` ou `db/` depuis le module C : toute l'intégration se fait uniquement sur ces contrats publics.
