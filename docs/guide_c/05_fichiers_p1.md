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
{{code: util/Constants.java#constructor}}
- **Cette ligne fait… parce que…** `private Constants() {}` empêche tout développeur d'écrire `new Constants()`, car cette classe ne possède pas d'état propre (uniquement des constantes partagées).

{{code: util/Constants.java#fields}}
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
{{code: Main.java#imports}}

| Import | Pourquoi |
|---|---|
| `com.jme3.app.SimpleApplication` | Classe mère jME gérant fenêtre, boucle de rendu 60 FPS et graphe de scène. |
| `com.jme3.system.AppSettings` | Objet de configuration (titre, résolution, anti-aliasing). |
| `ma.estk.gridlock3d.app.GameState` | Notre état de jeu principal attaché au démarrage. |
| `ma.estk.gridlock3d.util.Constants` | Fournit titre, dimensions 1600×900, `MSAA_SAMPLES` et `DEBUG_MODE`. |

{{code: Main.java#main}}
- **Ligne `new AppSettings(true)` :** crée les paramètres par défaut d'OpenGL/LWJGL.
- **Ligne `settings.setSamples(Constants.MSAA_SAMPLES)` :** active l'anti-aliasing ×4 pour lisser les bords des voitures et bâtiments.
- **Ligne `app.setShowSettings(false)` :** saute l'écran gris de configuration jME pour ouvrir directement le jeu.

{{code: Main.java#simpleInitApp}}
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
{{code: scene/BoardNode.java#imports}}

| Import | Pourquoi |
|---|---|
| `AssetManager`, `Material`, `ColorRGBA` | Créer les matériaux colorés des dalles et murets. |
| `Vector3f` | Retourner des coordonnées 3D `(x, y, z)` centrées sur l'origine. |
| `Node`, `Geometry`, `Box` | Construire l'arbre de géométries parallélépipèdes du plateau. |
| `Constants` | Lire `BOARD_SIZE`, `CELL`, `EXIT_ROW`, `WALL_HEIGHT`, `WALL_THICKNESS`. |

{{code: scene/BoardNode.java#fields}}
Toutes les couleurs sont `private static final` : elles appartiennent à la classe, ne varient jamais et ne polluent pas l'API publique.

### Constructeur, matériaux pavés et helpers de coordonnées
{{code: scene/BoardNode.java#constructor}}
Le constructeur appelle 4 sous-méthodes courtes pour garder un code lisible.

{{code: scene/BoardNode.java#createPavingMaterial}}
{{code: scene/BoardNode.java#createTiledPavingSurface}}
- **`createTiledPavingSurface` :** crée un `Quad` dont les coordonnées UV sont multipliées selon `tileMeters`, ce qui évite d'étirer les pavés PBR quelle que soit la surface (parking, parvis, allée ou îlot urbain).

{{code: scene/BoardNode.java#cellCenter}}
- **`halfOffset = (6 - 1) / 2.0f = 2.5f` :** décale les indices `[0..5]` autour de `0` pour centrer tout le parking sur `(0, 0, 0)`.
- **`x = (col - 2.5f) * CELL` :** la colonne `col` augmente vers l'Est (`+X`).
- **`z = (row - 2.5f) * CELL` :** la ligne `row` augmente vers le Sud (`+Z`).

{{code: scene/BoardNode.java#vehicleCenter}}
- Calcule le milieu exact d'un véhicule occupant `length` cases (2 ou 3) selon son axe : un véhicule horizontal s'étale en colonnes, un vertical en lignes.

### Construction des pavés, lignes des places, murs et sortie
{{code: scene/BoardNode.java#buildFloor}}
{{code: scene/BoardNode.java#buildGridLines}}
{{code: scene/BoardNode.java#buildWalls}}
{{code: scene/BoardNode.java#buildEastSplitWall}}
{{code: scene/BoardNode.java#buildExitMarker}}
{{code: scene/BoardNode.java#attachWall}}
{{code: scene/BoardNode.java#createLitColor}}
{{code: scene/BoardNode.java#createUnshadedColor}}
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
{{code: scene/VehicleNode.java#imports}}
{{code: scene/VehicleNode.java#fields}}

| Attribut | Type | Rôle | Pourquoi privé / final |
|---|---|---|---|
| `vehicleId` | `String` | Identifiant du véhicule (`"R"`, `"A"`…) | Immuable après création |
| `length` | `int` | Taille en cases (`2` ou `3`) | Ne change jamais |
| `horizontal` | `boolean` | Vrai si orienté Est-Ouest | L'axe d'un véhicule est fixe |
| `target` | `boolean` | Vrai si c'est la voiture rouge cible | Évite tout `instanceof` côté vue |
| `modelRoot` | `Node` | Contient le `.glb` ou la boîte | Permet secousse/tangage sans bouger le halo |
| `selectionHalo` | `Geometry` | Cadre cyan au sol | Visibilité contrôlée uniquement par `setSelected` |

{{code: scene/VehicleNode.java#constructor}}
{{code: scene/VehicleNode.java#buildSelectionHalo}}
- **`selectionHalo.setCullHint(CullHint.Always)` :** masque le halo au départ sans le détacher du graphe, ce qui rend son affichage instantané.

### Méthodes publiques
{{code: scene/VehicleNode.java#setSelected}}
{{code: scene/VehicleNode.java#getVehicleId}}
{{code: scene/VehicleNode.java#getLength}}
{{code: scene/VehicleNode.java#isHorizontal}}
{{code: scene/VehicleNode.java#isTarget}}
{{code: scene/VehicleNode.java#getModelRoot}}

- **Piège classique :** Secouer directement `VehicleNode` au lieu de `modelRoot` déplacerait aussi le halo de sélection au sol.
- **Comment le voir à l'écran :** Cliquer sur une voiture fait apparaître un rectangle lumineux cyan exactement sous son châssis.

---

## 5.5 `scene/VehicleFactory.java` (T4.3 & T7.1)

- **Rôle :** Fabriquer et positionner automatiquement un `VehicleNode` prêt à l'emploi à partir d'un objet `Vehicle` de Membre A.
- **Pourquoi ce fichier existe :** Centraliser en un seul point le choix du modèle (`car_red.glb`, `car_01..10.glb`, `truck_01..04.glb` ou boîte colorée), sa mise à l'échelle et sa rotation `+90°` si horizontal.
- **Package / Couche :** `ma.estk.gridlock3d.scene` (pont fabrique vers `model.Vehicle`).
- **Concept(s) POO illustré(s) :** Patron Fabrique (*Factory*), composition avec `ModelCatalog`.

### Imports, attributs et constructeurs
{{code: scene/VehicleFactory.java#imports}}
{{code: scene/VehicleFactory.java#fields}}
{{code: scene/VehicleFactory.java#constructor}}

### Méthodes `create` et `createBoxFallback`
{{code: scene/VehicleFactory.java#create}}
- **`useRealModels ? catalog.loadVehicle(...) : createBoxFallback(...)` :** permet de basculer facilement entre le mode prototype « boîtes » (P4) et les vrais `.glb` (P7).
- **`BoardNode.vehicleCenter(...)` :** place exactement le centre du véhicule à cheval sur ses 2 ou 3 cases.
- **`fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_Y)` :** comme tous nos `.glb` pointent vers `+Z`, une rotation de `+90°` autour de `Y` aligne l'avant `+Z` vers `+X` (Est, face à la sortie !).

{{code: scene/VehicleFactory.java#createBoxFallback}}

- **Piège classique :** Inverser `+HALF_PI` et `-HALF_PI` ferait regarder la voiture rouge vers le mur Ouest au lieu de la sortie Est.
- **Comment le voir à l'écran :** Tous les véhicules s'alignent proprement dans leurs cases ; la voiture cible rouge est tournée face à la sortie Est.

---

## 5.6 `control/CameraController.java` (T4.5)

- **Rôle :** Piloter la caméra orbitale autour du parking (clic droit + souris, molette pour zoom, `V` vue du dessus, travelling d'intro 2 s, captures `F12`), avec bornes anti-sous-sol garanties.
- **Pourquoi ce fichier existe :** Offrir une vue agréable et incassable à 360° à la place de `flyCam`.
- **Package / Couche :** `ma.estk.gridlock3d.control`.
- **Concept(s) POO illustré(s) :** Encapsulation forte (cibles privées `targetYaw/Pitch/Distance`, accesseur contrôlé `getYaw()`), interfaces d'écoute `ActionListener` et `AnalogListener`.

### Imports, attributs et constructeur
{{code: control/CameraController.java#imports}}
{{code: control/CameraController.java#fields}}
{{code: control/CameraController.java#constructor}}
{{code: control/CameraController.java#resetToDefault}}
{{code: control/CameraController.java#registerInputs}}
{{code: control/CameraController.java#setupScreenshots}}
- **`app.getFlyByCamera().setEnabled(false)` :** garantit qu'aucune caméra parasite ne déplace la vue.
- **`resetToDefault()` :** démarre légèrement décalé (`yaw - 0.6f`, `distance + 4f`) pour produire automatiquement un travelling d'accueil fluide de 2 secondes vers la vue optimale.

### Boucle par frame et sécurité anti-passage sous le sol
{{code: control/CameraController.java#update}}
{{code: control/CameraController.java#applyCameraTransform}}
- **`FastMath.clamp(pitch, minPitch, maxPitch)` :** autorise l'inclinaison de `-18°` (vue basse vers le ciel) à `82°` (ou `89°` si `topViewActive` via touche `V`).
- **`orbitPitch = Math.max(pitch, HORIZON_PITCH_RAD)` :** quand le joueur descend sous `4°`, la caméra reste à hauteur de rue et incline son point visé (`lookAt`) vers le haut pour admirer le ciel HDRI sans passer sous le terrain.
- **`y = Math.max(y, Constants.CAM_MIN_HEIGHT)` :** filet de sécurité mathématique absolu ; la caméra reste toujours au moins à `0.75` unité au-dessus du sol.

{{code: control/CameraController.java#interpolateAngle}}
{{code: control/CameraController.java#normalizeAngle}}
- **`normalizeAngle` :** ramène toujours `yaw` dans `[-π, π]` pour éviter tout « grand tour » à 360° lors de l'interpolation entre `+179°` et `-179°`.

### Événements souris/clavier, vue dessus et nettoyage
{{code: control/CameraController.java#onAction}}
{{code: control/CameraController.java#toggleTopView}}
{{code: control/CameraController.java#toggleSkyView}}
{{code: control/CameraController.java#onAnalog}}
{{code: control/CameraController.java#handleOrbitAnalog}}
{{code: control/CameraController.java#setPoseImmediate}}
{{code: control/CameraController.java#captureScreenshot}}
{{code: control/CameraController.java#getYaw}}
{{code: control/CameraController.java#setEnabled}}
{{code: control/CameraController.java#isIntroPlaying}}
{{code: control/CameraController.java#cleanup}}

- **Piège classique :** Oublier de détacher `ScreenshotAppState` ou les mappings dans `cleanup` provoque des collisions de touches ou fuites mémoire au changement de niveau.
- **Comment le voir à l'écran :** Maintenir le clic droit et glisser vers le bas (ou appuyer sur `C` / `PageDown`) fait descendre la caméra à hauteur de voiture pour admirer le ciel et les façades sans jamais passer sous le sol ; la molette zoome ; `V` bascule vers la vue du dessus.

> **À retenir**  
> Le socle (`Constants`, `Main`, `BoardNode`, `VehicleNode`, `VehicleFactory`, `CameraController`) met en place toute la géométrie et une caméra incassable avant même d'ajouter les entrées de conduite.
