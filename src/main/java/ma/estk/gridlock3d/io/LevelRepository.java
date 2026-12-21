package ma.estk.gridlock3d.io;

import ma.estk.gridlock3d.model.Level;
import ma.estk.gridlock3d.model.World;
import ma.estk.gridlock3d.util.Constants;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Dépôt centralisant le chargement des 20 niveaux officiels depuis {@code assets/Levels/}.
 */
public class LevelRepository {

    public static final int TOTAL_OFFICIAL_LEVELS = 20;
    public static final int GARDEN_LEVEL_COUNT = 10;

    private final List<Level> officialLevels = new ArrayList<>();

    public LevelRepository() {
        loadAllOfficialLevels();
    }

    public static String getOfficialLevelResourcePath(int levelId) {
        String folder = (levelId <= GARDEN_LEVEL_COUNT) ? "garden/" : "town/";
        return String.format("Levels/%slevel-%02d.lvl", folder, levelId);
    }

    private void loadAllOfficialLevels() {
        officialLevels.clear();
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        for (int id = 1; id <= TOTAL_OFFICIAL_LEVELS; id++) {
            String path = getOfficialLevelResourcePath(id);
            try (InputStream in = cl.getResourceAsStream(path)) {
                if (in == null) {
                    continue;
                }
                Level parsed = LevelParser.parse(in, path);
                Level validated = LevelValidator.validateAndComputeOptimal(parsed);
                officialLevels.add(validated);
            } catch (IOException | LevelFormatException e) {
                throw new IllegalStateException("Erreur dans le niveau officiel " + path + " : " + e.getMessage(), e);
            }
        }
    }

    public List<Level> getAllOfficialLevels() {
        return List.copyOf(officialLevels);
    }

    public List<Level> getLevelsByWorld(World world) {
        return officialLevels.stream()
                .filter(l -> l.getWorld() == world)
                .toList();
    }

    public Optional<Level> getOfficialLevel(int id) {
        return officialLevels.stream()
                .filter(l -> l.getId() == id)
                .findFirst();
    }
}
