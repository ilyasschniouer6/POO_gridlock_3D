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
{{code: control/VehicleSelector.java#imports}}
{{code: control/VehicleSelector.java#fields}}
{{code: control/VehicleSelector.java#constructor}}
{{code: control/VehicleSelector.java#registerInput}}
{{code: control/VehicleSelector.java#setOnFirstSelection}}

### Méthode `onAction` et lancer de rayon (`pickVehicleAtCursor`)
{{code: control/VehicleSelector.java#onAction}}
{{code: control/VehicleSelector.java#pickVehicleAtCursor}}
{{code: control/VehicleSelector.java#findParentVehicleNode}}
- **`camera.getWorldCoordinates(cursor, 0f)` puis `1f` :** projette le point 2D de la souris vers deux points 3D (plan proche et plan lointain) pour former la direction du rayon invisible.
- **`vehiclesRoot.collideWith(ray, results)` :** ne teste l'intersection **que** sur le sous-arbre des véhicules (jamais sur les centaines d'arbres du décor), garantissant une réponse instantanée.
- **`findParentVehicleNode` :** le rayon frappe une sous-géométrie (`Mesh`) à l'intérieur du `.glb` ; on remonte donc les parents avec `getParent()` jusqu'à trouver le `VehicleNode` complet.

### Sélection, désélection et nettoyage
{{code: control/VehicleSelector.java#select}}
{{code: control/VehicleSelector.java#getSelectedNode}}
{{code: control/VehicleSelector.java#setEnabled}}
{{code: control/VehicleSelector.java#cleanup}}
- **Ligne `if (!firstClickFired)` :** garantit que `onFirstSelection.run()` (`gameSession.startTimer()`) n'est exécuté qu'au **premier** clic sur une voiture, conformément au cahier des charges.

- **Piège classique :** Tester `collideWith` sur `rootNode` entier sélectionnerait le sol ou les murets à la place des véhicules.
- **Comment le voir à l'écran :** Cliquer sur une voiture allume son halo cyan ; cliquer sur une autre éteint l'ancien halo et allume le nouveau.

---

## 5.8 `control/KeyLayout.java` (T4.7)

- **Rôle :** Définir les touches de direction pour les claviers `AZERTY`, `QWERTY` ou `AUTO` (qui accepte simultanément ZQSD et WASD).
- **Pourquoi ce fichier existe :** Éviter les `if/else` dispersés dans `InputMapper` et faciliter un futur sélecteur de clavier dans les paramètres de B.
- **Package / Couche :** `ma.estk.gridlock3d.control`.
- **Concept(s) POO illustré(s) :** `enum` riche avec attributs privés, constructeur d'énumération et copies défensives (`clone()`).

{{code: control/KeyLayout.java#imports}}
{{code: control/KeyLayout.java#fields}}
{{code: control/KeyLayout.java#constructor}}
{{code: control/KeyLayout.java#getLabel}}
{{code: control/KeyLayout.java#getUpKeys}}
{{code: control/KeyLayout.java#getLeftKeys}}
{{code: control/KeyLayout.java#getDownKeys}}
{{code: control/KeyLayout.java#getRightKeys}}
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
{{code: control/InputMapper.java#imports}}
{{code: control/InputMapper.java#fields}}
{{code: control/InputMapper.java#constructor}}
{{code: control/InputMapper.java#registerMappings}}
{{code: control/InputMapper.java#addDirectionMapping}}

### Écoute clavier et conversion selon le quadrant caméra
{{code: control/InputMapper.java#onAction}}
- **`if (!enabled || (isPressed && ctrlHeld)) return;` :** si la touche `Ctrl` est enfoncée (pour `Ctrl+Z` Annuler géré par A/B), `InputMapper` ignore l'appui pour ne pas faire reculer la voiture par erreur !
- **`activeMapping` :** mémorise quelle touche est maintenue afin que seul son relâchement arrête la conduite.

{{code: control/InputMapper.java#toBoardDirection}}
- **`int quadrant = Math.round(yawRad / FastMath.HALF_PI);` :** arrondit l'angle libre de la caméra au multiple de `90°` le plus proche (`0°`, `90°`, `180°`, `-90°`).
- **Projection `(worldDx, worldDz)` :** calcule où pointe le « haut de l'écran » en coordonnées du parking, puis retourne `Direction.UP`, `DOWN`, `LEFT` ou `RIGHT`.

{{code: control/InputMapper.java#setEnabled}}
{{code: control/InputMapper.java#cleanup}}

- **Piège classique :** Utiliser directement les degrés sans convertir en radians ou oublier de libérer `activeMapping` quand on désactive les entrées.
- **Comment le voir à l'écran :** Faites pivoter la caméra à 90° ou 180° puis appuyez sur `↑` : la voiture avance toujours vers le fond de votre écran.

---

## 5.10 `control/VehicleDriveControl.java` (T4.7)

- **Rôle :** Gérer la conduite continue d'un véhicule le long de son axe sur le plateau pendant qu'une touche est maintenue, l'aimantation sur la case la plus proche au relâchement et l'envoi d'un unique coup à `GameSession`.
- **Pourquoi ce fichier existe :** Porter l'animation fluide et la machine à états directement sur chaque `VehicleNode` sans dupliquer de règles de collision.
- **Package / Couche :** `ma.estk.gridlock3d.control`.
- **Concept(s) POO illustré(s) :** Héritage de classe abstraite (`extends AbstractControl`), patron État (`DriveState { IDLE, DRIVING, SNAPPING }`), interface callback (`MoveCommitListener`).

### Imports, machine à états, attributs et constructeur
{{code: control/VehicleDriveControl.java#imports}}
{{code: control/VehicleDriveControl.java#fields}}
{{code: control/VehicleDriveControl.java#constructor}}

### Déclenchement (`startDrive`) et freinage (`stopDrive`)
{{code: control/VehicleDriveControl.java#startDrive}}
- **Règle R3 (`!matchesVehicleAxis`) :** si l'utilisateur appuie perpendiculairement à l'axe du véhicule, aucun déplacement n'a lieu : `shakeRemaining = SHAKE_DURATION` fait vibrer la carrosserie et un `TODO(B)` prépare le son de refus.
- **Règle R4 (`computeFreeStepsFromBoard`) :** interroge `Board.getMinDelta` / `getMaxDelta` sur une copie pour connaître le nombre exact de cases libres devant le véhicule et passe dans l'état `DriveState.DRIVING`.

{{code: control/VehicleDriveControl.java#stopDrive}}
- **`Math.round(currentStepOffset)` :** arrondit la progression visuelle vers la case entière la plus proche et passe en `DriveState.SNAPPING`.

### Boucle d'animation (`controlUpdate`) et calcul des bornes via `Board`
{{code: control/VehicleDriveControl.java#controlUpdate}}
{{code: control/VehicleDriveControl.java#finishSnap}}
{{code: control/VehicleDriveControl.java#updateWrongAxisShake}}
{{code: control/VehicleDriveControl.java#applyVisualTranslation}}
{{code: control/VehicleDriveControl.java#computeFreeStepsFromBoard}}
{{code: control/VehicleDriveControl.java#matchesVehicleAxis}}
{{code: control/VehicleDriveControl.java#directionDeltaCol}}
{{code: control/VehicleDriveControl.java#directionDeltaRow}}
{{code: control/VehicleDriveControl.java#getState}}
{{code: control/VehicleDriveControl.java#controlRender}}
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
{{code: cutscene/ExitCutscene.java#imports}}
{{code: cutscene/ExitCutscene.java#fields}}
{{code: cutscene/ExitCutscene.java#constructor}}

### Démarrage, trajectoire, poursuite et fondu
{{code: cutscene/ExitCutscene.java#start}}
{{code: cutscene/ExitCutscene.java#buildExitPath}}
{{code: cutscene/ExitCutscene.java#setupFadeFilter}}
{{code: cutscene/ExitCutscene.java#update}}
{{code: cutscene/ExitCutscene.java#updateChaseCamera}}
{{code: cutscene/ExitCutscene.java#cleanup}}
- **`MotionPath` + `MotionEvent` :** crée un trajet fluide en 3 points vers `+X` avec orientation automatique sur la tangente (`Direction.Path`).
- **`FadeFilter` + `FilterPostProcessor` :** assombrit progressivement l'écran sur les dernières `0.8 s`.
- **`cleanup()` :** retire impérativement le `FilterPostProcessor` du `ViewPort` pour ne laisser aucun filtre actif sur le stage suivant.

- **Piège classique :** Oublier `app.getViewPort().removeProcessor(postProcessor)` laisserait un écran noir permanent quand le joueur lance le niveau suivant !
- **Comment le voir à l'écran :** Dès que la voiture cible a la voie libre jusqu'au bord Est, elle accélère hors du parking suivie par la caméra puis l'écran s'assombrit en fondu.

> **À retenir**  
> Les classes de `control/` et `cutscene/` assurent une jouabilité complète : sélection par rayon, clavier adaptatif selon l'angle caméra, conduite bornée par `Board` et cinématique finale.
