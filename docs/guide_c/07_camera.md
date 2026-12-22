# 7. La caméra expliquée (`CameraController`)

> **Résumé du chapitre (3 lignes)**  
> Notre caméra orbite librement autour du centre `(0, 0.9, 0)` du parking grâce aux coordonnées sphériques.  
> Des bornes mathématiques empêchent de passer sous le sol tout en autorisant de descendre à hauteur de rue pour admirer le ciel HDRI.  
> Un amortissement linéaire rend chaque mouvement souris, clavier et molette fluide.

## 7.1 Coordonnées sphériques et vue basse vers le ciel
La caméra utilise un pivot central `target = (0, 0.9, 0)` et trois variables d'état privées :
- **`yaw`** (angle horizontal autour de l'axe vertical `Y`, normalisé dans `[-π, π]`)
- **`pitch`** (inclinaison verticale en radians, de `-18°` à `+82°`)
- **`distance`** (éloignement depuis le centre, entre `6` et `46` unités)

Dans `CameraController.applyCameraTransform()`, tant que `pitch >= 4°` (`HORIZON_PITCH_RAD`), la caméra orbite normalement autour de `target`. Quand le joueur descend sous `4°` (clic droit glissé vers le bas, `PageDown` ou bascule **`C`**), `orbitPitch` se bloque à `4°` pour garder la caméra au-dessus du sol, tandis que le point visé `lookPoint.y` remonte proportionnellement pour incliner le regard vers les façades, les arbres et le ciel.

## 7.2 Pourquoi il est impossible de passer sous le sol
Trois protections cumulées garantissent la robustesse :
1. **`pitch` borné entre `-18°` et `82°`** (`CAM_MIN_PITCH_DEG`, `CAM_MAX_PITCH_DEG`) — sauf exception volontaire de la touche `V` qui place temporairement le plafond à `89°` (`CAM_TOP_PITCH_DEG`).
2. **`distance` bornée entre `6` et `46` unités** (`CAM_MIN_DIST`, `CAM_MAX_DIST`).
3. **Filet absolu `y = Math.max(y, Constants.CAM_MIN_HEIGHT)` (`0.75f`)** appliqué juste avant `camera.setLocation(...)` : la caméra ne peut jamais descendre sous le niveau de la route.

## 7.3 Raccourcis, amortissement et captures
Au clic droit, à la molette ou avec `PageUp`/`PageDown`/`C`/`V`, l'utilisateur modifie uniquement `targetYaw`, `targetPitch` et `targetDistance`. À chaque frame, `update(tpf)` rapproche doucement les vraies variables avec `FastMath.interpolateLinear(...)`, et la touche `F12` déclenche `ScreenshotAppState` vers `docs/captures/camera/`.

> **À retenir**  
> Dissocier `orbitPitch` du point visé `lookPoint` permet à la fois une vue aérienne de jeu (`38°–89°`) et une contre-plongée vers le ciel (`-18°`) sans jamais traverser le sol.
