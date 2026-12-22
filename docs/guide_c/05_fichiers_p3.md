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
{{code: scene/ModelCatalog.java#imports}}
{{code: scene/ModelCatalog.java#fields}}
{{code: scene/ModelCatalog.java#constructor}}

### Chargement mis en cache et normalisation par `BoundingBox`
{{code: scene/ModelCatalog.java#loadNormalizedByHeight}}
{{code: scene/ModelCatalog.java#loadWithScale}}
{{code: scene/ModelCatalog.java#loadVehicle}}
{{code: scene/ModelCatalog.java#pickVehicleFile}}
{{code: scene/ModelCatalog.java#buildVehiclePrototype}}
- **`prototype.clone()` :** duplique très rapidement le modèle déjà préparé sans recharger les textures depuis le disque.
- **`BoundingBox` :** mesure l'encombrement réel du modèle `.glb` puis calcule le facteur d'échelle pour que la voiture mesure exactement `(longueur * CELL - marge) * 0.90`.

### Phares émissifs et gestion d'erreur sans plantage
{{code: scene/ModelCatalog.java#attachVehicleLights}}
{{code: scene/ModelCatalog.java#createLightSphere}}
{{code: scene/ModelCatalog.java#tryLoadAndScaleByHeight}}
{{code: scene/ModelCatalog.java#tryLoadRaw}}
{{code: scene/ModelCatalog.java#centerAndGround}}
{{code: scene/ModelCatalog.java#createFallbackBox}}
{{code: scene/ModelCatalog.java#clear}}
- **`centerAndGround` :** certains modèles `.glb` exportés depuis Blender ont un pivot décalé de plusieurs mètres ; cette méthode recentre chaque maillage en `(0, 0, 0)` avec sa base collée exactement à `minY = 0`.

- **Piège classique :** Retourner directement l'instance du cache au lieu de `.clone()` déplacerait le même objet unique d'une position à une autre !
- **Comment le voir à l'écran :** Les voitures rétro `.glb` remplies dans `assets/Models/cars/` remplacent les boîtes colorées, avec phares jaunes devant (`+Z`) et feux rouges derrière (`-Z`).

---

## 5.13 `scene/Sky.java` (Ajout C)

- **Rôle :** Charger le ciel HDRI équirectangulaire (`garden_day.hdr`, ou `town_afternoon.hdr` s'il existe) et colorer l'horizon pour fondre le sol lointain.
- **Pourquoi ce fichier existe :** Éviter un ciel uni plat ou une « boîte » de ciel visible quand on tourne à 360°.
- **Package / Couche :** `ma.estk.gridlock3d.scene`.

{{code: scene/Sky.java#imports}}
{{code: scene/Sky.java#fields}}
{{code: scene/Sky.java#attach}}
{{code: scene/Sky.java#resolveHdrPath}}
{{code: scene/Sky.java#cleanup}}
- **`SkyFactory.EnvMapType.EquirectMap` :** projette la texture panoramique 2:1 sur toute la sphère céleste.
- **`TODO(asset)` :** si `town_afternoon.hdr` n'est pas encore dans `assets/Textures/sky/`, `resolveHdrPath` retombe proprement sur `garden_day.hdr`.

---

## 5.14 `scene/BasicLights.java` (Ajout C)

- **Rôle :** Fournir un soleil directionnel et une lumière ambiante provisoires afin que les scènes restent éclairées avant la passe finale `Lighting`/`PostFx` du Membre B.
- **Package / Couche :** `ma.estk.gridlock3d.scene`.

{{code: scene/BasicLights.java#imports}}
{{code: scene/BasicLights.java#fields}}
{{code: scene/BasicLights.java#attach}}
{{code: scene/BasicLights.java#cleanup}}
- **`cleanup(stageNode)` :** retire explicitement `sunLight` et `ambientLight` pour éviter que les lumières ne s'empilent d'un stage à l'autre.

---

## 5.15 `scene/Quality.java` et `scene/Theme.java` (T7.2)

- **`Quality` :** énumération avec multiplicateur de densité (`LOW = 0.4f`, `MEDIUM = 0.7f`, `HIGH = 1.0f`) utilisée par `DecorScatter` et `Effects`.
- **`Theme` :** interface commune implémentée par `GardenTheme` et `TownTheme`.

{{code: scene/Quality.java#imports}}
{{code: scene/Quality.java#fields}}
{{code: scene/Quality.java#constructor}}
{{code: scene/Quality.java#getLabel}}
{{code: scene/Quality.java#getDensityMultiplier}}

{{code: scene/Theme.java#imports}}
{{code: scene/Theme.java#fields}}

---

## 5.16 `scene/DecorScatter.java` (T7.2)

- **Rôle :** Disposer de manière déterministe (`Random(seed)`) des centaines d'éléments décoratifs en anneaux concentriques autour du parking, sans aucun chevauchement ni intrusion dans le parking ou sa sortie, puis les fusionner via `BatchNode`.
- **Pourquoi ce fichier existe :** Éviter les grilles répétitives artificielles et préserver ≥ 30 FPS grâce au *batching* GPU.
- **Package / Couche :** `ma.estk.gridlock3d.scene` (zéro import de `model/`).
- **Concept(s) POO illustré(s) :** Collections (`List<Vector2f>`, `List<Spatial>`), encapsulation, algorithme de dispersion avec graine stable.

{{code: scene/DecorScatter.java#imports}}
{{code: scene/DecorScatter.java#fields}}
{{code: scene/DecorScatter.java#constructor}}
{{code: scene/DecorScatter.java#scatterRing}}
{{code: scene/DecorScatter.java#placeExact}}
{{code: scene/DecorScatter.java#attachStatic}}
{{code: scene/DecorScatter.java#pickValidPosition}}
{{code: scene/DecorScatter.java#isForbiddenZone}}
{{code: scene/DecorScatter.java#isTooClose}}
{{code: scene/DecorScatter.java#finalizeBatch}}
{{code: scene/DecorScatter.java#getPlacedCount}}
{{code: scene/DecorScatter.java#getRandom}}
- **`FastMath.sqrt(random.nextFloat() * (R² - r²) + r²)` :** répartit uniformément les objets en surface sur l'anneau (évite qu'ils ne s'entassent près du centre).
- **`isForbiddenZone` :** exclut le carré du parking (`16.4×16.4`) plus tout le couloir de sortie à l'Est sur `EXIT_ROW`.
- **`batchNode.batch()` :** combine les géométries par matériau en un minimum de lots OpenGL.

---

## 5.17 `scene/GardenTheme.java` (T7.2)

- **Rôle :** Construire le décor structuré « Jardin verdoyant » (niveaux 1–10) : sol paysager `340×340`, parvis et allées en pavés PBR (`paving_*`), double rangée de fleurs et haies autour du parking, 8 bancs symétriques, 4 parterres gazonnés encadrés d'arbres et ceinture forestière continue jusqu'à 122 m sans aucune zone vide.
- **Concept(s) POO illustré(s) :** Polymorphisme (`implements Theme`), composition (`ModelCatalog`, `DecorScatter`).

{{code: scene/GardenTheme.java#imports}}
{{code: scene/GardenTheme.java#fields}}
{{code: scene/GardenTheme.java#constructor}}
{{code: scene/GardenTheme.java#apply}}
{{code: scene/GardenTheme.java#buildMeadowGround}}
{{code: scene/GardenTheme.java#buildStructuredPavingAndWalkways}}
{{code: scene/GardenTheme.java#addPavingSlab}}
{{code: scene/GardenTheme.java#populateParkingBorderFlowerbeds}}
{{code: scene/GardenTheme.java#populatePromenadeBenchesAndCorners}}
{{code: scene/GardenTheme.java#populateTreeAvenues}}
{{code: scene/GardenTheme.java#populateBotanicalQuadrants}}
{{code: scene/GardenTheme.java#populateOuterForestRings}}
{{code: scene/GardenTheme.java#placeBench}}
{{code: scene/GardenTheme.java#placeScaled}}
{{code: scene/GardenTheme.java#createLitColor}}
{{code: scene/GardenTheme.java#sunColor}}
{{code: scene/GardenTheme.java#horizonColor}}
{{code: scene/GardenTheme.java#isTown}}
{{code: scene/GardenTheme.java#cleanup}}

---

## 5.18 `scene/TownTheme.java` (T7.3)

- **Rôle :** Construire un vrai quartier « Petite Ville » structuré (niveaux 11–20) : parvis central et trottoirs en pavés PBR, réseau complet de rues et carrefours (`road_straight`, `road_crossing`), murets `wall_low` continus sauf à la sortie Est, feux, panneaux, lampadaires, îlots de maisons `house_1..6` alignés face aux rues et variante coucher de soleil pour les niveaux 18–20.
- **Concept(s) POO illustré(s) :** Polymorphisme (`implements Theme`), composition (`ModelCatalog`, `DecorScatter`).

{{code: scene/TownTheme.java#imports}}
{{code: scene/TownTheme.java#fields}}
{{code: scene/TownTheme.java#constructor}}
{{code: scene/TownTheme.java#apply}}
{{code: scene/TownTheme.java#buildGroundAndCentralPlaza}}
{{code: scene/TownTheme.java#buildRoadGrid}}
{{code: scene/TownTheme.java#isRoadIndex}}
{{code: scene/TownTheme.java#populateCentralPlazaAndWalls}}
{{code: scene/TownTheme.java#populateInnerUrbanBlocks}}
{{code: scene/TownTheme.java#populateHorizontalStreetBlock}}
{{code: scene/TownTheme.java#populateVerticalStreetBlock}}
{{code: scene/TownTheme.java#populateOuterCitySkyline}}
{{code: scene/TownTheme.java#resolveFacingCenterAngle}}
{{code: scene/TownTheme.java#addPavingPlaza}}
{{code: scene/TownTheme.java#placeHouse}}
{{code: scene/TownTheme.java#placeWall}}
{{code: scene/TownTheme.java#placeProp}}
{{code: scene/TownTheme.java#placeStreetLamp}}
{{code: scene/TownTheme.java#createLitColor}}
{{code: scene/TownTheme.java#createUnshadedColor}}
{{code: scene/TownTheme.java#sunColor}}
{{code: scene/TownTheme.java#horizonColor}}
{{code: scene/TownTheme.java#isTown}}
{{code: scene/TownTheme.java#cleanup}}

---

## 5.19 `scene/AmbientTraffic.java` (T7.5)

- **Rôle :** Faire circuler 6 voitures décoratives en boucle fermée (`MotionPath.setCycle(true)`) dans les deux sens directement sur les deux voies d'asphalte du boulevard périphérique (`±17,90 m` et `±15,90 m`), sans collision ni interaction avec `Board`.

{{code: scene/AmbientTraffic.java#imports}}
{{code: scene/AmbientTraffic.java#fields}}
{{code: scene/AmbientTraffic.java#constructor}}
{{code: scene/AmbientTraffic.java#attach}}
{{code: scene/AmbientTraffic.java#spawnLaneCars}}
{{code: scene/AmbientTraffic.java#buildStreetLoopPath}}
{{code: scene/AmbientTraffic.java#cleanup}}

---

## 5.20 `scene/Effects.java` (T7.6)

- **Rôle :** Gérer les effets optionnels (fumée d'échappement `ParticleEmitter`, projecteur `SpotLight` uniquement sur le véhicule sélectionné, léger rebond de suspension à l'arrêt), automatiquement coupés en qualité `LOW`.

{{code: scene/Effects.java#imports}}
{{code: scene/Effects.java#fields}}
{{code: scene/Effects.java#constructor}}
{{code: scene/Effects.java#attach}}
{{code: scene/Effects.java#setupSpotLight}}
{{code: scene/Effects.java#setupExhaustEmitter}}
{{code: scene/Effects.java#onVehicleSelected}}
{{code: scene/Effects.java#triggerSuspensionBounce}}
{{code: scene/Effects.java#update}}
{{code: scene/Effects.java#updateBounce}}
{{code: scene/Effects.java#cleanup}}

---

## 5.21 `app/GameState.java` (T4.1, T4.4, T4.8, T4.9 & assemblage final)

- **Rôle :** Chef d'orchestre du stage 3D : charge le `.lvl` via `LevelParser`, crée `GameSession`, choisit le thème (`Theme`), instancie les véhicules (`VehicleFactory`), branche caméra/sélection/clavier/effets et lance `ExitCutscene` à la victoire, puis nettoie tout sans fuite.
- **Concept(s) POO illustré(s) :** Héritage (`extends BaseAppState`), interface Observateur (`implements GameListener`), polymorphisme (`Theme`), composition complète.

{{code: app/GameState.java#imports}}
{{code: app/GameState.java#fields}}
{{code: app/GameState.java#constructor}}
{{code: app/GameState.java#initialize}}
{{code: app/GameState.java#initEnvironmentAndBoard}}
{{code: app/GameState.java#spawnVehicles}}
{{code: app/GameState.java#initControllers}}
{{code: app/GameState.java#onVehicleSelected}}
{{code: app/GameState.java#handleDrivePressed}}
{{code: app/GameState.java#handleDriveReleased}}
{{code: app/GameState.java#handleMoveCommitted}}
{{code: app/GameState.java#onMove}}
{{code: app/GameState.java#onVictory}}
{{code: app/GameState.java#onEnable}}
{{code: app/GameState.java#onDisable}}
{{code: app/GameState.java#update}}
{{code: app/GameState.java#cleanup}}
{{code: app/GameState.java#cleanupSceneNodes}}
{{code: app/GameState.java#getStageNode}}
{{code: app/GameState.java#getBoardNode}}
- **`cleanupSceneNodes()` :** détache systématiquement `Effects`, `AmbientTraffic`, `BasicLights`, `Sky`, `Theme`, `ModelCatalog`, `InputMapper`, `VehicleSelector`, `CameraController`, `ExitCutscene` et `stageNode`. Enchaîner 10 stages de suite ne laisse aucun objet résiduel.

---

## 5.22 `app/WorldPreviewApp.java` & profil `-Ppreview` (Aperçu autonome Membre C)

- **Rôle :** Permettre au Membre C de lancer et d'inspecter ses deux mondes 3D (**Jardin**, **Petite Ville** et **Ville coucher de soleil**) en direct sans attendre ni modifier les fichiers des Membres A et B.
- **Pourquoi ce fichier existe :** Gradle compile tout `src/main/java` par défaut ; 4 fichiers du Membre C (`GameState`, `VehicleFactory`, `InputMapper`, `VehicleDriveControl`) importent `model.*` / `io.LevelParser` (Membre A). Avec le profil conditionnel `-Ppreview` dans `build.gradle` (et le lanceur Windows `tools/preview.bat` qui active JDK 21), Gradle exclut temporairement ces 4 fichiers + `Main.java` et démarre directement `WorldPreviewApp`.
- **Concept(s) POO illustré(s) :** Héritage (`extends SimpleApplication`), polymorphisme (`Theme`), interface `ActionListener`.

{{code: app/WorldPreviewApp.java#imports}}
{{code: app/WorldPreviewApp.java#fields}}
{{code: app/WorldPreviewApp.java#main}}
{{code: app/WorldPreviewApp.java#simpleInitApp}}
{{code: app/WorldPreviewApp.java#spawnSampleVehicles}}
{{code: app/WorldPreviewApp.java#addPreviewVehicle}}
{{code: app/WorldPreviewApp.java#initControllers}}
{{code: app/WorldPreviewApp.java#initHud}}
{{code: app/WorldPreviewApp.java#registerPreviewKeys}}
{{code: app/WorldPreviewApp.java#applyPreset}}
{{code: app/WorldPreviewApp.java#refreshHudText}}
{{code: app/WorldPreviewApp.java#onAction}}
{{code: app/WorldPreviewApp.java#simpleUpdate}}
{{code: app/WorldPreviewApp.java#destroy}}
- **Touches interactives dans l'aperçu :** `1` (Jardin), `2` (Ville après-midi), `3` (Ville coucher de soleil), `T` (suivant), `Q` (qualité `LOW`/`MEDIUM`/`HIGH`), `C` (vue basse vers le ciel), `V` (vue du dessus).

> **À retenir**  
> Tous nos fichiers restent courts, spécialisés et respectent strictement les 4 règles d'architecture du cahier des charges, tout en restant testables visuellement de façon autonome via `.\tools\preview.bat`.
