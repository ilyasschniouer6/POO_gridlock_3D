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
