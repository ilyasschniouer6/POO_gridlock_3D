package ma.estk.gridlock3d.scene;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Quad;
import ma.estk.gridlock3d.util.Constants;

/**
 * Thème « Jardin verdoyant » structuré (niveaux 1–10) : parvis et allées en pavés PBR,
 * parterres géométriques de fleurs et haies, bancs symétriques, allées bordées d'arbres et
 * ceinture forestière continue jusqu'à l'horizon sans surface vide.
 * Couche : scène 3D (aucun import de {@code model/}).
 * Concepts POO : polymorphisme (implémente {@link Theme}) et composition ({@link DecorScatter}).
 */
public class GardenTheme implements Theme {

    private static final float GROUND_SIZE = 340f;
    private static final ColorRGBA GRASS_TINT = new ColorRGBA(0.24f, 0.43f, 0.19f, 1.0f);
    private static final ColorRGBA LAWN_PARTERRE_TINT = new ColorRGBA(0.28f, 0.49f, 0.22f, 1.0f);
    private static final ColorRGBA GARDEN_PAVING_TINT = new ColorRGBA(0.95f, 0.91f, 0.84f, 1.0f);
    private static final ColorRGBA CURB_STONE_COLOR = new ColorRGBA(0.76f, 0.72f, 0.65f, 1.0f);
    private static final ColorRGBA HORIZON_COLOR = new ColorRGBA(0.68f, 0.78f, 0.72f, 1.0f);
    private static final ColorRGBA SUN_COLOR = new ColorRGBA(1.0f, 0.91f, 0.74f, 1.0f);

    private static final String[] FLOWERS = {
        Constants.NATURE_DIR + "flowers_1.glb",
        Constants.NATURE_DIR + "flowers_2.glb",
        Constants.NATURE_DIR + "flowers_3.glb"
    };
    private static final String[] SHRUBS = {
        Constants.NATURE_DIR + "bush_2.glb",
        Constants.NATURE_DIR + "bush_3.glb",
        Constants.NATURE_DIR + "bush_1.glb"
    };
    private static final String[] ROCKS = {
        Constants.NATURE_DIR + "rock_1.glb",
        Constants.NATURE_DIR + "rock_2.glb",
        Constants.NATURE_DIR + "rock_3.glb"
    };

    private final ModelCatalog catalog;
    private Node themeNode;

    /**
     * Crée le thème Jardin partageant le catalogue de modèles.
     *
     * @param catalog catalogue de modèles 3D
     */
    public GardenTheme(ModelCatalog catalog) {
        this.catalog = catalog;
    }

    @Override
    public void apply(Node stageNode, AssetManager assetManager, ViewPort viewPort,
                      long seed, Quality quality) {
        cleanup(stageNode);
        this.themeNode = new Node("GardenThemeRoot");
        viewPort.setBackgroundColor(HORIZON_COLOR);

        float exitZ = BoardNode.cellCenter(Constants.EXIT_ROW, Constants.BOARD_SIZE - 1).z;
        buildMeadowGround(assetManager);
        buildStructuredPavingAndWalkways(assetManager, exitZ);

        DecorScatter scatter = new DecorScatter(seed);
        populateParkingBorderFlowerbeds(scatter, exitZ);
        populatePromenadeBenchesAndCorners(scatter, exitZ);
        populateTreeAvenues(scatter, exitZ, quality);
        populateBotanicalQuadrants(scatter, quality);
        populateOuterForestRings(scatter, quality);
        scatter.finalizeBatch(themeNode);

        stageNode.attachChild(themeNode);
    }

    private void buildMeadowGround(AssetManager assetManager) {
        Quad quad = new Quad(GROUND_SIZE, GROUND_SIZE);
        quad.scaleTextureCoordinates(new Vector2f(60f, 60f));
        Geometry ground = new Geometry("GardenMeadowGround", quad);
        ground.setMaterial(createLitColor(assetManager, GRASS_TINT));
        ground.setLocalRotation(new Quaternion().fromAngleAxis(-FastMath.HALF_PI, Vector3f.UNIT_X));
        ground.setLocalTranslation(-GROUND_SIZE / 2f, -0.05f, GROUND_SIZE / 2f);
        themeNode.attachChild(ground);

        // 4 grands parterres gazonnés surélevés encadrant la promenade
        float[][] quadCenters = {{-24f, -24f}, {24f, -24f}, {-24f, 24f}, {24f, 24f}};
        for (int i = 0; i < quadCenters.length; i++) {
            Quad lawn = new Quad(18f, 18f);
            Geometry lawnGeom = new Geometry("GardenLawnParterre_" + i, lawn);
            lawnGeom.setMaterial(createLitColor(assetManager, LAWN_PARTERRE_TINT));
            lawnGeom.setLocalRotation(new Quaternion().fromAngleAxis(-FastMath.HALF_PI, Vector3f.UNIT_X));
            lawnGeom.setLocalTranslation(quadCenters[i][0] - 9f, -0.025f, quadCenters[i][1] + 9f);
            themeNode.attachChild(lawnGeom);
        }
    }

    private void buildStructuredPavingAndWalkways(AssetManager assetManager, float exitZ) {
        // Parvis central en pavés PBR autour du plateau 6x6
        addPavingSlab(assetManager, "GardenCentralPlaza", 19.6f, 19.6f, 0f, 0f, -0.008f);

        // Anneau de promenade en pavés à ±12.5m
        addPavingSlab(assetManager, "WalkLoopN", 27.8f, 2.8f, 0f, -12.5f, -0.004f);
        addPavingSlab(assetManager, "WalkLoopS", 27.8f, 2.8f, 0f, 12.5f, -0.004f);
        addPavingSlab(assetManager, "WalkLoopW", 2.8f, 22.2f, -12.5f, 0f, -0.004f);
        addPavingSlab(assetManager, "WalkLoopE", 2.8f, 22.2f, 12.5f, 0f, -0.004f);

        // Grand anneau extérieur du parc à ±36m
        addPavingSlab(assetManager, "OuterWalkN", 74.6f, 2.6f, 0f, -36f, -0.006f);
        addPavingSlab(assetManager, "OuterWalkS", 74.6f, 2.6f, 0f, 36f, -0.006f);
        addPavingSlab(assetManager, "OuterWalkW", 2.6f, 69.4f, -36f, 0f, -0.006f);
        addPavingSlab(assetManager, "OuterWalkE", 2.6f, 69.4f, 36f, 0f, -0.006f);

        // 4 avenues cardinales en pavés (dont l'allée de sortie Est en face de la ligne 2)
        addPavingSlab(assetManager, "ExitDrivewayPaving", 78f, 3.4f, 45.3f, exitZ, 0.001f);
        addPavingSlab(assetManager, "WestAvenuePaving", 56f, 2.8f, -41.9f, 0f, -0.003f);
        addPavingSlab(assetManager, "NorthAvenuePaving", 2.8f, 56f, 0f, -41.9f, -0.003f);
        addPavingSlab(assetManager, "SouthAvenuePaving", 2.8f, 56f, 0f, 41.9f, -0.003f);

        // Bordures en pierre longeant l'allée de sortie Est
        Material curbMat = createLitColor(assetManager, CURB_STONE_COLOR);
        for (int side = -1; side <= 1; side += 2) {
            Geometry curb = new Geometry("ExitCurb_" + side, new Box(39f, 0.07f, 0.14f));
            curb.setMaterial(curbMat);
            curb.setLocalTranslation(45.3f, 0.07f, exitZ + side * 1.82f);
            themeNode.attachChild(curb);
        }
    }

    private void addPavingSlab(AssetManager assetManager, String name,
                               float widthX, float lengthZ, float centerX, float centerZ, float yPos) {
        Geometry slab = BoardNode.createTiledPavingSurface(
                assetManager, name, widthX, lengthZ, 2.5f, GARDEN_PAVING_TINT, yPos);
        slab.setLocalTranslation(centerX - widthX / 2f, yPos, centerZ + lengthZ / 2f);
        themeNode.attachChild(slab);
    }

    private void populateParkingBorderFlowerbeds(DecorScatter scatter, float exitZ) {
        int idx = 0;
        // Rangées ordonnées de fleurs le long des bordures Nord et Sud du parking
        for (float x = -7.2f; x <= 7.2f; x += 1.2f) {
            placeScaled(scatter, FLOWERS[idx % FLOWERS.length], 0.55f, x, -7.2f, 0f);
            placeScaled(scatter, FLOWERS[(idx + 1) % FLOWERS.length], 0.55f, x, 7.2f, 0f);
            if (Math.abs(x) <= 6.2f) {
                placeScaled(scatter, SHRUBS[idx % 2], 0.85f, x, -8.4f, (idx % 4) * FastMath.HALF_PI);
                placeScaled(scatter, SHRUBS[(idx + 1) % 2], 0.85f, x, 8.4f, (idx % 4) * FastMath.HALF_PI);
            }
            idx++;
        }
        // Bordure Ouest + segments Est hors sortie
        for (float z = -6.0f; z <= 6.0f; z += 1.2f) {
            placeScaled(scatter, FLOWERS[idx % FLOWERS.length], 0.55f, -7.2f, z, 0f);
            if (Math.abs(z) <= 5.2f) {
                placeScaled(scatter, SHRUBS[idx % 2], 0.85f, -8.4f, z, 0f);
            }
            if (Math.abs(z - exitZ) > 2.2f) {
                placeScaled(scatter, FLOWERS[(idx + 2) % FLOWERS.length], 0.55f, 7.2f, z, 0f);
                placeScaled(scatter, SHRUBS[idx % 2], 0.85f, 8.4f, z, 0f);
            }
            idx++;
        }
    }

    private void populatePromenadeBenchesAndCorners(DecorScatter scatter, float exitZ) {
        // 8 bancs placés symétriquement sur le parvis, tournés vers l'allée/plateau
        placeBench(scatter, -4.0f, -10.5f, 0f);
        placeBench(scatter, 4.0f, -10.5f, 0f);
        placeBench(scatter, -4.0f, 10.5f, FastMath.PI);
        placeBench(scatter, 4.0f, 10.5f, FastMath.PI);
        placeBench(scatter, -10.5f, -4.0f, FastMath.HALF_PI);
        placeBench(scatter, -10.5f, 4.0f, FastMath.HALF_PI);
        placeBench(scatter, 10.5f, -5.5f, -FastMath.HALF_PI);
        placeBench(scatter, 10.5f, 4.5f, -FastMath.HALF_PI);

        // 4 rocailles décoratives aux angles du parvis et de la promenade
        float[][] corners = {{-9.2f, -9.2f}, {9.2f, -9.2f}, {-9.2f, 9.2f}, {9.2f, 9.2f}};
        for (int i = 0; i < corners.length; i++) {
            float cx = corners[i][0];
            float cz = corners[i][1];
            placeScaled(scatter, ROCKS[i % ROCKS.length], 1.15f, cx, cz, i * 0.9f);
            placeScaled(scatter, Constants.NATURE_DIR + "bush_1.glb", 1.55f,
                    cx + Math.signum(cx) * 1.1f, cz + Math.signum(cz) * 1.1f, 0f);
        }

        // Haies d'honneur le long des côtés extérieurs de la promenade (hors couloirs d'avenues)
        for (float d = 4.2f; d <= 10.2f; d += 2.0f) {
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sz = -1; sz <= 1; sz += 2) {
                    placeScaled(scatter, Constants.NATURE_DIR + "bush_1.glb", 1.15f,
                            sx * d, sz * 14.3f, 0f);
                    if (sx < 0 || Math.abs(sz * d - exitZ) > 2.6f) {
                        placeScaled(scatter, Constants.NATURE_DIR + "bush_2.glb", 0.75f,
                                sx * 14.3f, sz * d, 0f);
                    }
                }
            }
        }
    }

    private void populateTreeAvenues(DecorScatter scatter, float exitZ, Quality quality) {
        int step = (quality == Quality.LOW) ? 10 : 6;
        // Double rangée d'arbres longeant l'avenue de sortie Est
        for (int x = 16; x <= 72; x += step) {
            String tree = ((x / step) % 2 == 0)
                    ? Constants.NATURE_DIR + "tree_oak_2.glb"
                    : Constants.NATURE_DIR + "tree_pine_1.glb";
            float h = ((x / step) % 2 == 0) ? 5.6f : 7.8f;
            placeScaled(scatter, tree, h, x, exitZ - 3.6f, x * 0.3f);
            placeScaled(scatter, tree, h, x, exitZ + 3.6f, -x * 0.3f);
            placeScaled(scatter, FLOWERS[x % FLOWERS.length], 0.55f, x + 2.5f, exitZ - 2.3f, 0f);
            placeScaled(scatter, FLOWERS[(x + 1) % FLOWERS.length], 0.55f, x + 2.5f, exitZ + 2.3f, 0f);
        }

        // Rangées d'arbres bordant les avenues Ouest, Nord et Sud
        for (int d = 17; d <= 65; d += step) {
            String tree = ((d / step) % 2 == 0)
                    ? Constants.NATURE_DIR + "tree_oak_2.glb"
                    : Constants.NATURE_DIR + "tree_pine_1.glb";
            float h = ((d / step) % 2 == 0) ? 5.4f : 7.5f;
            placeScaled(scatter, tree, h, -d, -3.2f, d * 0.2f);
            placeScaled(scatter, tree, h, -d, 3.2f, -d * 0.2f);
            placeScaled(scatter, tree, h, -3.2f, -d, d * 0.4f);
            placeScaled(scatter, tree, h, 3.2f, -d, -d * 0.4f);
            placeScaled(scatter, tree, h, -3.2f, d, d * 0.6f);
            placeScaled(scatter, tree, h, 3.2f, d, -d * 0.6f);
        }
    }

    private void populateBotanicalQuadrants(DecorScatter scatter, Quality quality) {
        // 4 grands chênes emblématiques (tree_oak_1 limité à 4 pour garder >= 45 FPS) au centre des 4 jardins
        float[][] heroCenters = {{-24f, -24f}, {24f, -24f}, {-24f, 24f}, {24f, 24f}};
        for (int q = 0; q < heroCenters.length; q++) {
            float cx = heroCenters[q][0];
            float cz = heroCenters[q][1];
            placeScaled(scatter, Constants.NATURE_DIR + "tree_oak_1.glb", 9.6f, cx, cz, q * 1.1f);

            // Cercle géométrique de rochers, fleurs et bancs autour de chaque grand chêne
            for (int k = 0; k < 8; k++) {
                float angle = k * FastMath.QUARTER_PI;
                placeScaled(scatter, FLOWERS[k % FLOWERS.length], 0.62f,
                        cx + 3.2f * FastMath.cos(angle), cz + 3.2f * FastMath.sin(angle), angle);
                if (k % 2 == 0) {
                    placeScaled(scatter, ROCKS[k % ROCKS.length], 0.9f,
                            cx + 4.4f * FastMath.cos(angle + 0.2f), cz + 4.4f * FastMath.sin(angle + 0.2f), angle);
                }
            }

            // Parterres géométriques de touffes d'herbe, buissons et arbres d'ornement dans tout le quadrant
            float gridStep = (quality == Quality.LOW) ? 6.0f : 4.2f;
            for (float dx = -8.5f; dx <= 8.5f; dx += gridStep) {
                for (float dz = -8.5f; dz <= 8.5f; dz += gridStep) {
                    if (Math.abs(dx) < 3.6f && Math.abs(dz) < 3.6f) {
                        continue;
                    }
                    float px = cx + dx;
                    float pz = cz + dz;
                    if (Math.abs(dx) >= 7.0f && Math.abs(dz) >= 7.0f) {
                        String cornerTree = ((Math.round(px + pz)) % 2 == 0)
                                ? Constants.NATURE_DIR + "tree_pine_1.glb"
                                : Constants.NATURE_DIR + "tree_oak_2.glb";
                        placeScaled(scatter, cornerTree, 6.8f, px, pz, (px + pz) * 0.1f);
                    } else if (((int) Math.abs(Math.round(dx + dz))) % 2 == 0) {
                        placeScaled(scatter, SHRUBS[((int) Math.abs(Math.round(dx))) % SHRUBS.length],
                                0.95f, px, pz, dx * 0.5f);
                    } else {
                        placeScaled(scatter, Constants.NATURE_DIR + "grass_tuft.glb",
                                0.55f, px, pz, dz * 0.4f);
                    }
                }
            }
        }
    }

    private void populateOuterForestRings(DecorScatter scatter, Quality quality) {
        // Anneaux forestiers structurés jusqu'à 126m pour ne laisser aucune zone vide vers le ciel
        float[] radii = {43f, 52f, 62f, 74f, 88f, 104f, 122f};
        float exitZ = BoardNode.cellCenter(Constants.EXIT_ROW, Constants.BOARD_SIZE - 1).z;

        for (int rIdx = 0; rIdx < radii.length; rIdx++) {
            float radius = radii[rIdx];
            int segments = Math.round((24 + rIdx * 10) * Math.max(0.55f, quality.getDensityMultiplier()));
            float treeHeight = 8.2f + rIdx * 0.85f;
            for (int i = 0; i < segments; i++) {
                float angle = (FastMath.TWO_PI * i) / segments + (rIdx % 2) * (FastMath.PI / segments);
                float x = radius * FastMath.cos(angle);
                float z = radius * FastMath.sin(angle);
                // Ne jamais bloquer les 4 avenues cardinales
                if (Math.abs(x) < 4.5f || (x > 0 && Math.abs(z - exitZ) < 4.8f) || (x < 0 && Math.abs(z) < 4.5f)) {
                    continue;
                }
                String path = ((i + rIdx) % 2 == 0)
                        ? Constants.NATURE_DIR + "tree_pine_1.glb"
                        : Constants.NATURE_DIR + "tree_oak_2.glb";
                placeScaled(scatter, path, treeHeight, x, z, angle);

                if (rIdx < 3 && i % 2 == 0) {
                    placeScaled(scatter, Constants.NATURE_DIR + "bush_1.glb", 1.8f,
                            (radius - 2.6f) * FastMath.cos(angle), (radius - 2.6f) * FastMath.sin(angle), angle);
                }
            }
        }
    }

    private void placeBench(DecorScatter scatter, float x, float z, float rotY) {
        Spatial bench = catalog.loadNormalizedByHeight(Constants.NATURE_DIR + "bench.glb", 0.95f);
        bench.rotate(0f, rotY, 0f);
        scatter.placeExact(bench, new Vector3f(x, 0f, z));
    }

    private void placeScaled(DecorScatter scatter, String assetPath, float height,
                             float x, float z, float rotY) {
        Spatial item = catalog.loadNormalizedByHeight(assetPath, height);
        if (rotY != 0f) {
            item.rotate(0f, rotY, 0f);
        }
        scatter.placeExact(item, new Vector3f(x, 0f, z));
    }

    private Material createLitColor(AssetManager assetManager, ColorRGBA color) {
        Material mat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        mat.setBoolean("UseMaterialColors", true);
        mat.setColor("Diffuse", color);
        mat.setColor("Ambient", color.mult(0.82f));
        return mat;
    }

    @Override
    public ColorRGBA sunColor() {
        return SUN_COLOR;
    }

    @Override
    public ColorRGBA horizonColor() {
        return HORIZON_COLOR;
    }

    @Override
    public boolean isTown() {
        return false;
    }

    @Override
    public void cleanup(Node stageNode) {
        if (themeNode != null && stageNode != null) {
            stageNode.detachChild(themeNode);
            themeNode.detachAllChildren();
            themeNode = null;
        }
    }
}
