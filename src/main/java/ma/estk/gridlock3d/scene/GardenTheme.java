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
import com.jme3.scene.shape.Cylinder;
import com.jme3.scene.shape.Quad;
import com.jme3.texture.Texture;
import ma.estk.gridlock3d.util.Constants;

/**
 * Thème « Jardin botanique » réaliste et structuré (niveaux 1–10) :
 * pelouses en gazon PBR ({@code grass_albedo/normal}), parvis et allées en pavés PBR bordés
 * de margelles en pierre, portail d'entrée/sortie Est avec piliers et lanternes, 4 parterres
 * symétriques avec bancs et grands chênes, bornes lumineuses et ceinture forestière étagée.
 * Couche : scène 3D (aucun import de {@code model/}).
 * Concepts POO : polymorphisme (implémente {@link Theme}) et composition ({@link DecorScatter}).
 */
public class GardenTheme implements Theme {

    private static final float GROUND_SIZE = 340f;
    private static final float MEADOW_TILE_METERS = 7.5f;
    private static final float PARTERRE_TILE_METERS = 5.5f;
    private static final ColorRGBA GRASS_BASE_TINT = new ColorRGBA(0.76f, 0.86f, 0.72f, 1.0f);
    private static final ColorRGBA LAWN_PARTERRE_TINT = new ColorRGBA(0.92f, 1.0f, 0.86f, 1.0f);
    private static final ColorRGBA GRASS_FALLBACK_COLOR = new ColorRGBA(0.20f, 0.34f, 0.16f, 1.0f);
    private static final ColorRGBA GARDEN_PAVING_TINT = new ColorRGBA(0.96f, 0.92f, 0.85f, 1.0f);
    private static final ColorRGBA WALKWAY_PAVING_TINT = new ColorRGBA(0.90f, 0.86f, 0.78f, 1.0f);
    private static final ColorRGBA CURB_STONE_COLOR = new ColorRGBA(0.74f, 0.70f, 0.62f, 1.0f);
    private static final ColorRGBA PILLAR_STONE_COLOR = new ColorRGBA(0.80f, 0.76f, 0.69f, 1.0f);
    private static final ColorRGBA LANTERN_METAL_COLOR = new ColorRGBA(0.18f, 0.20f, 0.21f, 1.0f);
    private static final ColorRGBA LANTERN_GLOW_COLOR = new ColorRGBA(1.0f, 0.90f, 0.62f, 1.0f);
    private static final ColorRGBA HORIZON_COLOR = new ColorRGBA(0.66f, 0.75f, 0.68f, 1.0f);
    private static final ColorRGBA SUN_COLOR = new ColorRGBA(1.0f, 0.92f, 0.76f, 1.0f);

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
        buildMeadowAndParterres(assetManager);
        buildStructuredPavingAndCurbs(assetManager, exitZ);
        buildExitGateAndBollards(assetManager, exitZ);

        DecorScatter scatter = new DecorScatter(seed);
        populateParkingBorderFlowerbeds(scatter, exitZ);
        populatePromenadeBenchesAndCorners(scatter, exitZ);
        populateTreeAvenues(scatter, exitZ, quality);
        populateBotanicalQuadrants(scatter, assetManager, quality);
        populateOuterForestRings(scatter, quality);
        scatter.finalizeBatch(themeNode);

        stageNode.attachChild(themeNode);
    }

    private void buildMeadowAndParterres(AssetManager assetManager) {
        Quad quad = new Quad(GROUND_SIZE, GROUND_SIZE);
        float meadowRepeats = GROUND_SIZE / MEADOW_TILE_METERS;
        quad.scaleTextureCoordinates(new Vector2f(meadowRepeats, meadowRepeats));
        Geometry ground = new Geometry("GardenMeadowGround", quad);
        ground.setMaterial(createGrassMaterial(assetManager, GRASS_BASE_TINT));
        ground.setLocalRotation(new Quaternion().fromAngleAxis(-FastMath.HALF_PI, Vector3f.UNIT_X));
        ground.setLocalTranslation(-GROUND_SIZE / 2f, -0.05f, GROUND_SIZE / 2f);
        themeNode.attachChild(ground);

        Material curbMat = createLitColor(assetManager, CURB_STONE_COLOR);
        Material lawnMat = createGrassMaterial(assetManager, LAWN_PARTERRE_TINT);

        // 4 grands parterres gazonnés (gazon PBR taillé) entourés de margelles en pierre
        float[][] quadCenters = {{-24f, -24f}, {24f, -24f}, {-24f, 24f}, {24f, 24f}};
        float parterreSize = 18.2f;
        float parterreRepeats = parterreSize / PARTERRE_TILE_METERS;
        for (int i = 0; i < quadCenters.length; i++) {
            float cx = quadCenters[i][0];
            float cz = quadCenters[i][1];
            Quad lawn = new Quad(parterreSize, parterreSize);
            lawn.scaleTextureCoordinates(new Vector2f(parterreRepeats, parterreRepeats));
            Geometry lawnGeom = new Geometry("GardenLawnParterre_" + i, lawn);
            lawnGeom.setMaterial(lawnMat);
            lawnGeom.setLocalRotation(new Quaternion().fromAngleAxis(-FastMath.HALF_PI, Vector3f.UNIT_X));
            lawnGeom.setLocalTranslation(cx - parterreSize / 2f, -0.022f, cz + parterreSize / 2f);
            themeNode.attachChild(lawnGeom);

            addRectCurbFrame("ParterreCurb_" + i, curbMat, cx, cz, parterreSize, parterreSize, 0.14f, 0.22f);
        }
    }

    private Material createGrassMaterial(AssetManager assetManager, ColorRGBA tint) {
        Material mat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        mat.setBoolean("UseMaterialColors", true);
        mat.setColor("Specular", new ColorRGBA(0.06f, 0.08f, 0.05f, 1.0f));
        mat.setFloat("Shininess", 4.0f);
        try {
            Texture albedo = assetManager.loadTexture(Constants.GROUND_GRASS_ALBEDO);
            albedo.setWrap(Texture.WrapMode.Repeat);
            albedo.setMinFilter(Texture.MinFilter.Trilinear);
            albedo.setMagFilter(Texture.MagFilter.Bilinear);
            albedo.setAnisotropicFilter(4);
            mat.setTexture("DiffuseMap", albedo);

            Texture normal = assetManager.loadTexture(Constants.GROUND_GRASS_NORMAL);
            normal.setWrap(Texture.WrapMode.Repeat);
            normal.setMinFilter(Texture.MinFilter.Trilinear);
            normal.setAnisotropicFilter(4);
            mat.setTexture("NormalMap", normal);

            mat.setColor("Diffuse", tint);
            mat.setColor("Ambient", tint.mult(0.86f));
        } catch (Exception ignored) {
            mat.setColor("Diffuse", GRASS_FALLBACK_COLOR);
            mat.setColor("Ambient", GRASS_FALLBACK_COLOR.mult(0.84f));
        }
        return mat;
    }

    private void buildStructuredPavingAndCurbs(AssetManager assetManager, float exitZ) {
        Material curbMat = createLitColor(assetManager, CURB_STONE_COLOR);

        // Parvis central en pavés PBR autour du plateau 6x6 avec bordure en pierre (ouverte sur la sortie Est)
        addPavingSlab(assetManager, "GardenCentralPlaza", 19.8f, 19.8f, 0f, 0f, -0.008f, GARDEN_PAVING_TINT);
        addRectCurbFrameOpenEast("CentralPlazaCurb", curbMat, 0f, 0f, 19.8f, 19.8f, 0.08f, 0.18f, exitZ, 1.94f);

        // Anneau de promenade en pavés à ±12.5m
        addPavingSlab(assetManager, "WalkLoopN", 27.8f, 2.8f, 0f, -12.5f, -0.004f, WALKWAY_PAVING_TINT);
        addPavingSlab(assetManager, "WalkLoopS", 27.8f, 2.8f, 0f, 12.5f, -0.004f, WALKWAY_PAVING_TINT);
        addPavingSlab(assetManager, "WalkLoopW", 2.8f, 22.2f, -12.5f, 0f, -0.004f, WALKWAY_PAVING_TINT);
        addPavingSlab(assetManager, "WalkLoopE", 2.8f, 22.2f, 12.5f, 0f, -0.004f, WALKWAY_PAVING_TINT);

        // Grand anneau extérieur du parc à ±36m
        addPavingSlab(assetManager, "OuterWalkN", 74.6f, 2.6f, 0f, -36f, -0.006f, WALKWAY_PAVING_TINT);
        addPavingSlab(assetManager, "OuterWalkS", 74.6f, 2.6f, 0f, 36f, -0.006f, WALKWAY_PAVING_TINT);
        addPavingSlab(assetManager, "OuterWalkW", 2.6f, 69.4f, -36f, 0f, -0.006f, WALKWAY_PAVING_TINT);
        addPavingSlab(assetManager, "OuterWalkE", 2.6f, 69.4f, 36f, 0f, -0.006f, WALKWAY_PAVING_TINT);

        // 4 avenues cardinales en pavés (allée de sortie Est parfaitement alignée sur EXIT_ROW)
        addPavingSlab(assetManager, "ExitDrivewayPaving", 78f, 3.6f, 45.3f, exitZ, 0.001f, GARDEN_PAVING_TINT);
        addPavingSlab(assetManager, "WestAvenuePaving", 56f, 2.8f, -41.9f, 0f, -0.003f, WALKWAY_PAVING_TINT);
        addPavingSlab(assetManager, "NorthAvenuePaving", 2.8f, 56f, 0f, -41.9f, -0.003f, WALKWAY_PAVING_TINT);
        addPavingSlab(assetManager, "SouthAvenuePaving", 2.8f, 56f, 0f, 41.9f, -0.003f, WALKWAY_PAVING_TINT);

        // Margelles continues en pierre bordant l'allée de sortie Est
        for (int side = -1; side <= 1; side += 2) {
            Geometry curb = new Geometry("ExitCurb_" + side, new Box(39f, 0.09f, 0.16f));
            curb.setMaterial(curbMat);
            curb.setLocalTranslation(45.3f, 0.09f, exitZ + side * 1.94f);
            themeNode.attachChild(curb);
        }
    }

    private void buildExitGateAndBollards(AssetManager assetManager, float exitZ) {
        Material stoneMat = createLitColor(assetManager, PILLAR_STONE_COLOR);
        Material metalMat = createLitColor(assetManager, LANTERN_METAL_COLOR);
        Material glowMat = createUnshadedColor(assetManager, LANTERN_GLOW_COLOR);

        // Deux piliers d'entrée/sortie en pierre avec lanternes encadrant la sortie Est
        for (int side = -1; side <= 1; side += 2) {
            float pz = exitZ + side * 2.10f;
            Node pillar = new Node("ExitGatePillar_" + side);
            Geometry base = new Geometry("PillarBase", new Box(0.46f, 0.16f, 0.46f));
            base.setMaterial(stoneMat);
            base.setLocalTranslation(0f, 0.16f, 0f);
            pillar.attachChild(base);

            Geometry shaft = new Geometry("PillarShaft", new Box(0.36f, 1.05f, 0.36f));
            shaft.setMaterial(stoneMat);
            shaft.setLocalTranslation(0f, 1.21f, 0f);
            pillar.attachChild(shaft);

            Geometry cap = new Geometry("PillarCap", new Box(0.48f, 0.10f, 0.48f));
            cap.setMaterial(stoneMat);
            cap.setLocalTranslation(0f, 2.36f, 0f);
            pillar.attachChild(cap);

            Geometry lampFrame = new Geometry("PillarLampFrame", new Box(0.20f, 0.24f, 0.20f));
            lampFrame.setMaterial(metalMat);
            lampFrame.setLocalTranslation(0f, 2.68f, 0f);
            pillar.attachChild(lampFrame);

            Geometry lampGlass = new Geometry("PillarLampGlow", new Box(0.16f, 0.18f, 0.16f));
            lampGlass.setMaterial(glowMat);
            lampGlass.setLocalTranslation(0f, 2.68f, 0f);
            pillar.attachChild(lampGlass);

            pillar.setLocalTranslation(7.05f, 0f, pz);
            themeNode.attachChild(pillar);
        }

        // Bornes lumineuses basses le long de l'allée de sortie Est
        for (float x = 14.5f; x <= 44.5f; x += 7.5f) {
            for (int side = -1; side <= 1; side += 2) {
                attachGardenBollard(metalMat, glowMat, x, exitZ + side * 2.15f);
            }
        }
        // Bornes aux 4 coins du parvis central
        float[][] corners = {{-9.5f, -9.5f}, {9.5f, -9.5f}, {-9.5f, 9.5f}, {9.5f, 9.5f}};
        for (float[] c : corners) {
            attachGardenBollard(metalMat, glowMat, c[0], c[1]);
        }
    }

    private void attachGardenBollard(Material metalMat, Material glowMat, float x, float z) {
        Node bollard = new Node("GardenBollard");
        Geometry post = new Geometry("Post", new Cylinder(6, 10, 0.10f, 0.85f, true));
        post.setMaterial(metalMat);
        post.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        post.setLocalTranslation(0f, 0.425f, 0f);
        bollard.attachChild(post);

        Geometry lamp = new Geometry("Lamp", new Cylinder(6, 10, 0.085f, 0.18f, true));
        lamp.setMaterial(glowMat);
        lamp.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        lamp.setLocalTranslation(0f, 0.90f, 0f);
        bollard.attachChild(lamp);

        Geometry cap = new Geometry("Cap", new Cylinder(6, 10, 0.13f, 0.06f, true));
        cap.setMaterial(metalMat);
        cap.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
        cap.setLocalTranslation(0f, 1.01f, 0f);
        bollard.attachChild(cap);

        bollard.setLocalTranslation(x, 0f, z);
        themeNode.attachChild(bollard);
    }

    private void addRectCurbFrame(String prefix, Material mat, float cx, float cz,
                                  float widthX, float lengthZ, float height, float thick) {
        float halfH = height / 2f;
        float halfT = thick / 2f;
        float halfW = widthX / 2f;
        float halfL = lengthZ / 2f;

        Geometry n = new Geometry(prefix + "_N", new Box(halfW + thick, halfH, halfT));
        n.setMaterial(mat);
        n.setLocalTranslation(cx, halfH, cz - halfL - halfT);
        themeNode.attachChild(n);

        Geometry s = new Geometry(prefix + "_S", new Box(halfW + thick, halfH, halfT));
        s.setMaterial(mat);
        s.setLocalTranslation(cx, halfH, cz + halfL + halfT);
        themeNode.attachChild(s);

        Geometry w = new Geometry(prefix + "_W", new Box(halfT, halfH, halfL));
        w.setMaterial(mat);
        w.setLocalTranslation(cx - halfW - halfT, halfH, cz);
        themeNode.attachChild(w);

        Geometry e = new Geometry(prefix + "_E", new Box(halfT, halfH, halfL));
        e.setMaterial(mat);
        e.setLocalTranslation(cx + halfW + halfT, halfH, cz);
        themeNode.attachChild(e);
    }

    private void addRectCurbFrameOpenEast(String prefix, Material mat, float cx, float cz,
                                          float widthX, float lengthZ, float height, float thick,
                                          float gapCenterZ, float gapHalfZ) {
        float halfH = height / 2f;
        float halfT = thick / 2f;
        float halfW = widthX / 2f;
        float halfL = lengthZ / 2f;

        Geometry n = new Geometry(prefix + "_N", new Box(halfW + thick, halfH, halfT));
        n.setMaterial(mat);
        n.setLocalTranslation(cx, halfH, cz - halfL - halfT);
        themeNode.attachChild(n);

        Geometry s = new Geometry(prefix + "_S", new Box(halfW + thick, halfH, halfT));
        s.setMaterial(mat);
        s.setLocalTranslation(cx, halfH, cz + halfL + halfT);
        themeNode.attachChild(s);

        Geometry w = new Geometry(prefix + "_W", new Box(halfT, halfH, halfL));
        w.setMaterial(mat);
        w.setLocalTranslation(cx - halfW - halfT, halfH, cz);
        themeNode.attachChild(w);

        float eastX = cx + halfW + halfT;
        float northEnd = gapCenterZ - gapHalfZ;
        float minZ = cz - halfL;
        if (northEnd > minZ) {
            float segLen = northEnd - minZ;
            Geometry en = new Geometry(prefix + "_EN", new Box(halfT, halfH, segLen / 2f));
            en.setMaterial(mat);
            en.setLocalTranslation(eastX, halfH, minZ + segLen / 2f);
            themeNode.attachChild(en);
        }
        float southStart = gapCenterZ + gapHalfZ;
        float maxZ = cz + halfL;
        if (maxZ > southStart) {
            float segLen = maxZ - southStart;
            Geometry es = new Geometry(prefix + "_ES", new Box(halfT, halfH, segLen / 2f));
            es.setMaterial(mat);
            es.setLocalTranslation(eastX, halfH, southStart + segLen / 2f);
            themeNode.attachChild(es);
        }
    }

    private void addPavingSlab(AssetManager assetManager, String name,
                               float widthX, float lengthZ, float centerX, float centerZ,
                               float yPos, ColorRGBA tint) {
        Geometry slab = BoardNode.createTiledPavingSurface(
                assetManager, name, widthX, lengthZ, 2.5f, tint, yPos);
        slab.setLocalTranslation(centerX - widthX / 2f, yPos, centerZ + lengthZ / 2f);
        themeNode.attachChild(slab);
    }

    private void populateParkingBorderFlowerbeds(DecorScatter scatter, float exitZ) {
        int idx = 0;
        // Massifs soignés et dégagés des lignes blanches du parking
        for (float x = -7.2f; x <= 7.2f; x += 1.35f) {
            placeScaled(scatter, FLOWERS[idx % FLOWERS.length], 0.50f, x, -7.55f, idx * 0.4f);
            placeScaled(scatter, FLOWERS[(idx + 1) % FLOWERS.length], 0.50f, x, 7.55f, -idx * 0.4f);
            if (Math.abs(x) <= 6.2f) {
                placeScaled(scatter, SHRUBS[idx % 2], 0.72f, x, -8.85f, (idx % 4) * FastMath.HALF_PI);
                placeScaled(scatter, SHRUBS[(idx + 1) % 2], 0.72f, x, 8.85f, (idx % 4) * FastMath.HALF_PI);
            }
            idx++;
        }
        for (float z = -6.0f; z <= 6.0f; z += 1.35f) {
            placeScaled(scatter, FLOWERS[idx % FLOWERS.length], 0.50f, -7.55f, z, idx * 0.3f);
            if (Math.abs(z) <= 5.2f) {
                placeScaled(scatter, SHRUBS[idx % 2], 0.72f, -8.85f, z, 0f);
            }
            if (Math.abs(z - exitZ) > 2.55f) {
                placeScaled(scatter, FLOWERS[(idx + 2) % FLOWERS.length], 0.50f, 7.55f, z, 0f);
                placeScaled(scatter, SHRUBS[idx % 2], 0.72f, 8.85f, z, 0f);
            }
            idx++;
        }
    }

    private void populatePromenadeBenchesAndCorners(DecorScatter scatter, float exitZ) {
        // 8 bancs placés symétriquement sur le parvis, tournés vers les allées
        placeBench(scatter, -4.0f, -10.8f, 0f);
        placeBench(scatter, 4.0f, -10.8f, 0f);
        placeBench(scatter, -4.0f, 10.8f, FastMath.PI);
        placeBench(scatter, 4.0f, 10.8f, FastMath.PI);
        placeBench(scatter, -10.8f, -4.0f, FastMath.HALF_PI);
        placeBench(scatter, -10.8f, 4.0f, FastMath.HALF_PI);
        placeBench(scatter, 10.8f, -5.8f, -FastMath.HALF_PI);
        placeBench(scatter, 10.8f, 4.8f, -FastMath.HALF_PI);

        // 4 compositions rocaille + buisson rond aux angles de la promenade
        float[][] corners = {{-9.2f, -9.2f}, {9.2f, -9.2f}, {-9.2f, 9.2f}, {9.2f, 9.2f}};
        for (int i = 0; i < corners.length; i++) {
            float cx = corners[i][0];
            float cz = corners[i][1];
            placeScaled(scatter, ROCKS[i % ROCKS.length], 0.85f, cx, cz, i * 0.9f);
            placeScaled(scatter, Constants.NATURE_DIR + "bush_1.glb", 1.35f,
                    cx + Math.signum(cx) * 1.15f, cz + Math.signum(cz) * 1.15f, i * 0.7f);
        }

        // Haies basses régulières bordant l'extérieur de la boucle piétonne
        for (float d = 4.2f; d <= 10.2f; d += 2.0f) {
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sz = -1; sz <= 1; sz += 2) {
                    placeScaled(scatter, Constants.NATURE_DIR + "bush_1.glb", 1.05f,
                            sx * d, sz * 14.3f, 0f);
                    if (sx < 0 || Math.abs(sz * d - exitZ) > 2.8f) {
                        placeScaled(scatter, Constants.NATURE_DIR + "bush_2.glb", 0.68f,
                                sx * 14.3f, sz * d, 0f);
                    }
                }
            }
        }
    }

    private void populateTreeAvenues(DecorScatter scatter, float exitZ, Quality quality) {
        int step = (quality == Quality.LOW) ? 10 : 6;
        // Double allée d'arbres longeant la sortie Est
        for (int x = 16; x <= 72; x += step) {
            String tree = ((x / step) % 2 == 0)
                    ? Constants.NATURE_DIR + "tree_oak_2.glb"
                    : Constants.NATURE_DIR + "tree_pine_1.glb";
            float h = ((x / step) % 2 == 0) ? 5.8f : 8.4f;
            placeScaled(scatter, tree, h, x, exitZ - 3.9f, x * 0.3f);
            placeScaled(scatter, tree, h, x, exitZ + 3.9f, -x * 0.3f);
            placeScaled(scatter, FLOWERS[x % FLOWERS.length], 0.52f, x + 2.5f, exitZ - 2.45f, 0f);
            placeScaled(scatter, FLOWERS[(x + 1) % FLOWERS.length], 0.52f, x + 2.5f, exitZ + 2.45f, 0f);
        }

        // Rangées d'arbres bordant les avenues Ouest, Nord et Sud
        for (int d = 17; d <= 65; d += step) {
            String tree = ((d / step) % 2 == 0)
                    ? Constants.NATURE_DIR + "tree_oak_2.glb"
                    : Constants.NATURE_DIR + "tree_pine_1.glb";
            float h = ((d / step) % 2 == 0) ? 5.6f : 8.0f;
            placeScaled(scatter, tree, h, -d, -3.3f, d * 0.2f);
            placeScaled(scatter, tree, h, -d, 3.3f, -d * 0.2f);
            placeScaled(scatter, tree, h, -3.3f, -d, d * 0.4f);
            placeScaled(scatter, tree, h, 3.3f, -d, -d * 0.4f);
            placeScaled(scatter, tree, h, -3.3f, d, d * 0.6f);
            placeScaled(scatter, tree, h, 3.3f, d, -d * 0.6f);
        }
    }

    private void populateBotanicalQuadrants(DecorScatter scatter, AssetManager assetManager, Quality quality) {
        Material curbMat = createLitColor(assetManager, CURB_STONE_COLOR);
        // 4 grands chênes emblématiques (tree_oak_1) entourés d'une jardinière circulaire pavée
        float[][] heroCenters = {{-24f, -24f}, {24f, -24f}, {-24f, 24f}, {24f, 24f}};
        for (int q = 0; q < heroCenters.length; q++) {
            float cx = heroCenters[q][0];
            float cz = heroCenters[q][1];

            Geometry ringBase = new Geometry("TreeWell_" + q, new Cylinder(8, 20, 3.1f, 0.16f, true));
            ringBase.setMaterial(curbMat);
            ringBase.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
            ringBase.setLocalTranslation(cx, 0.08f, cz);
            themeNode.attachChild(ringBase);

            placeScaled(scatter, Constants.NATURE_DIR + "tree_oak_1.glb", 10.2f, cx, cz, q * 1.1f);

            // Bancs tournés vers le grand chêne + couronne de fleurs
            if (quality != Quality.LOW) {
                placeBench(scatter, cx, cz - 4.4f, 0f);
                placeBench(scatter, cx, cz + 4.4f, FastMath.PI);
            }
            for (int k = 0; k < 8; k++) {
                float angle = k * FastMath.QUARTER_PI;
                placeScaled(scatter, FLOWERS[k % FLOWERS.length], 0.58f,
                        cx + 3.55f * FastMath.cos(angle), cz + 3.55f * FastMath.sin(angle), angle);
                if (k % 2 == 0) {
                    placeScaled(scatter, ROCKS[k % ROCKS.length], 0.85f,
                            cx + 5.0f * FastMath.cos(angle + 0.25f), cz + 5.0f * FastMath.sin(angle + 0.25f), angle);
                }
            }

            // Parterres géométriques d'arbustes, touffes d'herbe et arbres d'ornement
            float gridStep = (quality == Quality.LOW) ? 6.0f : 4.2f;
            for (float dx = -8.4f; dx <= 8.4f; dx += gridStep) {
                for (float dz = -8.4f; dz <= 8.4f; dz += gridStep) {
                    if (Math.abs(dx) < 3.8f && Math.abs(dz) < 4.9f) {
                        continue;
                    }
                    float px = cx + dx;
                    float pz = cz + dz;
                    if (Math.abs(dx) >= 7.0f && Math.abs(dz) >= 7.0f) {
                        String cornerTree = ((Math.round(px + pz)) % 2 == 0)
                                ? Constants.NATURE_DIR + "tree_pine_1.glb"
                                : Constants.NATURE_DIR + "tree_oak_2.glb";
                        placeScaled(scatter, cornerTree, 7.2f, px, pz, (px + pz) * 0.1f);
                    } else if (((int) Math.abs(Math.round(dx + dz))) % 2 == 0) {
                        placeScaled(scatter, SHRUBS[((int) Math.abs(Math.round(dx))) % SHRUBS.length],
                                0.92f, px, pz, dx * 0.5f);
                    } else {
                        placeScaled(scatter, Constants.NATURE_DIR + "grass_tuft.glb",
                                0.55f, px, pz, dz * 0.4f);
                    }
                }
            }
        }
    }

    private void populateOuterForestRings(DecorScatter scatter, Quality quality) {
        // Anneaux forestiers étagés formant un horizon dense tout autour du parc
        float[] radii = {42f, 50f, 60f, 72f, 86f, 102f, 120f};
        float exitZ = BoardNode.cellCenter(Constants.EXIT_ROW, Constants.BOARD_SIZE - 1).z;

        for (int rIdx = 0; rIdx < radii.length; rIdx++) {
            float radius = radii[rIdx];
            int segments = Math.round((28 + rIdx * 10) * Math.max(0.55f, quality.getDensityMultiplier()));
            float baseHeight = 8.6f + rIdx * 1.1f;
            for (int i = 0; i < segments; i++) {
                float angle = (FastMath.TWO_PI * i) / segments + (rIdx % 2) * (FastMath.PI / segments);
                float x = radius * FastMath.cos(angle);
                float z = radius * FastMath.sin(angle);
                if (Math.abs(x) < 4.5f || (x > 0 && Math.abs(z - exitZ) < 4.9f) || (x < 0 && Math.abs(z) < 4.5f)) {
                    continue;
                }
                String path = ((i + rIdx) % 2 == 0)
                        ? Constants.NATURE_DIR + "tree_pine_1.glb"
                        : Constants.NATURE_DIR + "tree_oak_2.glb";
                float variedH = baseHeight * (0.90f + ((i * 37 + rIdx * 13) % 21) * 0.01f);
                placeScaled(scatter, path, variedH, x, z, angle + (i % 5) * 0.4f);

                if (rIdx < 3 && i % 2 == 0) {
                    placeScaled(scatter, Constants.NATURE_DIR + "bush_1.glb", 1.75f,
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
        mat.setColor("Ambient", color.mult(0.84f));
        return mat;
    }

    private Material createUnshadedColor(AssetManager assetManager, ColorRGBA color) {
        Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setColor("Color", color);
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
