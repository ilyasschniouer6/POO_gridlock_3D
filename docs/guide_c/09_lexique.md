# 9. Lexique technique et index des classes

> **Résumé du chapitre (3 lignes)**  
> Ce chapitre rassemble tous les mots techniques employés dans le module 3D, définis en une phrase simple.  
> Il sert aussi d'index rapide pour retrouver dans quel fichier se trouve chaque classe du Membre C.  
> Idéal pour réviser les définitions avant l'oral de soutenance.

## 9.1 Lexique en une ligne

| Terme | Définition simple |
|---|---|
| **AppState (`BaseAppState`)** | Module autonome représentant un écran ou état du jeu dans jMonkeyEngine. |
| **AssetManager** | Service jME qui charge et met en cache modèles `.glb`, textures et matériaux depuis `assets/`. |
| **BatchNode** | Nœud jME fusionnant plusieurs maillages statiques pour accélérer le rendu GPU. |
| **BoundingBox** | Boîte englobante alignée sur les axes servant à mesurer largeur, hauteur et longueur d'un modèle 3D. |
| **Control (`AbstractControl`)** | Comportement attaché à un objet 3D et exécuté automatiquement à chaque image. |
| **Direction / Orientation** | Énums du Membre A décrivant le sens (`UP/DOWN/LEFT/RIGHT`) et l'axe (`HORIZONTAL/VERTICAL`). |
| **Draw call** | Ordre d'affichage envoyé du CPU vers la carte graphique pour dessiner un maillage. |
| **EquirectMap / HDRI** | Texture panoramique à grande gamme dynamique projetée à 360° pour former le ciel. |
| **FadeFilter** | Filtre de post-traitement assombrissant progressivement l'image (fondu de sortie). |
| **glTF / GLB** | Standard 3D moderne embarquant géométries et textures PBR dans un fichier binaire unique. |
| **InputManager** | Gestionnaire jME reliant touches/souris (`Trigger`) aux écouteurs (`ActionListener`, `AnalogListener`). |
| **MotionPath / MotionEvent** | Courbe 3D de points de passage et contrôleur faisant voyager un objet dessus. |
| **Node / Spatial / Geometry** | Hiérarchie du graphe de scène : `Spatial` est la base, `Node` regroupe, `Geometry` affiche un `Mesh`. |
| **ParticleEmitter** | Générateur de particules animées (ici la fumée d'échappement). |
| **PBR (*Physically Based Rendering*)** | Modèle de matériau réaliste combinant couleur (`albedo`), relief (`normal`) et rugosité (`rough`). |
| **Picking (`Ray`)** | Lancer de rayon invisible depuis la souris pour savoir quel objet 3D est cliqué. |
| **Pitch / Yaw** | Angles sphériques de la caméra : inclinaison verticale (`pitch`) et rotation horizontale (`yaw`). |
| **tpf (*Time Per Frame*)** | Temps écoulé en secondes entre deux images successives (~`0.016 s` à 60 FPS). |

## 9.2 Index des 23 fichiers Java du Membre C

| Package | Fichier | Tâche | Chapitre |
|---|---|---|---|
| `(racine)` | `Main.java` | T4.1 | §5.2 |
| `util` | `Constants.java` | T4.1 | §5.1 |
| `app` | `GameState.java`, `WorldPreviewApp.java` | T4.1, T4.4, T4.8, T4.9, Aperçu C | §5.21–5.22 |
| `scene` | `BoardNode.java`, `VehicleNode.java`, `VehicleFactory.java` | T4.2, T4.3, T7.1 | §5.3–5.5 |
| `scene` | `ModelCatalog.java`, `Sky.java`, `BasicLights.java` | T7.1, Ajouts C | §5.12–5.14 |
| `scene` | `Quality.java`, `Theme.java`, `DecorScatter.java`, `GardenTheme.java`, `TownTheme.java` | T7.2, T7.3 | §5.15–5.18 |
| `scene` | `AmbientTraffic.java`, `Effects.java` | T7.5, T7.6 | §5.19–5.20 |
| `control` | `CameraController.java`, `VehicleSelector.java`, `KeyLayout.java`, `InputMapper.java`, `VehicleDriveControl.java` | T4.5, T4.6, T4.7 | §5.6–5.10 |
| `cutscene` | `ExitCutscene.java` | T5.2 | §5.11 |

> **À retenir**  
> Aucun terme technique du code n'est laissé sans explication : ce lexique couvre l'ensemble du vocabulaire POO et 3D du module.
