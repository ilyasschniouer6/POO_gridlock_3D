package ma.estk.gridlock3d.db;

import ma.estk.gridlock3d.model.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.PreparedStatement;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests unitaires de {@link ProgressDao} sur base SQLite en mémoire ({@code jdbc:sqlite::memory:}).
 */
class ProgressDaoTest {

    private Database database;
    private ProgressDao progressDao;

    @BeforeEach
    void setUp() throws SQLException {
        database = new Database("jdbc:sqlite::memory:");
        database.init();
        progressDao = new ProgressDao(database);

        // Insère les 20 niveaux officiels pour satisfaire la clé étrangère progress.level_id -> level(id)
        String insertLevel = "INSERT INTO level(id, world, file, optimal_moves, star3_sec, star2_sec) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = database.getConnection().prepareStatement(insertLevel)) {
            for (int id = 1; id <= 20; id++) {
                String world = id <= 10 ? "GARDEN" : "TOWN";
                String folder = id <= 10 ? "garden" : "town";
                ps.setInt(1, id);
                ps.setString(2, world);
                ps.setString(3, String.format("Levels/%s/level-%02d.lvl", folder, id));
                ps.setInt(4, 4);
                ps.setInt(5, 25);
                ps.setInt(6, 50);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    @AfterEach
    void tearDown() throws SQLException {
        database.close();
    }

    @Test
    void upsertKeepsBestStarsTimeAndMovesWhileIncrementingAttempts() throws SQLException {
        progressDao.saveResult(1, 2, 40_000L, 12);

        ProgressDao.ProgressRecord first = progressDao.getProgress(1).orElseThrow();
        assertEquals(2, first.stars());
        assertEquals(40_000L, first.bestTimeMs());
        assertEquals(12, first.bestMoves());
        assertEquals(1, first.attempts());
        assertNotNull(first.lastPlayed());

        // Résultat moins bon : ne doit pas écraser les meilleurs scores, mais attempts passe à 2
        progressDao.saveResult(1, 1, 60_000L, 20);
        ProgressDao.ProgressRecord afterWorse = progressDao.getProgress(1).orElseThrow();
        assertEquals(2, afterWorse.stars());
        assertEquals(40_000L, afterWorse.bestTimeMs());
        assertEquals(12, afterWorse.bestMoves());
        assertEquals(2, afterWorse.attempts());

        // Résultat partiellement meilleur : 3 étoiles et 30 s, mais plus de coups (15 > 12)
        progressDao.saveResult(1, 3, 30_000L, 15);
        ProgressDao.ProgressRecord afterMixed = progressDao.getProgress(1).orElseThrow();
        assertEquals(3, afterMixed.stars());
        assertEquals(30_000L, afterMixed.bestTimeMs());
        assertEquals(12, afterMixed.bestMoves());
        assertEquals(3, afterMixed.attempts());

        // Meilleur nombre de coups uniquement
        progressDao.saveResult(1, 2, 35_000L, 4);
        ProgressDao.ProgressRecord afterBestMoves = progressDao.getProgress(1).orElseThrow();
        assertEquals(3, afterBestMoves.stars());
        assertEquals(30_000L, afterBestMoves.bestTimeMs());
        assertEquals(4, afterBestMoves.bestMoves());
        assertEquals(4, afterBestMoves.attempts());
    }

    @Test
    void unlockRulesMatchSpecificationForLevelsAndTownWorld() throws SQLException {
        assertTrue(progressDao.isUnlocked(1));
        assertFalse(progressDao.isUnlocked(0));
        assertFalse(progressDao.isUnlocked(2));
        assertTrue(progressDao.isWorldUnlocked(World.GARDEN));
        assertFalse(progressDao.isWorldUnlocked(World.TOWN));

        // 0 étoile ne débloque pas le niveau suivant
        progressDao.saveResult(1, 0, 99_000L, 50);
        assertFalse(progressDao.isUnlocked(2));

        // 1 étoile sur le niveau 1 débloque le niveau 2
        progressDao.saveResult(1, 1, 55_000L, 10);
        assertTrue(progressDao.isUnlocked(2));
        assertFalse(progressDao.isUnlocked(3));

        // Finir le niveau 10 débloque le niveau 11 et le monde TOWN
        progressDao.saveResult(10, 1, 45_000L, 15);
        assertTrue(progressDao.isUnlocked(11));
        assertTrue(progressDao.isWorldUnlocked(World.TOWN));
    }

    @Test
    void totalStarsAndResetAllWorkProperly() throws SQLException {
        assertEquals(0, progressDao.getTotalStars());
        progressDao.saveResult(1, 3, 20_000L, 4);
        progressDao.saveResult(2, 2, 35_000L, 9);
        assertEquals(5, progressDao.getTotalStars());
        assertEquals(2, progressDao.getAllProgress().size());

        progressDao.resetAll();
        assertEquals(0, progressDao.getTotalStars());
        assertTrue(progressDao.getAllProgress().isEmpty());
        assertTrue(progressDao.getProgress(1).isEmpty());
        assertTrue(progressDao.isUnlocked(1));
        assertFalse(progressDao.isUnlocked(2));
    }

    @Test
    void rejectsInvalidValuesAndUnknownLevel() {
        assertThrows(IllegalArgumentException.class, () -> progressDao.saveResult(1, 4, 1000L, 5));
        assertThrows(IllegalArgumentException.class, () -> progressDao.saveResult(1, -1, 1000L, 5));
        assertThrows(IllegalArgumentException.class, () -> progressDao.saveResult(1, 1, -10L, 5));
        assertThrows(IllegalArgumentException.class, () -> progressDao.saveResult(1, 1, 1000L, -1));
        assertThrows(SQLException.class, () -> progressDao.saveResult(999, 2, 1000L, 5));
    }
}
