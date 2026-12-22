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
