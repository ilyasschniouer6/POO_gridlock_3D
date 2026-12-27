package ma.estk.gridlock3d.db;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests unitaires de {@link CustomLevelDao} sur base SQLite en mémoire.
 */
class CustomLevelDaoTest {

    private static final String VALID_GRID_36 =
            "AAA..." +
            "...BCC" +
            "DRRB.E" +
            "D..B.E" +
            "F.GG.E" +
            "FHH...";

    private Database database;
    private CustomLevelDao customLevelDao;

    @BeforeEach
    void setUp() throws SQLException {
        database = new Database("jdbc:sqlite::memory:");
        database.init();
        customLevelDao = new CustomLevelDao(database);
    }

    @AfterEach
    void tearDown() throws SQLException {
        database.close();
    }

    @Test
    void saveListFindAndDeleteCustomLevels() throws SQLException {
        int id1 = customLevelDao.save("Mon niveau 1", VALID_GRID_36, 4);
        int id2 = customLevelDao.save("Sans optimal", VALID_GRID_36, null);

        assertTrue(id1 > 0);
        assertTrue(id2 > id1);

        List<CustomLevelDao.CustomLevelRecord> all = customLevelDao.listAll();
        assertEquals(2, all.size());
        assertEquals(all, customLevelDao.findAll());

        // Tri décroissant par id (plus récent en premier)
        assertEquals("Sans optimal", all.get(0).name());
        assertNull(all.get(0).optimalMoves());
        assertEquals("Mon niveau 1", all.get(1).name());
        assertEquals(4, all.get(1).optimalMoves());
        assertEquals(VALID_GRID_36, all.get(1).grid36());
        assertNotNull(all.get(1).createdAt());

        assertTrue(customLevelDao.findById(id1).isPresent());
        assertTrue(customLevelDao.delete(id1));
        assertFalse(customLevelDao.delete(id1));
        assertTrue(customLevelDao.findById(id1).isEmpty());
        assertEquals(1, customLevelDao.listAll().size());
    }

    @Test
    void rejectsBlankNameOrInvalidGridLength() {
        assertThrows(IllegalArgumentException.class, () -> customLevelDao.save("  ", VALID_GRID_36, 4));
        assertThrows(IllegalArgumentException.class, () -> customLevelDao.save("Court", "ABC", 4));
        assertThrows(IllegalArgumentException.class, () -> customLevelDao.save("Long", VALID_GRID_36 + ".", 4));
    }
}
