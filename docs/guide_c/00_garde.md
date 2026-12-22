# Gridlock 3D — Guide complet du Membre C (« Monde 3D »)

> **Résumé du chapitre (3 lignes)**  
> Ce guide explique l'intégralité du module 3D de Gridlock 3D écrit par le Membre C.  
> Il détaille l'architecture, la POO, les choix de conception, le décor et chaque ligne de code Java.  
> Chaque extrait de code est extrait directement des fichiers réels du dépôt par `tools/build_guide_c.py`.

## 0. Page de garde et comment lire ce guide

| Information | Détail |
|---|---|
| **Projet** | Gridlock 3D — Puzzle 3D inspiré de *Rush Hour* |
| **Auteur / Rôle** | Membre C — Couche 3D (`scene/`, `control/`, `cutscene/`, `app/GameState`, `util/Constants`, `Main`) |
| **Langage & Moteur** | Java 21 LTS · jMonkeyEngine 3.9.0-stable · Gradle 8.14 |
| **Niveau** | 3e année informatique — Programmation Orientée Objet (POO) |
| **Source** | Généré automatiquement depuis `src/main/java/ma/estk/gridlock3d/` |

### Comment utiliser ce guide pour réviser la soutenance
1. **Lisez d'abord les chapitres 1 à 4** : vous aurez la vue d'ensemble, les mots techniques de jMonkeyEngine, les concepts de POO demandés par le jury et le pourquoi de chaque décision.
2. **Parcourez ensuite le chapitre 5 fichier par fichier** : chaque bloc Java est copié automatiquement depuis le vrai code source, avec ses vrais numéros de ligne et une explication phrase par phrase.
3. **Relisez les chapitres 6 à 10 avant l'oral** : le design de la carte, les formules de la caméra, la machine à états de conduite et la liste des questions probables du jury vous préparent directement aux questions de soutenance.

> **À retenir**  
> Ce document est un compagnon de code vivant : si un fichier Java change, relancer `python tools/build_guide_c.py` met immédiatement à jour `docs/GUIDE_MEMBRE_C.md` et `docs/GUIDE_MEMBRE_C.pdf`.
