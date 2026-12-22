# 2. Les technologies utilisées (fiches synthétiques)

> **Résumé du chapitre (3 lignes)**  
> Cette section présente chaque outil et chaque brique technique de notre module en termes simples.  
> Pour chaque technologie : ce que c'est, pourquoi nous l'avons choisie et où elle apparaît dans le code.  
> Aucune connaissance préalable de jMonkeyEngine n'est nécessaire pour comprendre ces fiches.

## 2.1 Langage, build et versionnement

| Technologie | C'est quoi ? | Pourquoi on l'utilise | Où dans notre code |
|---|---|---|---|
| **Java 21 LTS** | Version moderne et stable à support long de Java. | Fournit `record`, `switch` moderne, filtrage par motif `instanceof`. | Tout `src/main/java/ma/estk/gridlock3d/` |
| **Gradle (8.14)** | Outil d'automatisation de compilation et de dépendances. | Télécharge jME 3.9.0, Lemur et SQLite à l'identique sur les 3 PC. | `build.gradle`, `./gradlew build`, `./gradlew run` |
| **Git / GitHub** | Gestionnaire de versions distribué par branches. | Permet à A, B et C de coder en parallèle dans des dossiers séparés. | Branches locales `feature/*`, aucun mélange de fichiers |

## 2.2 jMonkeyEngine 3.9.0 (moteur 3D)

| Brique jME | C'est quoi ? | Pourquoi on l'utilise | Où dans notre code |
|---|---|---|---|
| **SimpleApplication & tpf** | Classe de base qui crée la fenêtre OpenGL et la boucle de rendu 60 FPS. `tpf` (*time per frame*) donne les secondes écoulées depuis la dernière image. | Évite de gérer OpenGL/LWJGL à la main ; `tpf` rend les animations indépendantes de la vitesse du PC. | `Main.java`, `GameState.update(tpf)` |
| **Scene Graph (`Node`, `Spatial`, `Geometry`, `Mesh`, `Material`)** | Arbre hiérarchique d'objets 3D : un `Node` regroupe des enfants, une `Geometry` associe une forme (`Mesh` comme `Box` ou `Quad`) à un aspect (`Material`). | Déplacer un `Node` déplace tous ses enfants en un bloc (voiture + halo + phares). | `BoardNode`, `VehicleNode`, `GardenTheme`, `TownTheme` |
| **AppState (`BaseAppState`)** | Écran ou sous-système modulaire doté d'un cycle de vie (`initialize`, `onEnable`, `onDisable`, `update`, `cleanup`). | Règle n°3 : un écran = un `AppState`, facile à attacher/détacher sans fuites. | `app/GameState.java` |
| **Control (`AbstractControl`)** | Comportement attaché directement à un `Spatial` et exécuté à chaque image via `controlUpdate(tpf)`. | Isole l'animation et la conduite d'un véhicule directement sur son `VehicleNode`. | `control/VehicleDriveControl.java` |
| **AssetManager** | Chargeur centralisé d'assets depuis le dossier `assets/` (modèles, textures, matériaux). | Évite les flux fichiers manuels et met en cache les ressources chargées. | `ModelCatalog`, `BoardNode`, `Sky`, `Effects` |
| **InputManager (`Trigger`, `ActionListener`, `AnalogListener`)** | Système d'écoute clavier et souris : `ActionListener` gère appui/relâchement, `AnalogListener` gère un mouvement continu (souris, molette). | Sépare les touches physiques des noms d'actions (`CamOrbitToggle`, `DriveScreenUp`). | `CameraController`, `VehicleSelector`, `InputMapper` |
| **Picking par rayon (`Ray`, `CollisionResults`)** | Lance un rayon invisible depuis le curseur de la souris à travers la caméra pour tester quelles géométries 3D sont touchées. | Permet de sélectionner une voiture au clic gauche quel que soit l'angle de caméra. | `control/VehicleSelector.java` |
| **glTF / GLB** | Format 3D moderne binaire compact contenant géométries et textures PBR dans un seul fichier `.glb`. | Format standard supporté nativement par jME 3.9 et exporté depuis Blender. | `assets/Models/**/*.glb`, `scene/ModelCatalog.java` |
| **PBR / Lighting** | Matériaux réalistes utilisant texture de couleur (`albedo`), relief (`normal`) et rugosité (`rough`). | Rend le parking pavé et les voitures crédibles sous la lumière du soleil. | `GardenTheme`, `TownTheme`, `.glb` véhicules |
| **HDRI / Ciel (`SkyFactory`)** | Image panoramique à grande dynamique (`.hdr`) projetée sur une sphère infinie via `EquirectMap`. | Supprime toute « boîte » visible et éclaire naturellement l'horizon à 360°. | `scene/Sky.java` |
| **Lumières (`DirectionalLight`, `AmbientLight`, `SpotLight`)** | Sources lumineuses : soleil parallèle (`Directional`), lumière diffuse globale (`Ambient`), projecteur conique (`SpotLight`). | Rend la scène lisible (provisoire dans `BasicLights` en attendant `Lighting` de B) et éclaire le véhicule actif. | `scene/BasicLights.java`, `scene/Effects.java` |
| **Particules (`ParticleEmitter`)** | Générateur de petits quads orientés vers la caméra animés dans le temps. | Simule la fumée d'échappement légère du véhicule sélectionné sans impacter les FPS. | `scene/Effects.java`, `assets/Textures/fx/smoke.png` |
| **MotionPath & MotionEvent** | Trajectoire lisse définie par points de passage (`WayPoint`) et contrôleur qui y fait avancer un `Spatial`. | Anime automatiquement la sortie de la voiture rouge et les voitures d'ambiance en boucle. | `cutscene/ExitCutscene.java`, `scene/AmbientTraffic.java` |
| **BatchNode** | Nœud jME qui fusionne des centaines d'objets statiques en quelques lots envoyés à la carte graphique. | Réduit drastiquement les *draw calls* pour tenir 30+ FPS malgré 300+ arbres/maisons. | `scene/DecorScatter.java` |

> **À retenir**  
> jMonkeyEngine fournit des briques spécialisées (`BaseAppState`, `AbstractControl`, `Ray`, `MotionPath`, `BatchNode`) qui rendent notre code Java court, clair et rapide à exécuter.
