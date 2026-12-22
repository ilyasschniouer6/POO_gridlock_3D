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
