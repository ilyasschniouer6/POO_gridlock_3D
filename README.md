# Gridlock 3D

Jeu de puzzle 3D en Java / jMonkeyEngine 3.9.0 inspiré d'Embouteillage (*Rush Hour*) avec deux mondes (*Jardin* et *Petite ville*), solveur BFS, éditeur de niveaux et sauvegarde SQLite.

## Technologies

- **Java 21 LTS** (toolchain configurée dans `build.gradle`)
- **jMonkeyEngine `3.9.0-stable`** (`jme3-core`, `jme3-desktop`, `jme3-lwjgl3`, `jme3-effects`, `jme3-plugins`, `jme3-jogg`)
- **Lemur `1.16.0`** (menus et HUD)
- **SQLite (`sqlite-jdbc 3.54.1.0`)** (progression, niveaux, réglages, niveaux personnalisés)
- **JUnit 5 (`5.10.2`)** (tests unitaires sans dépendance 3D)

## Prérequis & Lancement

- **JDK 21** installé (ex. Eclipse Temurin 21)
- Le wrapper Gradle (`gradlew` / `gradlew.bat`) télécharge automatiquement Gradle et les dépendances.

Sous **Linux / macOS** :

```bash
./gradlew run
./gradlew test
./gradlew build
```

Sous **Windows (PowerShell / CMD)** :

```powershell
.\gradlew.bat run
.\gradlew.bat test
.\gradlew.bat build
```

## Contrôles en jeu

| Action | Commande |
|---|---|
| Tourner la caméra | Clic droit maintenu + souris |
| Zoomer | Molette |
| Vue du dessus | Touche `V` |
| Sélectionner un véhicule | Clic gauche |
| Conduire le véhicule sélectionné | Flèches `↑ ↓ ← →` ou `Z Q S D` (selon l'axe du véhicule) |
| Indice (prochain coup optimal BFS) | Touche `H` |
| Annuler le dernier coup | `Ctrl + Z` |
| Pause / Recommencer | `Échap` / `R` |

## Menus, Progression SQLite, Audio & Qualité

- **Navigation complète** : Menu principal (`MenuState`, fond 3D animé) → Choix du monde (`WorldSelectState`, *Petite ville* débloqué après le niveau 10) → Sélection des niveaux (`LevelSelectState`, étoiles et cadenas) → Stage 3D (`GameState`) → Cinématique de sortie (`ExitCutscene`) → Résultat (`ResultState` : *Précédent*, *Rejouer*, *Suivant*).
- **Persistance SQLite** : base créée automatiquement au lancement dans `~/.gridlock3d/gridlock.db` (tables `level`, `progress`, `custom_level`, `setting`). Les meilleurs temps, étoiles et coups sont conservés par *upsert* (`ProgressDao`), et les niveaux créés dans l'éditeur sont enregistrés dans `custom_level` (`CustomLevelDao`).
- **Audio (`SoundManager`)** : effets sonores (`assets/Sounds/*.wav`), musiques et ambiances en boucle par monde (`assets/Music/*.ogg`) avec fondu enchaîné, réglage séparé des volumes musique / effets et mode muet.
- **Qualité graphique (`Lighting` / `PostFx` / `SettingsState`)** : ombres directionnelles 3D et anti-aliasing FXAA activables et sauvegardés dans SQLite (ainsi que le mode de touches et la réinitialisation de progression).

## Empaquetage exécutable (`jpackage`, Windows)

Pour générer un dossier exécutable autonome (`build/jpackage/Gridlock3D/Gridlock3D.exe`) avec le `jpackage` du JDK 21 :

```powershell
.\gradlew.bat packageAppImage
```

Équivalent manuel après `.\gradlew.bat installDist` :

```powershell
jpackage --type app-image --name Gridlock3D --app-version 1.0 --vendor ESTK-UCA `
  --input build/install/gridlock3d/lib --main-jar gridlock3d-1.0.jar `
  --main-class ma.estk.gridlock3d.Main --dest build/jpackage
```

## Architecture du projet

```text
POO_gridlock_3D/
├── assets/
│   ├── Levels/          # Niveaux officiels (.lvl) : garden/ et town/
│   ├── Models/          # Modèles 3D .glb (cars/, nature/, town/)
│   ├── Music/           # Musiques .ogg
│   ├── Sounds/          # Effets sonores .wav
│   ├── Textures/        # Textures sol, ciel HDR, effets
│   └── Interface/       # Polices et icônes UI
├── docs/                # Cahier des charges, guides et inventaires d'assets
└── src/
    ├── main/java/ma/estk/gridlock3d/
    │   ├── Main.java    # Point d'entrée de l'application
    │   ├── model/       # Logique pure 6×6 (Board, Vehicle, GameSession, StarRating...)
    │   ├── solver/      # Solveur BFS 64 bits (Layout, BfsSolver, HintService)
    │   ├── io/          # Format .lvl (LevelParser, LevelWriter, LevelValidator, LevelRepository)
    │   ├── db/          # Persistance SQLite (Database, DAOs)
    │   ├── app/         # Écrans AppState (GameState, EditorState, SettingsState...)
    │   ├── scene/       # Scène 3D, thèmes Jardin/Ville, véhicules, trafic, éclairage
    │   ├── control/     # Caméra, sélection et conduite des véhicules
    │   ├── cutscene/    # Cinématique de sortie (ExitCutscene)
    │   ├── ui/          # HUD, panneaux de résultat et d'indice
    │   ├── audio/       # Gestionnaire de son et musique
    │   └── util/        # Constantes globales (Constants)
    └── test/java/ma/estk/gridlock3d/
```

## Documentation & Ressources

- [docs/ASSETS.md](docs/ASSETS.md) — Liste des assets, dimensions des modèles et conventions de nommage.
- [docs/GUIDE_MEMBRE_A.md](docs/GUIDE_MEMBRE_A.md) — Architecture et points d'intégration de la logique, du solveur BFS et des niveaux.
- [docs/GUIDE_MEMBRE_B.md](docs/GUIDE_MEMBRE_B.md) — Guide des classes SQLite, UI, menus, audio, éclairage et indice (Membre B).
- [docs/ASSETS_MANQUANTS.md](docs/ASSETS_MANQUANTS.md) — Assets optionnels ou à compléter.
- [CREDITS.md](CREDITS.md) — Crédits détaillés fichier par fichier.

## Crédits

### Musique

"Carefree" Kevin MacLeod (incompetech.com)  
Licensed under Creative Commons: By Attribution 4.0 License  
http://creativecommons.org/licenses/by/4.0/

"Ascending the Vale" Kevin MacLeod (incompetech.com)  
Licensed under Creative Commons: By Attribution 4.0 License  
http://creativecommons.org/licenses/by/4.0/

"Local Forecast - Elevator" Kevin MacLeod (incompetech.com)  
Licensed under Creative Commons: By Attribution 4.0 License  
http://creativecommons.org/licenses/by/4.0/

### Autres assets

- **Véhicules** : *Retro Vehicles: 50 Cars, Vans and Utility Truck 3D Models* par `spajx123c` (itch.io) — licence non précisée, usage pédagogique, modèles générés par IA.
- **Nature & Ville** : *Stylized Nature Pack (Free)*, *StreetPropsVol01 (CloudyCreates)*, *CityPackFree*, *road pack*.
- **Textures & Ciel** : *ambientCG* (`PavingStones029`, CC0) et *Poly Haven* (`kloofendal_48d_partly_cloudy_puresky`, CC0).

Voir [CREDITS.md](CREDITS.md) pour le tableau détaillé fichier par fichier.
