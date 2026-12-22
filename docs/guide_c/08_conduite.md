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
