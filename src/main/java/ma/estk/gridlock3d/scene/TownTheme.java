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
 * Thème « Petite Ville » réaliste et structuré (niveaux 11–20) : parking central et trottoirs en
 * pavés PBR, réseau complet de rues et carrefours ({@code road_straight}/{@code road_crossing}),
 * îlots d'immeubles alignés face aux rues, mobilier urbain et horizon bâti sans surface vide.
 * Couche : scène 3D (aucun import de {@code model/}).
 * Concepts POO : polymorphisme (implémente {@link Theme}) et composition ({@link DecorScatter}).
 */
public class TownTheme implements Theme {

    private static final float GROUND_SIZE = 340f;
    private static final float ROAD_SCALE = 0.30f;
    private static final float GRID_STEP = 28.18f * ROAD_SCALE; // 8,454 m par tronçon modulaire
    private static final float HOUSE_SCALE = 0.012f;
    private static final float TALL_HOUSE_SCALE = 0.015f;
    private static final float WALL_SCALE = 0.01f;

    private static final ColorRGBA CITY_BASE_GROUND = new ColorRGBA(0.24f, 0.28f, 0.23f, 1.0f);
    private static final ColorRGBA TOWN_PAVING_TINT = new ColorRGBA(0.84f, 0.85f, 0.87f, 1.0f);
    private static final ColorRGBA BLOCK_PAVING_TINT = new ColorRGBA(0.76f, 0.77f, 0.79f, 1.0f);
    private static final ColorRGBA DAY_SUN = new ColorRGBA(0.98f, 0.96f, 0.90f, 1.0f);
    private static final ColorRGBA SUNSET_SUN = new ColorRGBA(1.0f, 0.72f, 0.48f, 1.0f);
    private static final ColorRGBA DAY_HORIZON = new ColorRGBA(0.66f, 0.76f, 0.86f, 1.0f);
    private static final ColorRGBA SUNSET_HORIZON = new ColorRGBA(0.84f, 0.62f, 0.56f, 1.0f);
    private static final ColorRGBA CURB_STONE_COLOR = new ColorRGBA(0.70f, 0.69f, 0.66f, 1.0f);

    // Teintes architecturales naturelles pour éviter l'aspect plastique/jouet des immeubles
    private static final ColorRGBA[] REALISTIC_FACADE_TINTS = {
        new ColorRGBA(0.88f, 0.84f, 0.78f, 1.0f), // pierre chaude
        new ColorRGBA(0.80f, 0.82f, 0.84f, 1.0f), // gris ardoise doux
        new ColorRGBA(0.86f, 0.79f, 0.72f, 1.0f), // beige sable
        new ColorRGBA(0.82f, 0.81f, 0.79f, 1.0f), // calcaire clair
        new ColorRGBA(0.85f, 0.76f, 0.70f, 1.0f), // terre cuite adoucie
        new ColorRGBA(0.78f, 0.80f, 0.78f, 1.0f)  // sauge pierre discret
    };

    private static final String[] HOUSES = {
        Constants.TOWN_DIR + "house_1.glb",
        Constants.TOWN_DIR + "house_2.glb",
        Constants.TOWN_DIR + "house_3.glb",
        Constants.TOWN_DIR + "house_4.glb",
        Constants.TOWN_DIR + "house_5.glb",
        Constants.TOWN_DIR + "house_6.glb"
    };

    private final ModelCatalog catalog;
    private final java.util.Map<String, Material> houseMaterialCache = new java.util.HashMap<>();
    private Node themeNode;
    private boolean sunsetVariant = false;

    /**
     * Crée le thème Petite Ville avec accès au catalogue partagé.
     *
     * @param catalog catalogue de modèles 3D
     */
    public TownTheme(ModelCatalog catalog) {
        this.catalog = catalog;
    }

    @Override
    public void apply(Node stageNode, AssetManager assetManager, ViewPort viewPort,
                      long seed, Quality quality) {
        cleanup(stageNode);
        this.sunsetVariant = seed >= 18;
        this.houseMaterialCache.clear();
        this.themeNode = new Node("TownThemeRoot");
        viewPort.setBackgroundColor(horizonColor());

        float exitZ = BoardNode.cellCenter(Constants.EXIT_ROW, Constants.BOARD_SIZE - 1).z;
        buildGroundAndCentralPlaza(assetManager, exitZ);

        DecorScatter scatter = new DecorScatter(seed);
        buildRoadGrid(scatter, quality);
        populateCentralPlazaAndWalls(scatter, assetManager, exitZ);
        populateInnerUrbanBlocks(scatter, assetManager, quality);
        populateOuterCitySkyline(scatter, assetManager, quality);
        scatter.finalizeBatch(themeNode);

        stageNode.attachChild(themeNode);
    }

    private void buildGroundAndCentralPlaza(AssetManager assetManager, float exitZ) {
        Quad groundQuad = new Quad(GROUND_SIZE, GROUND_SIZE);
        groundQuad.scaleTextureCoordinates(new Vector2f(60f, 60f));
        Geometry ground = new Geometry("TownCityGround", groundQuad);
        ground.setMaterial(createLitColor(assetManager, CITY_BASE_GROUND));
        ground.setLocalRotation(new Quaternion().fromAngleAxis(-FastMath.HALF_PI, Vector3f.UNIT_X));
        ground.setLocalTranslation(-GROUND_SIZE / 2f, -0.05f, GROUND_SIZE / 2f);
        themeNode.attachChild(ground);

        // Parvis central du parking en pavés PBR jusqu'aux trottoirs du boulevard (±14,1 m)
        addPavingPlaza(assetManager, "TownCentralParkingPlaza", 28.2f, 28.2f, 0f, 0f, -0.008f, TOWN_PAVING_TINT);

        // Voie de sortie en pavés PBR reliant la sortie Est au boulevard Est (+16,9 m)
        addPavingPlaza(assetManager, "TownExitDriveway", 8.2f, 3.4f, 10.2f, exitZ, 0.002f, TOWN_PAVING_TINT);

        // Marquage jaune de sortie devant le portail Est
        Material lineMat = createUnshadedColor(assetManager, new ColorRGBA(0.95f, 0.80f, 0.24f, 1f));
        for (int i = 0; i < 3; i++) {
            Geometry dash = new Geometry("TownExitDash_" + i, new Box(0.55f, 0.006f, 0.08f));
            dash.setMaterial(lineMat);
            dash.setLocalTranslation(7.8f + i * 2.1f, 0.014f, exitZ);
            themeNode.attachChild(dash);
        }
    }

    private void buildRoadGrid(DecorScatter scatter, Quality quality) {
        int maxGrid = (quality == Quality.LOW) ? 6 : 8;
        for (int gx = -maxGrid; gx <= maxGrid; gx++) {
            for (int gz = -maxGrid; gz <= maxGrid; gz++) {
                boolean isXRoad = isRoadIndex(gx);
                boolean isZRoad = isRoadIndex(gz);
                if (!isXRoad && !isZRoad) {
                    continue;
                }
                // Ne pas couper l'intérieur du bloc central [-1, +1]
                if (Math.abs(gx) <= 1 && Math.abs(gz) <= 1) {
                    continue;
                }
                float wx = gx * GRID_STEP;
                float wz = gz * GRID_STEP;
                if (isXRoad && isZRoad) {
                    Spatial crossing = catalog.loadWithScale(Constants.TOWN_DIR + "road_crossing.glb", ROAD_SCALE);
                    scatter.placeExact(crossing, new Vector3f(wx, 0f, wz));
                } else if (isXRoad) {
                    Spatial road = catalog.loadWithScale(Constants.TOWN_DIR + "road_straight.glb", ROAD_SCALE);
                    scatter.placeExact(road, new Vector3f(wx, 0f, wz));
                } else {
                    Spatial road = catalog.loadWithScale(Constants.TOWN_DIR + "road_straight.glb", ROAD_SCALE);
                    road.rotate(0f, FastMath.HALF_PI, 0f);
                    scatter.placeExact(road, new Vector3f(wx, 0f, wz));
                }
            }
        }
    }

    private boolean isRoadIndex(int idx) {
        int a = Math.abs(idx);
        return a == 2 || a == 4 || a == 6;
    }

    private void populateCentralPlazaAndWalls(DecorScatter scatter, AssetManager assetManager, float exitZ) {
        // Murets réalistes wall_low encadrant le parking (en laissant la sortie Est ouverte)
        for (float x = -5.5f; x <= 5.5f; x += 2.2f) {
            placeWall(scatter, x, -6.7f, 0f);
            placeWall(scatter, x, 6.7f, 0f);
        }
        for (float z = -5.5f; z <= 5.5f; z += 2.2f) {
            placeWall(scatter, -6.7f, z, FastMath.HALF_PI);
            if (Math.abs(z - exitZ) > 2.05f) {
                placeWall(scatter, 6.7f, z, FastMath.HALF_PI);
            }
        }

        // Dalles sidewalk décoratives aux 4 coins de la place centrale
        float sidewalkScale = 0.24f;
        float[][] cornerPads = {{-10.8f, -10.8f}, {10.8f, -10.8f}, {-10.8f, 10.8f}, {10.8f, 10.8f}};
        for (float[] cp : cornerPads) {
            Spatial sw = catalog.loadWithScale(Constants.TOWN_DIR + "sidewalk.glb", sidewalkScale);
            scatter.placeExact(sw, new Vector3f(cp[0], -0.02f, cp[1]));
        }

        // Feux tricolores et panneaux aux 4 carrefours centraux et à la sortie du parking
        float ringEdge = 2f * GRID_STEP - 3.3f; // ~13,6 m au coin intérieur du carrefour
        placeProp(scatter, Constants.TOWN_DIR + "traffic_light.glb", 4.1f, ringEdge, -ringEdge, -FastMath.HALF_PI);
        placeProp(scatter, Constants.TOWN_DIR + "traffic_light.glb", 4.1f, ringEdge, ringEdge, FastMath.PI);
        placeProp(scatter, Constants.TOWN_DIR + "traffic_light.glb", 4.1f, -ringEdge, -ringEdge, 0f);
        placeProp(scatter, Constants.TOWN_DIR + "traffic_light.glb", 4.1f, -ringEdge, ringEdge, FastMath.HALF_PI);

        placeProp(scatter, Constants.TOWN_DIR + "traffic_light.glb", 4.1f, 13.6f, exitZ - 2.3f, FastMath.HALF_PI);
        placeProp(scatter, Constants.TOWN_DIR + "sign_1.glb", 3.1f, 13.6f, exitZ + 2.3f, FastMath.HALF_PI);
        placeProp(scatter, Constants.TOWN_DIR + "sign_1.glb", 3.1f, -13.6f, 0f, -FastMath.HALF_PI);

        // Bancs publics et arbres d'alignement autour de la place en pavés
        placeProp(scatter, Constants.TOWN_DIR + "bench.glb", 0.95f, -4.0f, -9.2f, 0f);
        placeProp(scatter, Constants.TOWN_DIR + "bench.glb", 0.95f, 4.0f, -9.2f, 0f);
        placeProp(scatter, Constants.TOWN_DIR + "bench.glb", 0.95f, -4.0f, 9.2f, FastMath.PI);
        placeProp(scatter, Constants.TOWN_DIR + "bench.glb", 0.95f, 4.0f, 9.2f, FastMath.PI);
        placeProp(scatter, Constants.TOWN_DIR + "bench.glb", 0.95f, -9.2f, 0f, FastMath.HALF_PI);

        float[] treeOffsets = {-9.5f, -3.5f, 3.5f, 9.5f};
        for (float t : treeOffsets) {
            placeProp(scatter, Constants.NATURE_DIR + "tree_oak_2.glb", 4.8f, t, -12.6f, t * 0.2f);
            placeProp(scatter, Constants.NATURE_DIR + "tree_oak_2.glb", 4.8f, t, 12.6f, -t * 0.2f);
            placeProp(scatter, Constants.NATURE_DIR + "tree_oak_2.glb", 4.8f, -12.6f, t, t * 0.3f);
            if (Math.abs(t - exitZ) > 2.8f) {
                placeProp(scatter, Constants.NATURE_DIR + "tree_oak_2.glb", 4.8f, 12.6f, t, -t * 0.3f);
            }
        }

        // Lampadaires structurés bordant les trottoirs du boulevard central
        for (float p = -10.5f; p <= 10.5f; p += 7.0f) {
            placeStreetLamp(scatter, assetManager, p, -13.6f, 0f);
            placeStreetLamp(scatter, assetManager, p, 13.6f, FastMath.PI);
            placeStreetLamp(scatter, assetManager, -13.6f, p, FastMath.HALF_PI);
            if (Math.abs(p - exitZ) > 2.2f) {
                placeStreetLamp(scatter, assetManager, 13.6f, p, -FastMath.HALF_PI);
            }
        }
    }

    private void populateInnerUrbanBlocks(DecorScatter scatter, AssetManager assetManager, Quality quality) {
        // 4 grands îlots face au parking (centre à ±3 * GRID_STEP = ±25,36 m)
        float blockOffset = 3f * GRID_STEP; // 25,36 m
        float spanWide = 28.2f;
        float spanDeep = 11.4f;

        // Îlot Nord et Îlot Sud : bâtiments alignés face aux boulevards Nord/Sud
        populateHorizontalStreetBlock(scatter, assetManager, 0f, -blockOffset, spanWide, spanDeep, true, 0);
        populateHorizontalStreetBlock(scatter, assetManager, 0f, blockOffset, spanWide, spanDeep, false, 3);

        // Îlot Est et Îlot Ouest : bâtiments alignés face aux avenues Est/Ouest
        populateVerticalStreetBlock(scatter, assetManager, blockOffset, 0f, spanDeep, spanWide, false, 1);
        populateVerticalStreetBlock(scatter, assetManager, -blockOffset, 0f, spanDeep, spanWide, true, 4);

        // 4 îlots d'angle (±25,36 m, ±25,36 m) avec pavés + immeuble d'angle + square arboré
        int cornerIdx = 0;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                float cx = sx * blockOffset;
                float cz = sz * blockOffset;
                addPavingPlaza(assetManager, "CornerBlockPaving_" + sx + "_" + sz,
                        spanDeep, spanDeep, cx, cz, -0.002f, BLOCK_PAVING_TINT);

                float rotY = (sz < 0) ? 0f : FastMath.PI;
                placeHouse(scatter, (cornerIdx * 2) % HOUSES.length, HOUSE_SCALE,
                        cx - sx * 1.2f, cz - sz * 1.0f, rotY);
                placeProp(scatter, Constants.NATURE_DIR + "tree_oak_2.glb", 5.2f,
                        cx + sx * 3.5f, cz + sz * 3.2f, cornerIdx);
                placeProp(scatter, Constants.NATURE_DIR + "bush_1.glb", 1.2f,
                        cx + sx * 3.2f, cz - sz * 3.4f, 0f);
                if (quality != Quality.LOW) {
                    placeProp(scatter, Constants.TOWN_DIR + "bench.glb", 0.95f,
                            cx + sx * 1.2f, cz + sz * 3.6f, rotY);
                }
                cornerIdx++;
            }
        }
    }

    private void populateHorizontalStreetBlock(DecorScatter scatter, AssetManager assetManager,
                                               float cx, float cz, float widthX, float depthZ,
                                               boolean northSideOfParking, int seedOffset) {
        addPavingPlaza(assetManager, "HBlock_" + cx + "_" + cz,
                widthX, depthZ, cx, cz, -0.002f, BLOCK_PAVING_TINT);
        addSidewalkCurbFrame(assetManager, "HCurb_" + cx + "_" + cz, cx, cz, widthX, depthZ);

        // Rangée côté parking (+Z si Nord, -Z si Sud) + rangée côté rue extérieure
        float faceParkingRot = northSideOfParking ? 0f : FastMath.PI;
        float faceOuterRot = northSideOfParking ? FastMath.PI : 0f;
        float innerZ = cz + (northSideOfParking ? 2.6f : -2.6f);
        float outerZ = cz + (northSideOfParking ? -2.7f : 2.7f);
        float planterZ = cz + (northSideOfParking ? 5.15f : -5.15f);

        int idx = seedOffset;
        for (float x = cx - 9.8f; x <= cx + 9.9f; x += 9.8f) {
            placeHouse(scatter, idx % HOUSES.length, HOUSE_SCALE, x, innerZ, faceParkingRot);
            placeHouse(scatter, (idx + 2) % HOUSES.length, HOUSE_SCALE, x, outerZ, faceOuterRot);
            placeProp(scatter, Constants.NATURE_DIR + "tree_oak_2.glb", 4.8f,
                    x + 4.8f, cz, idx * 0.5f);
            // Jardinières urbaines sobres devant les façades face au boulevard
            placeProp(scatter, Constants.NATURE_DIR + ((idx % 2 == 0) ? "bush_2.glb" : "bush_3.glb"),
                    0.55f, x - 2.9f, planterZ, idx * 0.7f);
            placeProp(scatter, Constants.NATURE_DIR + "flowers_1.glb",
                    0.42f, x + 2.9f, planterZ, idx * 0.4f);
            idx++;
        }
    }

    private void populateVerticalStreetBlock(DecorScatter scatter, AssetManager assetManager,
                                             float cx, float cz, float depthX, float widthZ,
                                             boolean westSideOfParking, int seedOffset) {
        addPavingPlaza(assetManager, "VBlock_" + cx + "_" + cz,
                depthX, widthZ, cx, cz, -0.002f, BLOCK_PAVING_TINT);
        addSidewalkCurbFrame(assetManager, "VCurb_" + cx + "_" + cz, cx, cz, depthX, widthZ);

        float faceParkingRot = westSideOfParking ? FastMath.HALF_PI : -FastMath.HALF_PI;
        float faceOuterRot = westSideOfParking ? -FastMath.HALF_PI : FastMath.HALF_PI;
        float innerX = cx + (westSideOfParking ? 2.6f : -2.6f);
        float outerX = cx + (westSideOfParking ? -2.7f : 2.7f);
        float planterX = cx + (westSideOfParking ? 5.15f : -5.15f);

        int idx = seedOffset;
        for (float z = cz - 9.8f; z <= cz + 9.9f; z += 9.8f) {
            placeHouse(scatter, idx % HOUSES.length, HOUSE_SCALE, innerX, z, faceParkingRot);
            placeHouse(scatter, (idx + 3) % HOUSES.length, HOUSE_SCALE, outerX, z, faceOuterRot);
            placeProp(scatter, Constants.NATURE_DIR + "tree_oak_2.glb", 4.8f,
                    cx, z + 4.8f, idx * 0.5f);
            placeProp(scatter, Constants.NATURE_DIR + ((idx % 2 == 0) ? "bush_2.glb" : "bush_3.glb"),
                    0.55f, planterX, z - 2.9f, idx * 0.7f);
            placeProp(scatter, Constants.NATURE_DIR + "flowers_2.glb",
                    0.42f, planterX, z + 2.9f, idx * 0.4f);
            idx++;
        }
    }

    private void addSidewalkCurbFrame(AssetManager assetManager, String prefix,
                                      float cx, float cz, float widthX, float lengthZ) {
        Material curbMat = createLitColor(assetManager, CURB_STONE_COLOR);
        float halfH = 0.08f;
        float halfT = 0.14f;
        float halfW = widthX / 2f;
        float halfL = lengthZ / 2f;

        Geometry n = new Geometry(prefix + "_N", new Box(halfW + halfT, halfH, halfT));
        n.setMaterial(curbMat);
        n.setLocalTranslation(cx, halfH, cz - halfL);
        themeNode.attachChild(n);

        Geometry s = new Geometry(prefix + "_S", new Box(halfW + halfT, halfH, halfT));
        s.setMaterial(curbMat);
        s.setLocalTranslation(cx, halfH, cz + halfL);
        themeNode.attachChild(s);

        Geometry w = new Geometry(prefix + "_W", new Box(halfT, halfH, halfL));
        w.setMaterial(curbMat);
        w.setLocalTranslation(cx - halfW, halfH, cz);
        themeNode.attachChild(w);

        Geometry e = new Geometry(prefix + "_E", new Box(halfT, halfH, halfL));
        e.setMaterial(curbMat);
        e.setLocalTranslation(cx + halfW, halfH, cz);
        themeNode.attachChild(e);
    }

    private void populateOuterCitySkyline(DecorScatter scatter, AssetManager assetManager, Quality quality) {
        // Îlots de deuxième couronne (±5*GRID_STEP = ±42,27 m) et troisième couronne (±7*GRID_STEP = ±59,18 m)
        int[] blockCoords = {-7, -5, -3, -1, 1, 3, 5, 7};
        int idx = 0;
        for (int bx : blockCoords) {
            for (int bz : blockCoords) {
                int ax = Math.abs(bx);
                int az = Math.abs(bz);
                // Exclure le bloc central [-3..3] déjà détaillé
                if (ax <= 3 && az <= 3) {
                    continue;
                }
                if (quality == Quality.LOW && ((ax == 7 && az >= 5) || (az == 7 && ax >= 5))) {
                    continue;
                }
                float cx = (bx == -1) ? -7.05f : (bx == 1 ? 7.05f : bx * GRID_STEP);
                float cz = (bz == -1) ? -7.05f : (bz == 1 ? 7.05f : bz * GRID_STEP);
                float spanX = (ax == 1) ? 14.1f : 11.4f;
                float spanZ = (az == 1) ? 14.1f : 11.4f;
                addPavingPlaza(assetManager, "OuterBlock_" + bx + "_" + bz,
                        spanX, spanZ, cx, cz, -0.004f, BLOCK_PAVING_TINT);

                float rotY = resolveFacingCenterAngle(cx, cz);
                float scale = ((ax >= 5 || az >= 5) && idx % 2 == 0) ? TALL_HOUSE_SCALE : HOUSE_SCALE;
                placeHouse(scatter, idx % HOUSES.length, scale, cx, cz, rotY);

                if (idx % 2 == 0) {
                    placeProp(scatter, Constants.NATURE_DIR + "tree_oak_2.glb", 5.4f,
                            cx + 4.1f, cz - 3.9f, idx);
                } else {
                    placeProp(scatter, Constants.NATURE_DIR + "tree_pine_1.glb", 7.2f,
                            cx - 4.1f, cz + 3.9f, idx);
                }
                idx++;
            }
        }

        // Ligne d'horizon urbaine lointaine (82 m -> 112 m) pour boucher tout vide vers le ciel
        float[] skylineRadii = {76f, 92f, 110f};
        for (int r = 0; r < skylineRadii.length; r++) {
            float radius = skylineRadii[r];
            int count = (quality == Quality.LOW) ? 20 : (28 + r * 8);
            for (int i = 0; i < count; i++) {
                float angle = (FastMath.TWO_PI * i) / count + r * 0.14f;
                float x = radius * FastMath.cos(angle);
                float z = radius * FastMath.sin(angle);
                float facing = FastMath.atan2(-x, -z);
                if (i % 3 == 0) {
                    placeProp(scatter, Constants.NATURE_DIR + "tree_pine_1.glb", 9.5f, x, z, angle);
                } else {
                    placeHouse(scatter, (i + r) % HOUSES.length, TALL_HOUSE_SCALE, x, z, facing);
                }
            }
        }
    }

    private float resolveFacingCenterAngle(float x, float z) {
        if (Math.abs(x) > Math.abs(z)) {
            return (x > 0f) ? -FastMath.HALF_PI : FastMath.HALF_PI;
        }
        return (z > 0f) ? FastMath.PI : 0f;
    }

    private void addPavingPlaza(AssetManager assetManager, String name,
                                float widthX, float lengthZ, float centerX, float centerZ,
                                float yPos, ColorRGBA tint) {
        Geometry slab = BoardNode.createTiledPavingSurface(
                assetManager, name, widthX, lengthZ, 2.4f, tint, yPos);
        slab.setLocalTranslation(centerX - widthX / 2f, yPos, centerZ + lengthZ / 2f);
        themeNode.attachChild(slab);
    }

    private void placeHouse(DecorScatter scatter, int houseIdx, float scale,
                            float x, float z, float rotY) {
        Spatial house = catalog.loadWithScale(HOUSES[houseIdx], scale);
        int tintIdx = houseIdx % REALISTIC_FACADE_TINTS.length;
        ColorRGBA tint = REALISTIC_FACADE_TINTS[tintIdx];
        if (sunsetVariant) {
            tint = tint.mult(new ColorRGBA(1.0f, 0.90f, 0.82f, 1.0f));
        }
        String matKey = houseIdx + "_" + tintIdx + "_" + sunsetVariant;
        applyRealisticBuildingShading(house, matKey, tint);
        house.rotate(0f, rotY, 0f);
        scatter.placeExact(house, new Vector3f(x, 0f, z));
    }

    /**
     * Donne aux immeubles un rendu plus réaliste et moins « plastique » tout en partageant les
     * matériaux en cache pour préserver le regroupement GPU {@link com.jme3.scene.BatchNode}.
     */
    private void applyRealisticBuildingShading(Spatial spatial, String matKey, ColorRGBA tint) {
        if (spatial instanceof Geometry geom && geom.getMaterial() != null) {
            Material shared = houseMaterialCache.computeIfAbsent(matKey, k -> {
                Material mat = geom.getMaterial().clone();
                mat.setBoolean("UseMaterialColors", true);
                mat.setColor("Diffuse", tint);
                mat.setColor("Ambient", tint.mult(0.56f));
                mat.setColor("Specular", new ColorRGBA(0.08f, 0.08f, 0.08f, 1.0f));
                mat.setFloat("Shininess", 6.0f);
                return mat;
            });
            geom.setMaterial(shared);
        } else if (spatial instanceof Node node) {
            for (Spatial child : node.getChildren()) {
                applyRealisticBuildingShading(child, matKey, tint);
            }
        }
    }

    private void placeWall(DecorScatter scatter, float x, float z, float rotY) {
        Spatial wall = catalog.loadWithScale(Constants.TOWN_DIR + "wall_low.glb", WALL_SCALE);
        wall.rotate(0f, rotY, 0f);
        scatter.placeExact(wall, new Vector3f(x, 0f, z));
    }

    private void placeProp(DecorScatter scatter, String assetPath, float height,
                           float x, float z, float rotY) {
        Spatial prop = catalog.loadNormalizedByHeight(assetPath, height);
        prop.rotate(0f, rotY, 0f);
        scatter.placeExact(prop, new Vector3f(x, 0f, z));
    }

    private void placeStreetLamp(DecorScatter scatter, AssetManager assetManager,
                                 float x, float z, float rotY) {
        Node lamp = new Node("StreetLamp");
        Material poleMat = createLitColor(assetManager, new ColorRGBA(0.22f, 0.24f, 0.27f, 1f));
        Geometry pole = new Geometry("LampPole", new Box(0.07f, 2.1f, 0.07f));
        pole.setMaterial(poleMat);
        pole.setLocalTranslation(0f, 2.1f, 0f);
        lamp.attachChild(pole);

        Geometry arm = new Geometry("LampArm", new Box(0.06f, 0.06f, 0.45f));
        arm.setMaterial(poleMat);
        arm.setLocalTranslation(0f, 4.15f, -0.35f);
        lamp.attachChild(arm);

        Geometry bulb = new Geometry("LampBulb", new Box(0.16f, 0.05f, 0.22f));
        bulb.setMaterial(createUnshadedColor(assetManager, new ColorRGBA(1.0f, 0.94f, 0.72f, 1f)));
        bulb.setLocalTranslation(0f, 4.08f, -0.68f);
        lamp.attachChild(bulb);

        lamp.rotate(0f, rotY, 0f);
        scatter.placeExact(lamp, new Vector3f(x, 0f, z));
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

    @Override
    public ColorRGBA sunColor() {
        return sunsetVariant ? SUNSET_SUN : DAY_SUN;
    }

    @Override
    public ColorRGBA horizonColor() {
        return sunsetVariant ? SUNSET_HORIZON : DAY_HORIZON;
    }

    @Override
    public boolean isTown() {
        return true;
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
