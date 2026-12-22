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
