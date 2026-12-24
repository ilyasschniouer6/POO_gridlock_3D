# Guide Technique — Membre A (« Cerveau ») · Gridlock 3D

Ce document regroupe l'ensemble des tâches, fichiers, classes, méthodologies et points d'intégration réalisés par le **Membre A** (Logique métier, Solveur BFS, Niveaux `.lvl` et Éditeur intégré) afin de faciliter le travail et l'intégration avec **Membre B** (SQLite, UI, Son, Lumière) et **Membre C** (Scène 3D, Caméra, Conduite, Cinématique).

---

## 1. Principes d'architecture respectés

1. **Zéro dépendance 3D dans la logique** : les packages `model/`, `solver/` et `io/` n'importent **jamais** `com.jme3.*` ni `com.simsilica.*`. Tout est testable sans écran via JUnit 5.
2. **Séparation des responsabilités** : `GameState` (Membre C) et `Hud`/`ResultState` (Membre B) ne contiennent aucune règle métier ; ils délèguent à `Board` et `GameSession`.
3. **Centralisation des constantes** : les dimensions de grille (`Board.SIZE = 6`, `Constants.EXIT_ROW = 2`) et les chemins de ressources (`LevelRepository`) sont centralisés.

---

## 2. Inventaire des fichiers et classes (Membre A)

### A. Package `ma.estk.gridlock3d.model` (Logique pure)
| Fichier | Rôle & Méthodes clés |
| :--- | :--- |
| `Orientation.java` | `enum` : `HORIZONTAL`, `VERTICAL`. |
| `Direction.java` | `enum` : `UP`, `DOWN`, `LEFT`, `RIGHT`, avec `deltaSign()` et `fromWorldVector(worldX, worldZ)` pour convertir la direction caméra en direction grille. |
| `Position.java` | `record Position(int row, int col)` immuable. |
| `Move.java` | `record Move(char vehicleId, int delta)` : 1 glissement continu de `1..n` cases = 1 coup (`delta != 0`, `inverted()` pour l'annulation). |
| `Vehicle.java` | Classe abstraite : encapsule `id`, `row`, `col`, `length`, `orientation`. Méthodes `occupies(r, c)`, `getCells()`, `moveBy(delta)` et méthodes abstraites `copy()`, `getTypeLabel()`. |
| `Car.java` | Sous-classe de `Vehicle` (longueur `2`). |
| `Truck.java` | Sous-classe de `Vehicle` (longueur `3`). |
| `TargetCar.java` | Sous-classe de `Vehicle` (`id = 'R'`, longueur `2`, `HORIZONTAL`, `isTarget() == true`). |
| `Board.java` | Plateau `6 × 6` : `isOccupied`, `getVehicleAt`, `canPlace`, `getMinDelta`, `getMaxDelta`, `canMove`, `applyMove`, `legalMoves()`, `isSolved()`, `isExitPathClear()`, `copy()`, `fromGridString()`, `toGridString()`. |
| `World.java` | `enum` : `GARDEN` (niveaux 1–10), `TOWN` (niveaux 11–20). |
| `Level.java` | Définition d'un niveau (`id`, `name`, `world`, `star3Sec`, `star2Sec`, `board`, `optimalMoves`, `sourcePath`). |
| `GameSession.java` | Orchestre une partie : `selectVehicle(id)`, `startTimer()`, `tryMove(id, delta)`, `tryMove(vehicle, direction)`, `undo()`, `reset()`, `checkVictory()`, `getMoveCount()`, `getElapsedMs()`. |
| `GameListener.java` | Interface Observateur : `onVehicleSelected`, `onTimerStarted`, `onMove`, `onMoveExecuted`, `onMoveUndone`, `onBlockedBump`, `onVictory()`, `onVictory(moves, ms, stars)`, `onSessionReset`. |
| `MoveHistory.java` | Pile LIFO (`ArrayDeque<Move>`) pour annuler les coups (`Ctrl + Z`). |
| `StarRating.java` | `computeStars(elapsedMs, level)` : 3★ si `temps ≤ T3`, 2★ si `temps ≤ T2`, sinon 1★. |

### B. Package `ma.estk.gridlock3d.solver` (Solveur BFS)
| Fichier | Rôle & Méthodes clés |
| :--- | :--- |
| `Solver.java` | Interface : `Optional<Solution> solve(Board board)`. |
| `Solution.java` | `record Solution(List<Move> moves)` avec `optimalMoves()` et `firstMove()`. |
| `Layout.java` | Encodage compact de l'état d'un plateau dans un `long` (3 bits par véhicule, jusqu'à 18 véhicules = 54 bits ≤ 64 bits). |
| `BfsSolver.java` | Parcours en largeur (file FIFO `ArrayDeque<Long>` + `HashMap<Long, ParentEdge>`) garantissant le plus court chemin en nombre de coups. |
| `HintService.java` | Exécute `BfsSolver` dans un thread séparé (`ExecutorService`) et renvoie le prochain coup optimal sur le thread jME via `app::enqueue`. |

### C. Package `ma.estk.gridlock3d.io` & Niveaux
| Fichier | Rôle & Méthodes clés |
| :--- | :--- |
| `LevelFormatException.java` | Exception dédiée avec messages d'erreur clairs en français. |
| `LevelParser.java` | `parse(String resourcePath)`, `parse(Path)`, `parse(InputStream)`, `parseString(...)`. |
| `LevelWriter.java` | `toLvlString(Level)` et `write(Level, Path)`. |
| `LevelValidator.java` | `validateSolvable(Board)` et `validateAndComputeOptimal(Level)` via `BfsSolver`. |
| `LevelRepository.java` | Charge et valide les 20 niveaux officiels (`assets/Levels/garden/level-01..10.lvl` et `town/level-11..20.lvl`). |

### D. Éditeur & Tests
| Fichier | Rôle |
| :--- | :--- |
| `app/EditorState.java` | Éditeur 3D vue du dessus : pose/rotation/suppression sans chevauchement (`Board.canPlace`), bouton **Valider (BFS)**, **Tester**, **Enregistrer** (`.lvl` + `CustomLevelDao`) et **Charger**. |
| `src/test/java/ma/estk/gridlock3d/` | `BoardTest.java`, `BfsSolverTest.java`, `LevelParserTest.java`, `StarRatingTest.java` (100 % sans écran). |

---

## 3. Méthodologies & Concepts POO appliqués

- **Encapsulation** : les attributs de `Vehicle`, `Board` et `GameSession` sont privés ; l'accès se fait via des méthodes contrôlées (`getVehicles()` retourne une liste non modifiable).
- **Abstraction, Héritage & Polymorphisme** : `Board` manipule des `Vehicle` sans connaître leur sous-type concret (`Car`, `Truck`, `TargetCar`) grâce à `copy()`, `getTypeLabel()` et `isTarget()`.
- **Patron Observateur (`GameListener`)** : découple totalement la logique (`GameSession`) de l'affichage 3D (`GameState`) et de l'interface (`Hud`).
- **Immutabilité** : `Position`, `Move` et `Solution` sont des `record` Java immuables.
- **Optimisation algorithmique (BFS + Bit-packing)** : `Layout` encode un plateau en `long` (64 bits), évitant toute allocation d'objets `Board` pendant l'exploration BFS.
- **Programmation asynchrone** : `HintService` évite tout blocage du rendu 3D (≥ 30 FPS) en calculant le BFS hors thread OpenGL.

---

## 4. Guide d'intégration pour les collègues (B et C)

### Pour le Membre B (Base SQLite, UI, Son)
- **Synchronisation des niveaux** : `new LevelRepository().getAllOfficialLevels()` fournit la liste des 20 `Level` déjà validés avec `getOptimalMoves()`, `getStar3Sec()`, `getStar2Sec()`.
- **Sauvegarde des résultats** : `GameSession` notifie `onVictory(moveCount, elapsedMs, stars)` avec les étoiles déjà calculées par `StarRating`.
- **Éditeur (`EditorState`)** : appelle `main.getCustomLevelDao().save(name, grid36, optimalMoves)` et `listAll()` pour persister les niveaux créés.
- **Indice (`Hud` / `HintOverlay`)** : appeler `hintService.requestHint(board, app::enqueue, optMove -> { ... })`.

### Pour le Membre C (Scène 3D, Caméra, Conduite)
- **Chargement** : `LevelParser.parse(levelPath)` retourne un `Level` avec `level.id`, `level.world` et `level.board`.
- **Bornes de glissement** : dans `VehicleDriveControl`, utiliser `board.getMinDelta(v)` et `board.getMaxDelta(v)` pour empêcher tout chevauchement.
- **Chronomètre & Coups** : appeler `gameSession.startTimer()` au premier clic et `gameSession.tryMove(vehicle, direction)` au relâchement de la touche.
- **Victoire** : `GameState` implémente `GameListener` (`onMove()` pour resynchroniser les `VehicleNode` et `onVictory()` pour lancer `ExitCutscene`).
