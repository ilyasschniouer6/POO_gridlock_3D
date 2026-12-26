package ma.estk.gridlock3d.db;

import ma.estk.gridlock3d.io.LevelRepository;
import ma.estk.gridlock3d.model.Board;
import ma.estk.gridlock3d.model.Level;
import ma.estk.gridlock3d.model.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests unitaires de {@link LevelDao} sur base SQLite en mémoire.
 */
class LevelDaoTest {

    private static final String REF_GRID =
            "AAA..." +
            "...BCC" +
            "DRRB.E" +
            "D..B.E" +
            "F.GG.E" +
            "FHH...";

    private Database database;
    private LevelDao levelDao;

    @BeforeEach
    void setUp() throws SQLException {
        database = new Database("jdbc:sqlite::memory:");
        database.init();
        levelDao = new LevelDao(database);
    }

    @AfterEach
    void tearDown() throws SQLException {
        database.close();
    }

    @Test
    void syncFromLevelsInsertsUpdatesAndQueriesByWorld() throws SQLException {
        Board board = Board.fromGridString(REF_GRID);
        Level gardenLevel = new Level(3, "Premier embouteillage", World.GARDEN, 25, 50, board, 4, "Levels/garden/level-03.lvl");
        Level townLevel = new Level(11, "Carrefour", World.TOWN, 35, 70, board, 9, "Levels/town/level-11.lvl");

        assertEquals(2, levelDao.syncFromLevels(List.of(gardenLevel, townLevel)));
        assertEquals(2, levelDao.findAll().size());
        assertEquals(1, levelDao.findByWorld(World.GARDEN).size());
        assertEquals(1, levelDao.findByWorld(World.TOWN).size());

        LevelDao.LevelRecord found = levelDao.findById(3).orElseThrow();
        assertEquals(World.GARDEN, found.world());
        assertEquals("Levels/garden/level-03.lvl", found.file());
        assertEquals(4, found.optimalMoves());
        assertEquals(25, found.star3Sec());
        assertEquals(50, found.star2Sec());

        // Resynchronisation (upsert) : met à jour optimal_moves sans dupliquer la ligne
        Level updated = new Level(3, "Premier embouteillage", World.GARDEN, 20, 45, board, 5, "Levels/garden/level-03.lvl");
        assertEquals(1, levelDao.syncFromLevels(List.of(updated)));
        assertEquals(2, levelDao.findAll().size());
        LevelDao.LevelRecord afterUpdate = levelDao.findById(3).orElseThrow();
        assertEquals(5, afterUpdate.optimalMoves());
        assertEquals(20, afterUpdate.star3Sec());
        assertEquals(45, afterUpdate.star2Sec());
        assertTrue(levelDao.findById(99).isEmpty());
    }

    @Test
    void syncFromRepositoryDelegatesWithoutDuplicatingParsing() throws SQLException {
        LevelRepository repository = new LevelRepository();
        int expected = repository.getAllOfficialLevels().size();
        assertEquals(expected, levelDao.syncFromRepository(repository));
        assertEquals(expected, levelDao.findAll().size());
    }
}
