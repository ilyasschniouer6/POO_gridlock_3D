# 6. Le design de la map expliqué

> **Résumé du chapitre (3 lignes)**  
> Notre décor est structuré comme un environnement réel, ordonné et sans aucune zone vide jusqu'à l'horizon.  
> Le parking et ses promenades utilisent les pavés PBR (`paving_*`), tandis que la Ville forme un vrai quadrillage de rues où circule le trafic.  
> Le centrage des modèles (`centerAndGround`) et le regroupement `BatchNode` assurent réalisme architectural et ≥ 30 FPS.

## 6.1 Intention artistique et composition
- **Le parking est le héros :** au centre exact `(0, 0, 0)`, dallé avec les textures PBR `paving_albedo` / `paving_normal` et des lignes fines par case pour rester immédiatement lisible.
- **Guidage du regard vers la sortie :** l'ouverture Est sur la ligne 2 (`EXIT_ROW = 2`) se prolonge directement par une allée de pavés bordée d'arbres (Jardin) ou par une voie d'accès pavée vers le boulevard Est protégée par feu tricolore et panneau (Ville).
- **Zéro surface vide :** terrain continu `340 × 340` unités relié au ciel HDRI 360° (`Sky.java`) et quadrillage dense de décors ordonnés dans toutes les directions (utile notamment lorsque le joueur baisse la caméra avec `C` pour admirer le ciel).

## 6.2 Structure ordonnée des deux mondes

| Zone | Monde 1 : Jardin (`GardenTheme`) | Monde 2 : Petite Ville (`TownTheme`) | Rôle visuel |
|---|---|---|---|
| **Plateau & parvis** | Pavés PBR (`BoardNode` + `GardenCentralPlaza`), bordures de fleurs et haies régulières | Pavés PBR (`BoardNode` + `TownCentralParkingPlaza`), murets continus `wall_low`, dalles `sidewalk` | Met en valeur le parking 6×6 tout en prolongeant la matière |
| **Promenade / Boulevard** | Boucle de promenade en pavés (`±12,5 m`), 8 bancs face aux allées, 4 rocailles d'angle | Réseau modulaire de routes (`road_straight` + `road_crossing`, pas `8,454 m`) et trafic 2 sens (`±17,9 m` / `±15,9 m`) | Circulation réelle sur la chaussée et circulation piétonne |
| **Plan moyen (`18–36 m`)** | 4 avenues cardinales arborées + 4 grands parterres gazonnés avec `tree_oak_1` au centre | 4 grands îlots et 4 îlots d'angle pavés avec `house_1..6` alignés face aux rues (`resolveFacingCenterAngle`) | Quartier ou parc lisible à échelle humaine |
| **Couronnes & horizon (`36–122 m`)** | Anneau en pavés à `±36 m` et rideaux réguliers de `tree_pine_1` / `tree_oak_2` jusqu'à `122 m` | Deuxième/troisième couronne d'îlots urbains pavés et skyline d'immeubles jusqu'à `110 m` | Aucune coupure visible entre le sol et le ciel |

## 6.3 Centrage glTF, graine `seed` et `BatchNode`
- **`centerAndGround` (`ModelCatalog`) :** annule les décalages d'origine internes des fichiers `.glb` (`house_1..6`, `road_*`, `wall_low`) pour que chaque route et chaque maison s'aligne au millimètre sur la grille `8,454 m`.
- **`BatchNode` (`DecorScatter.placeExact` + `finalizeBatch`) :** regroupe des centaines de géométries statiques par matériau en quelques lots OpenGL (tout en limitant `tree_oak_1.glb`, 42 103 triangles, aux 4 chênes centraux des parterres).

## 6.4 Ce que le décor attend du Membre B (`Lighting`, `PostFx`)
1. `BasicLights.java` est provisoire (`TODO(B)`) : le Membre B ajoutera les ombres portées (`DirectionalLightShadowRenderer`) et le post-traitement (SSAO/bloom/brume douce) dans `scene/Lighting.java` et `scene/PostFx.java`.
2. Notre interface `Theme` expose déjà `sunColor()` et `horizonColor()` pour que la lumière finale du Membre B s'adapte automatiquement au Jardin, à la Ville et au coucher de soleil (niveaux 18–20).

> **À retenir**  
> L'agencement structuré (allées et parterres en Jardin ; îlots pavés, carrefours et rues avec trafic dans les deux sens en Ville) remplace la dispersion aléatoire par des mondes crédibles et complets.
