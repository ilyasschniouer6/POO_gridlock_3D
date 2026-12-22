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
