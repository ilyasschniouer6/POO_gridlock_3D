# Assets manquants — Gridlock 3D

Ce document recense :
1. Les assets **absents** des archives brutes qui restent à télécharger (textures sol, HDRI ville, certains modèles décor/véhicules, police TTF).
2. Les sons actuellement couverts par des **placeholders synthétiques** (`tools/generate_placeholders.py`) qu'il est recommandé de remplacer par de vrais enregistrements CC0.

Chaque entrée fournit **2 liens précis CC0** (pack et page) pour téléchargement rapide.

---

## 1. Textures de sol PBR (`assets/Textures/ground/`, 2K max, JPG)

> Rappel ambientCG : `Color` → `*_albedo.jpg`, `NormalGL` → `*_normal.jpg` (jamais NormalDX), `Roughness` → `*_rough.jpg`, `AmbientOcclusion` → `*_ao.jpg`.

| Nom attendu | Usage dans le jeu | Liens CC0 de téléchargement |
|---|---|---|
| `grass_albedo.jpg`, `grass_normal.jpg`, `grass_rough.jpg` (+ `grass_ao.jpg`) | Sol verdoyant autour du parking dans le monde **Jardin** (niveaux 1–10) | 1. ambientCG Grass001 : https://ambientcg.com/view?id=Grass001<br>2. Poly Haven Aerial Grass Rock / Forest Ground : https://polyhaven.com/textures/terrain |
| `asphalt_albedo.jpg`, `asphalt_normal.jpg`, `asphalt_rough.jpg` (+ `asphalt_ao.jpg`) | Sol du parking et chaussée du monde **Petite ville** (niveaux 11–20) | 1. ambientCG Asphalt012 : https://ambientcg.com/view?id=Asphalt012<br>2. Poly Haven Asphalt 02 : https://polyhaven.com/a/asphalt_02 |
| `dirt_path_albedo.jpg`, `dirt_path_normal.jpg`, `dirt_path_rough.jpg` (+ `dirt_path_ao.jpg`) | Chemin piéton dans le monde **Jardin** | 1. ambientCG Ground037 : https://ambientcg.com/view?id=Ground037<br>2. Poly Haven Mud / Dirt Ground : https://polyhaven.com/textures/ground |
| `gravel_albedo.jpg`, `gravel_normal.jpg`, `gravel_rough.jpg` (+ `gravel_ao.jpg`) | Bordures / allée gravillonnée du parking **Jardin** | 1. ambientCG Gravel023 : https://ambientcg.com/view?id=Gravel023<br>2. Poly Haven Gravel Ground : https://polyhaven.com/a/gravel_02 |

---

## 2. Ciels HDRI (`assets/Textures/sky/`, 2K équirectangulaire `.hdr`)

| Nom attendu | Usage dans le jeu | Liens CC0 de téléchargement |
|---|---|---|
| `town_afternoon.hdr` | Ciel et éclairage IBL du monde **Petite ville** (après-midi lumineux) | 1. Poly Haven Kloppenheim 06 (Pure Sky) : https://polyhaven.com/a/kloppenheim_06_puresky<br>2. Poly Haven Sunflowers (Pure Sky) : https://polyhaven.com/a/sunflowers_puresky |
| `town_sunset.hdr` *(optionnel)* | Variante crépuscule pour les derniers niveaux de **Petite ville** | 1. Poly Haven Kloofendal 43d Clear (Pure Sky) : https://polyhaven.com/a/kloofendal_43d_clear_puresky<br>2. Poly Haven Kiara 1 Dawn : https://polyhaven.com/a/kiara_1_dawn |

---

## 3. Modèles 3D manquants (`assets/Models/`)

### Véhicules (`Models/cars/`)
| Nom attendu | Usage dans le jeu | Liens CC0 de téléchargement |
|---|---|---|
| `car_police.glb` *(optionnel si `car_01..10` suffit)* | Voiture de police (variété trafic / 2 cases) | 1. Kenney Car Kit (police) : https://kenney.nl/assets/car-kit<br>2. Quaternius Ultimate Vehicles : https://quaternius.com/packs/ultimatevehicles.html |
| `truck_garbage.glb` *(optionnel si `truck_01..04` suffit)* | Camion-benne à ordures (3 cases) | 1. Kenney Car Kit (garbage truck) : https://kenney.nl/assets/car-kit<br>2. Quaternius Ultimate Vehicles : https://quaternius.com/packs/ultimatevehicles.html |
| `wheel.glb` *(optionnel)* | Roue séparée si rotation indépendante souhaitée (les modèles `retro-vehicles` ont roues intégrées) | 1. Kenney Car Kit (`wheel_*.glb`) : https://kenney.nl/assets/car-kit<br>2. OpenGameArt Low Poly Wheel CC0 : https://opengameart.org/content/low-poly-car-wheels |

### Nature (`Models/nature/`)
| Nom attendu | Usage dans le jeu | Liens CC0 de téléchargement |
|---|---|---|
| `tree_oak_3.glb`, `tree_pine_2.glb`, `tree_birch_1.glb`, `tree_birch_2.glb` | Variété d'arbres supplémentaires pour le monde **Jardin** | 1. Kenney Nature Kit : https://kenney.nl/assets/nature-kit<br>2. Quaternius Ultimate Stylized Nature : https://quaternius.com/packs/ultimatestylizednature.html |
| `fence.glb`, `fence_corner.glb`, `fence_gate.glb` | Clôture entourant le parking du **Jardin** et ouverture de sortie (Règle R1) | 1. Kenney Nature Kit (`fence_*.glb`) : https://kenney.nl/assets/nature-kit<br>2. Kenney City Kit Suburban (`fence*.glb`) : https://kenney.nl/assets/city-kit-suburban |
| `path_stone.glb` | Dalles de chemin en pierre dans le **Jardin** | 1. Kenney Nature Kit (`path_stone*.glb`) : https://kenney.nl/assets/nature-kit<br>2. Quaternius Ultimate Stylized Nature : https://quaternius.com/packs/ultimatestylizednature.html |

### Ville (`Models/town/`)
| Nom attendu | Usage dans le jeu | Liens CC0 de téléchargement |
|---|---|---|
| `lamp.glb` | Lampadaires le long des trottoirs (**Petite ville**) | 1. Kenney City Kit Roads / Suburban : https://kenney.nl/assets/city-kit-roads<br>2. Kenney City Kit Suburban : https://kenney.nl/assets/city-kit-suburban |
| `road_end.glb` | Fin de route / cul-de-sac (**Petite ville**) | 1. Kenney City Kit Roads : https://kenney.nl/assets/city-kit-roads<br>2. Quaternius Modular City : https://quaternius.com/packs/modularcity.html |
| `sign_2.glb`, `sign_3.glb` | Panneaux routiers additionnels (Stop, Sens interdit / Parking) | 1. Kenney City Kit Roads : https://kenney.nl/assets/city-kit-roads<br>2. Kenney Racing Kit / Props : https://kenney.nl/assets/racing-kit |
| `crosswalk.glb` | Passage piéton sur la chaussée (**Petite ville**) | 1. Kenney City Kit Roads (`road_crosswalk`) : https://kenney.nl/assets/city-kit-roads<br>2. Poly Pizza CC0 Crosswalk : https://poly.pizza/search/crosswalk |

---

## 4. Interface — Polices (`assets/Interface/fonts/`)

| Nom attendu | Usage dans le jeu | Liens OFL / CC0 de téléchargement |
|---|---|---|
| `assets/Interface/fonts/*.ttf` + `OFL.txt` (ex. `Inter-Regular.ttf`, `Inter-Bold.ttf` ou `Roboto-*.ttf`) | Police lisible pour HUD, menus Lemur / BitmapText et écran Crédits | 1. Google Fonts Inter (OFL) : https://fonts.google.com/specimen/Inter<br>2. Google Fonts Roboto (OFL) : https://fonts.google.com/specimen/Roboto |

---

## 5. Sons à remplacer (`assets/Sounds/`, actuellement placeholders synthétiques)

> Les 4 fichiers ci-dessous existent déjà en version synthétique fonctionnelle (`tools/generate_placeholders.py`) pour que le jeu démarre sans erreur, mais il est conseillé de les remplacer par de vrais effets CC0.

| Nom attendu | Usage dans le jeu | Mots-clés & Liens CC0 |
|---|---|---|
| `win.wav` | Fanfare / jingle de victoire lorsqu'un niveau est résolu | Mots-clés : `victory fanfare`, `level complete chime`<br>1. Kenney Interface / Jingles : https://kenney.nl/assets/interface-sounds<br>2. Freesound (filtre CC0) : https://freesound.org/search/?q=victory+chime&f=license%3A%22Creative+Commons+0%22 |
| `bump.wav` | Choc léger si le véhicule touche un obstacle ou mauvais axe | Mots-clés : `car bump thud`, `soft impact`<br>1. Kenney Impact Sounds : https://kenney.nl/assets/impact-sounds<br>2. Freesound (filtre CC0) : https://freesound.org/search/?q=thud+impact&f=license%3A%22Creative+Commons+0%22 |
| `brake.wav` | Freinage court au relâchement / arrêt du véhicule | Mots-clés : `car brake squeak`, `tire stop`<br>1. Freesound (filtre CC0) : https://freesound.org/search/?q=car+brake&f=license%3A%22Creative+Commons+0%22<br>2. Pixabay Sound Effects (car brake) : https://pixabay.com/sound-effects/search/car%20brake/ |
| `horn.wav` | Klaxon bref (bonus / feedback sur véhicule bloqué) | Mots-clés : `car horn short`, `honk`<br>1. Freesound (filtre CC0) : https://freesound.org/search/?q=car+horn&f=license%3A%22Creative+Commons+0%22<br>2. Pixabay Sound Effects (car horn) : https://pixabay.com/sound-effects/search/car%20horn/ |

---

## 6. Niveaux officiels (`.lvl`)

| Emplacement attendu | Statut | Impact |
|---|---|---|
| `assets/Levels/garden/level-01.lvl` … `level-10.lvl` | Absents (seulement `.gitkeep`) | `LevelSelectState` affiche un message d'absence ; `LevelParserTest.allTwentyOfficialLevelsParseAndAreSolvable()` échoue tant que les 20 fichiers ne sont pas ajoutés par le Membre A (`T10.1`). |
| `assets/Levels/town/level-11.lvl` … `level-20.lvl` | Absents (seulement `.gitkeep`) | Idem. |
