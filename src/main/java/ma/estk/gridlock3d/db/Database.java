package ma.estk.gridlock3d.db;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;

/**
 * Gère la connexion SQLite et l'initialisation du schéma de base de données de Gridlock 3D.
 * Couche {@code db} : aucune dépendance à jMonkeyEngine.
 * Le chemin du fichier (ou l'URL JDBC, ex. {@code jdbc:sqlite::memory:}) est fourni en paramètre.
 */
public class Database implements AutoCloseable {

    private static final String SQLITE_PREFIX = "jdbc:sqlite:";

    private static final String ENABLE_FOREIGN_KEYS = "PRAGMA foreign_keys = ON;";

    private static final String CREATE_LEVEL_TABLE = """
            CREATE TABLE IF NOT EXISTS level (
                id INTEGER PRIMARY KEY,
                world TEXT NOT NULL,
                file TEXT NOT NULL,
                optimal_moves INTEGER NOT NULL,
                star3_sec INTEGER NOT NULL,
                star2_sec INTEGER NOT NULL
            );
            """;

    private static final String CREATE_PROGRESS_TABLE = """
            CREATE TABLE IF NOT EXISTS progress (
                level_id INTEGER PRIMARY KEY REFERENCES level(id),
                stars INTEGER NOT NULL DEFAULT 0 CHECK (stars BETWEEN 0 AND 3),
                best_time_ms INTEGER,
                best_moves INTEGER,
                attempts INTEGER NOT NULL DEFAULT 0,
                last_played TEXT
            );
            """;

    private static final String CREATE_CUSTOM_LEVEL_TABLE = """
            CREATE TABLE IF NOT EXISTS custom_level (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                grid TEXT NOT NULL CHECK (length(grid) = 36),
                optimal_moves INTEGER,
                created_at TEXT DEFAULT CURRENT_TIMESTAMP
            );
            """;

    private static final String CREATE_SETTING_TABLE = """
            CREATE TABLE IF NOT EXISTS setting (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL
            );
            """;

    private final String jdbcUrl;
    private final Path dbFile;
    private Connection connection;

    /**
     * Crée une instance de {@link Database} à partir d'une URL JDBC SQLite.
     *
     * @param jdbcUrl URL JDBC complète (ex. {@code jdbc:sqlite::memory:} ou {@code jdbc:sqlite:/chemin/gridlock.db})
     */
    public Database(String jdbcUrl) {
        Objects.requireNonNull(jdbcUrl, "jdbcUrl");
        String trimmed = jdbcUrl.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("L'URL JDBC ne peut pas être vide.");
        }
        this.jdbcUrl = trimmed.startsWith(SQLITE_PREFIX) ? trimmed : SQLITE_PREFIX + trimmed;
        this.dbFile = extractFilePath(this.jdbcUrl);
    }

    /**
     * Crée une instance de {@link Database} à partir d'un chemin de fichier SQLite.
     *
     * @param dbFile chemin du fichier SQLite à ouvrir ou créer
     */
    public Database(Path dbFile) {
        Objects.requireNonNull(dbFile, "dbFile");
        this.dbFile = dbFile.toAbsolutePath();
        this.jdbcUrl = SQLITE_PREFIX + this.dbFile;
    }

    /**
     * Retourne une connexion SQLite active avec les clés étrangères activées.
     * La connexion est conservée ouverte afin que les bases en mémoire ({@code :memory:})
     * restent accessibles entre plusieurs appels.
     *
     * @return la connexion JDBC SQLite active
     * @throws SQLException en cas d'erreur d'ouverture de la connexion
     */
    public synchronized Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            ensureParentDirectoryExists();
            connection = DriverManager.getConnection(jdbcUrl);
            try (Statement stmt = connection.createStatement()) {
                stmt.execute(ENABLE_FOREIGN_KEYS);
            }
        }
        return connection;
    }

    /**
     * Initialise la base de données en créant les quatre tables du cahier des charges
     * ({@code level}, {@code progress}, {@code custom_level}, {@code setting}) si elles n'existent pas.
     * L'opération est idempotente.
     *
     * @throws SQLException en cas d'erreur lors de l'exécution du DDL SQLite
     */
    public synchronized void init() throws SQLException {
        Connection conn = getConnection();
        try (Statement stmt = conn.createStatement()) {
            stmt.execute(ENABLE_FOREIGN_KEYS);
            stmt.execute(CREATE_LEVEL_TABLE);
            stmt.execute(CREATE_PROGRESS_TABLE);
            stmt.execute(CREATE_CUSTOM_LEVEL_TABLE);
            stmt.execute(CREATE_SETTING_TABLE);
        }
    }

    /**
     * Retourne l'URL JDBC utilisée par cette instance.
     *
     * @return l'URL JDBC SQLite
     */
    public String getJdbcUrl() {
        return jdbcUrl;
    }

    /**
     * Ferme la connexion SQLite courante si elle est ouverte.
     *
     * @throws SQLException en cas d'erreur lors de la fermeture
     */
    @Override
    public synchronized void close() throws SQLException {
        if (connection != null && !connection.isClosed()) {
            connection.close();
        }
        connection = null;
    }

    private void ensureParentDirectoryExists() throws SQLException {
        if (dbFile == null) {
            return;
        }
        Path parent = dbFile.getParent();
        if (parent != null && !Files.exists(parent)) {
            try {
                Files.createDirectories(parent);
            } catch (IOException e) {
                throw new SQLException("Impossible de créer le dossier de la base de données : " + parent, e);
            }
        }
    }

    private static Path extractFilePath(String url) {
        String target = url.substring(SQLITE_PREFIX.length());
        if (target.isEmpty() || ":memory:".equals(target) || target.startsWith("file:")) {
            return null;
        }
        return Path.of(target).toAbsolutePath();
    }
}
