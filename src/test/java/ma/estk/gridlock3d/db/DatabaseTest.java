package ma.estk.gridlock3d.db;

import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests unitaires de {@link Database} utilisant SQLite en mémoire ({@code jdbc:sqlite::memory:}).
 */
class DatabaseTest {

    private static final String IN_MEMORY_URL = "jdbc:sqlite::memory:";

    @Test
    void initCreatesAllFourRequiredTables() throws SQLException {
        try (Database db = new Database(IN_MEMORY_URL)) {
            db.init();
            Connection conn = db.getConnection();
            assertNotNull(conn);
            assertFalse(conn.isClosed());

            Set<String> tables = new HashSet<>();
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("SELECT name FROM sqlite_master WHERE type = 'table'")) {
                while (rs.next()) {
                    tables.add(rs.getString("name"));
                }
            }

            assertTrue(tables.contains("level"));
            assertTrue(tables.contains("progress"));
            assertTrue(tables.contains("custom_level"));
            assertTrue(tables.contains("setting"));
        }
    }

    @Test
    void initIsIdempotentAndReusesConnection() throws SQLException {
        try (Database db = new Database(IN_MEMORY_URL)) {
            db.init();
            Connection first = db.getConnection();
            db.init();
            Connection second = db.getConnection();
            assertSame(first, second);
        }
    }

    @Test
    void foreignKeyAndCheckConstraintsAreEnforced() throws SQLException {
        try (Database db = new Database(IN_MEMORY_URL)) {
            db.init();
            Connection conn = db.getConnection();

            // progress.level_id référence level(id)
            assertThrows(SQLException.class, () -> {
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO progress(level_id, stars) VALUES (?, ?)")) {
                    ps.setInt(1, 99);
                    ps.setInt(2, 1);
                    ps.executeUpdate();
                }
            });

            // Insertion d'un niveau valide puis d'une progression invalide (stars > 3)
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO level(id, world, file, optimal_moves, star3_sec, star2_sec) VALUES (?, ?, ?, ?, ?, ?)")) {
                ps.setInt(1, 1);
                ps.setString(2, "GARDEN");
                ps.setString(3, "Levels/garden/level-01.lvl");
                ps.setInt(4, 4);
                ps.setInt(5, 25);
                ps.setInt(6, 50);
                ps.executeUpdate();
            }

            assertThrows(SQLException.class, () -> {
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO progress(level_id, stars) VALUES (?, ?)")) {
                    ps.setInt(1, 1);
                    ps.setInt(2, 4);
                    ps.executeUpdate();
                }
            });

            // custom_level.grid doit faire exactement 36 caractères
            assertThrows(SQLException.class, () -> {
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO custom_level(name, grid) VALUES (?, ?)")) {
                    ps.setString(1, "Invalide");
                    ps.setString(2, "trop_court");
                    ps.executeUpdate();
                }
            });

            // setting accepte une paire clé/valeur
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO setting(key, value) VALUES (?, ?)")) {
                ps.setString(1, "music_volume");
                ps.setString(2, "0.8");
                assertEquals(1, ps.executeUpdate());
            }
        }
    }

    @Test
    void rejectsNullOrBlankJdbcUrl() {
        assertThrows(NullPointerException.class, () -> new Database((String) null));
        assertThrows(IllegalArgumentException.class, () -> new Database("   "));
    }
}
