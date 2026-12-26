package ma.estk.gridlock3d.scene;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Quad;
import com.jme3.texture.Texture;
import ma.estk.gridlock3d.util.Constants;

/**
 * Représentation 3D du plateau de parking 6×6 : dallage en pavés PBR, marquage des 36 places,
 * bordures en pierre et voie de sortie Est sur la ligne 2.
 * Couche : scène 3D (aucune règle de jeu ni dépendance vers {@code model/}).
 * Concepts POO : héritage ({@code extends Node}) et encapsulation de la construction géométrique.
 */
public class BoardNode extends Node {

    private static final float PAVING_TILE_METERS = 2.6f;
    private static final ColorRGBA BOARD_PAVING_TINT = new ColorRGBA(0.86f, 0.86f, 0.88f, 1.0f);
    private static final ColorRGBA GRID_LINE_COLOR = new ColorRGBA(0.92f, 0.92f, 0.88f, 1.0f);
    private static final ColorRGBA WALL_COLOR = new ColorRGBA(0.76f, 0.74f, 0.70f, 1.0f);
    private static final ColorRGBA EXIT_MARK_COLOR = new ColorRGBA(0.22f, 0.78f, 0.36f, 1.0f);
    private static final ColorRGBA EXIT_GUIDE_COLOR = new ColorRGBA(0.92f, 0.76f, 0.25f, 1.0f);

    /**
     * Construit le plateau 3D complet avec sol en pavés PBR, places tracées et bordures.
     *
     * @param assetManager gestionnaire d'assets jME utilisé pour créer les matériaux
     */
    public BoardNode(AssetManager assetManager) {
        super("BoardNode");
        buildFloor(assetManager);
        buildGridLines(assetManager);
        buildWalls(assetManager);
        buildExitMarker(assetManager);
    }

    /**
     * Crée un matériau éclairé à base des textures PBR de pavés ({@code paving_albedo/normal}).
     *
     * @param assetManager gestionnaire d'assets jME
     * @param tint         teinte diffuse appliquée aux pavés
     * @return matériau configuré prêt à être partagé par le plateau et les thèmes
     */
    public static Material createPavingMaterial(AssetManager assetManager, ColorRGBA tint) {
        Material mat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        mat.setBoolean("UseMaterialColors", true);
        mat.setColor("Diffuse", tint);
        mat.setColor("Ambient", tint.mult(0.85f));
        mat.setColor("Specular", new ColorRGBA(0.18f, 0.18f, 0.18f, 1.0f));
        mat.setFloat("Shininess", 8f);
        try {
            Texture albedo = assetManager.loadTexture(Constants.GROUND_PAVING_ALBEDO);
            albedo.setWrap(Texture.WrapMode.Repeat);
            mat.setTexture("DiffuseMap", albedo);

            Texture normal = assetManager.loadTexture(Constants.GROUND_PAVING_NORMAL);
            normal.setWrap(Texture.WrapMode.Repeat);
            mat.setTexture("NormalMap", normal);
        } catch (Exception ignored) {
            // Repli propre sur la couleur unie éclairée si la texture manque
        }
        return mat;
    }

    /**
     * Crée une dalle horizontale en pavés PBR dont la répétition UV reste proportionnelle à la taille réelle.
     *
     * @param assetManager gestionnaire d'assets jME
     * @param name         nom du maillage dans le graphe de scène
     * @param widthX       largeur suivant X (en unités monde)
     * @param lengthZ      longueur suivant Z (en unités monde)
     * @param tileMeters   taille d'une tuile de texture en unités monde
     * @param tint         teinte diffuse
     * @param yPos         altitude verticale Y
     * @return géométrie horizontale prête à être attachée
     */
    public static Geometry createTiledPavingSurface(AssetManager assetManager, String name,
                                                    float widthX, float lengthZ,
                                                    float tileMeters, ColorRGBA tint, float yPos) {
        Quad quad = new Quad(widthX, lengthZ);
        quad.scaleTextureCoordinates(new Vector2f(widthX / tileMeters, lengthZ / tileMeters));
        Geometry geom = new Geometry(name, quad);
        geom.setMaterial(createPavingMaterial(assetManager, tint));
        geom.setLocalRotation(new Quaternion().fromAngleAxis(-FastMath.HALF_PI, Vector3f.UNIT_X));
        geom.setLocalTranslation(-widthX / 2.0f, yPos, lengthZ / 2.0f);
        return geom;
    }

    /**
     * Calcule la position 3D au sol (y = 0) du centre d'une case donnée.
     *
     * @param row ligne de la case [0..5] (Nord vers Sud)
     * @param col colonne de la case [0..5] (Ouest vers Est)
     * @return coordonnées 3D au centre de la case
     */
    public static Vector3f cellCenter(int row, int col) {
        float halfOffset = (Constants.BOARD_SIZE - 1) / 2.0f;
        float x = (col - halfOffset) * Constants.CELL;
        float z = (row - halfOffset) * Constants.CELL;
        return new Vector3f(x, 0f, z);
    }

    /**
     * Convertit une coordonnée monde {@code X} en indice de colonne [0..5].
     *
     * @param worldX coordonnée X sur le plan du plateau
     * @return indice de colonne arrondi à la case la plus proche
     */
    public static int worldXToCol(float worldX) {
        float halfOffset = (Constants.BOARD_SIZE - 1) / 2.0f;
        return Math.round((worldX / Constants.CELL) + halfOffset);
    }

    /**
     * Convertit une coordonnée monde {@code Z} en indice de ligne [0..5].
     *
     * @param worldZ coordonnée Z sur le plan du plateau
     * @return indice de ligne arrondi à la case la plus proche
     */
    public static int worldZToRow(float worldZ) {
        float halfOffset = (Constants.BOARD_SIZE - 1) / 2.0f;
        return Math.round((worldZ / Constants.CELL) + halfOffset);
    }

    /**
     * Calcule la position 3D au sol (y = 0) du centre d'un véhicule multi-cases.
     *
     * @param row        ligne de la case d'ancrage
     * @param col        colonne de la case d'ancrage
     * @param length     longueur en cases (2 ou 3)
     * @param horizontal {@code true} si orienté Est-Ouest, {@code false} si Nord-Sud
     * @return coordonnées 3D au centre du véhicule
     */
    public static Vector3f vehicleCenter(int row, int col, int length, boolean horizontal) {
        float centerRow = horizontal ? row : row + (length - 1) / 2.0f;
        float centerCol = horizontal ? col + (length - 1) / 2.0f : col;
        float halfOffset = (Constants.BOARD_SIZE - 1) / 2.0f;
        float x = (centerCol - halfOffset) * Constants.CELL;
        float z = (centerRow - halfOffset) * Constants.CELL;
        return new Vector3f(x, 0f, z);
    }

    // POO : encapsulation — sous-méthodes privées dédiées chacune à une partie du plateau
    private void buildFloor(AssetManager assetManager) {
        float fullHalf = Constants.BOARD_WORLD_SIZE / 2.0f + Constants.WALL_THICKNESS;
        float halfThick = Constants.BOARD_THICKNESS / 2.0f;
        Box baseBox = new Box(fullHalf, halfThick, fullHalf);
        Geometry baseGeom = new Geometry("BoardBase", baseBox);
        baseGeom.setMaterial(createLitColor(assetManager, new ColorRGBA(0.32f, 0.32f, 0.34f, 1.0f)));
        baseGeom.setLocalTranslation(0f, -halfThick, 0f);
        attachChild(baseGeom);

        Geometry pavingTop = createTiledPavingSurface(
                assetManager, "BoardPavingSurface",
                Constants.BOARD_WORLD_SIZE, Constants.BOARD_WORLD_SIZE,
                PAVING_TILE_METERS, BOARD_PAVING_TINT, 0.004f);
        attachChild(pavingTop);
    }

    private void buildGridLines(AssetManager assetManager) {
        Material lineMat = createUnshadedColor(assetManager, GRID_LINE_COLOR);
        float halfBoard = Constants.BOARD_WORLD_SIZE / 2.0f;
        float halfLineW = 0.025f;
        float lineY = 0.010f;

        for (int i = 0; i <= Constants.BOARD_SIZE; i++) {
            float coord = -halfBoard + i * Constants.CELL;
            Geometry lineX = new Geometry("GridH_" + i, new Box(halfBoard, 0.004f, halfLineW));
            lineX.setMaterial(lineMat);
            lineX.setLocalTranslation(0f, lineY, coord);
            attachChild(lineX);

            Geometry lineZ = new Geometry("GridV_" + i, new Box(halfLineW, 0.004f, halfBoard));
            lineZ.setMaterial(lineMat);
            lineZ.setLocalTranslation(coord, lineY, 0f);
            attachChild(lineZ);
        }

        // Petits repères jaunes sur l'allée de sortie (ligne 2)
        float exitZ = cellCenter(Constants.EXIT_ROW, Constants.BOARD_SIZE - 1).z;
        Material guideMat = createUnshadedColor(assetManager, EXIT_GUIDE_COLOR);
        for (int c = 3; c < Constants.BOARD_SIZE; c++) {
            Vector3f center = cellCenter(Constants.EXIT_ROW, c);
            Geometry dash = new Geometry("ExitDash_" + c, new Box(0.28f, 0.004f, 0.05f));
            dash.setMaterial(guideMat);
            dash.setLocalTranslation(center.x, lineY + 0.002f, exitZ);
            attachChild(dash);
        }
    }

    private void buildWalls(AssetManager assetManager) {
        Material wallMat = createPavingMaterial(assetManager, WALL_COLOR);
        float halfBoard = Constants.BOARD_WORLD_SIZE / 2.0f;
        float halfThick = Constants.WALL_THICKNESS / 2.0f;
        float halfHeight = Constants.WALL_HEIGHT / 2.0f;
        float fullHalfLen = halfBoard + Constants.WALL_THICKNESS;
        attachWall("WallNorth", wallMat, fullHalfLen, halfHeight, halfThick,
                0f, halfHeight, -(halfBoard + halfThick));
        attachWall("WallSouth", wallMat, fullHalfLen, halfHeight, halfThick,
                0f, halfHeight, halfBoard + halfThick);
        attachWall("WallWest", wallMat, halfThick, halfHeight, halfBoard,
                -(halfBoard + halfThick), halfHeight, 0f);
        buildEastSplitWall(wallMat, halfBoard, halfThick, halfHeight);
    }

    private void buildEastSplitWall(Material wallMat, float halfBoard, float halfThick, float halfHeight) {
        float eastX = halfBoard + halfThick;
        float northLen = Constants.EXIT_ROW * Constants.CELL;
        if (northLen > 0f) {
            attachWall("WallEastNorth", wallMat, halfThick, halfHeight, northLen / 2.0f,
                    eastX, halfHeight, -halfBoard + northLen / 2.0f);
        }
        float southLen = (Constants.BOARD_SIZE - 1 - Constants.EXIT_ROW) * Constants.CELL;
        if (southLen > 0f) {
            attachWall("WallEastSouth", wallMat, halfThick, halfHeight, southLen / 2.0f,
                    eastX, halfHeight, halfBoard - southLen / 2.0f);
        }
    }

    private void buildExitMarker(AssetManager assetManager) {
        float halfBoard = Constants.BOARD_WORLD_SIZE / 2.0f;
        float exitZ = cellCenter(Constants.EXIT_ROW, Constants.BOARD_SIZE - 1).z;
        float halfX = Constants.WALL_THICKNESS / 2.0f;
        float halfZ = (Constants.CELL / 2.0f) - 0.08f;
        Geometry exitGeom = new Geometry("ExitMarker", new Box(halfX, 0.012f, halfZ));
        exitGeom.setMaterial(createUnshadedColor(assetManager, EXIT_MARK_COLOR));
        exitGeom.setLocalTranslation(halfBoard + halfX, 0.012f, exitZ);
        attachChild(exitGeom);
    }

    private void attachWall(String name, Material mat, float halfX, float halfY, float halfZ,
                            float posX, float posY, float posZ) {
        Geometry wall = new Geometry(name, new Box(halfX, halfY, halfZ));
        wall.setMaterial(mat);
        wall.setLocalTranslation(posX, posY, posZ);
        attachChild(wall);
    }

    private Material createLitColor(AssetManager assetManager, ColorRGBA color) {
        Material mat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        mat.setBoolean("UseMaterialColors", true);
        mat.setColor("Diffuse", color);
        mat.setColor("Ambient", color.mult(0.8f));
        return mat;
    }

    private Material createUnshadedColor(AssetManager assetManager, ColorRGBA color) {
        Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setColor("Color", color);
        return mat;
    }
}
