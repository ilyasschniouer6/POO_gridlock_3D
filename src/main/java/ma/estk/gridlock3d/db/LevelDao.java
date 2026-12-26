package ma.estk.gridlock3d.db;

import ma.estk.gridlock3d.io.LevelRepository;
import ma.estk.gridlock3d.model.Level;
import ma.estk.gridlock3d.model.World;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * DAO d'accès aux métadonnées des niveaux officiels dans la table {@code level}.
 * Alimenté au lancement depuis les fichiers {@code .lvl} via {@link LevelRepository}
 * sans dupliquer la logique de parsing.
 * Couche {@code db} : aucune dépendance à jMonkeyEngine.
 */
public class LevelDao {

    /**
     * Enregistrement immuable représentant une ligne de la table {@code level}.
     *
     * @param id           numéro global du niveau (1 à 20)
     * @param world        monde associé ({@link World#GARDEN} ou {@link World#TOWN})
     * @param file         chemin ressource du fichier {@code .lvl}
     * @param optimalMoves nombre optimal de coups calculé par le BFS
     * @param star3Sec     seuil en secondes pour 3 étoiles
     * @param star2Sec     seuil en secondes pour 2 étoiles
     */
    public record LevelRecord(
            int id,
            World world,
            String file,
            int optimalMoves,
            int star3Sec,
            int star2Sec
    ) {}

    private static final String UPSERT_SQL = """
            INSERT INTO level(id, world, file, optimal_moves, star3_sec, star2_sec)
            VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                world = excluded.world,
                file = excluded.file,
                optimal_moves = excluded.optimal_moves,
                star3_sec = excluded.star3_sec,
                star2_sec = excluded.star2_sec;
            """;

    private static final String SELECT_ALL_SQL = """
            SELECT id, world, file, optimal_moves, star3_sec, star2_sec
            FROM level
            ORDER BY id ASC;
            """;

    private static final String SELECT_BY_WORLD_SQL = """
            SELECT id, world, file, optimal_moves, star3_sec, star2_sec
            FROM level
            WHERE world = ?
            ORDER BY id ASC;
            """;

    private static final String SELECT_BY_ID_SQL = """
            SELECT id, world, file, optimal_moves, star3_sec, star2_sec
            FROM level
            WHERE id = ?;
            """;

    private final Database database;

    /**
     * Crée un DAO de niveaux officiels rattaché à la base SQLite fournie.
     *
     * @param database gestionnaire de connexion SQLite
     */
    public LevelDao(Database database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    /**
     * Synchronise la table {@code level} à partir des niveaux officiels chargés par {@link LevelRepository}.
     *
     * @param repository dépôt officiel des niveaux {@code .lvl}
     * @return nombre de niveaux insérés ou mis à jour
     * @throws SQLException en cas d'erreur SQLite
     */
    public int syncFromRepository(LevelRepository repository) throws SQLException {
        Objects.requireNonNull(repository, "repository");
        return syncFromLevels(repository.getAllOfficialLevels());
    }

    /**
     * Insère ou met à jour la table {@code level} à partir d'une collection d'objets {@link Level}.
     * L'opération est exécutée dans une transaction unique.
     *
     * @param levels niveaux à synchroniser
     * @return nombre de niveaux insérés ou mis à jour
     * @throws SQLException en cas d'erreur SQLite
     */
    public int syncFromLevels(Collection<Level> levels) throws SQLException {
        Objects.requireNonNull(levels, "levels");
        Connection conn = database.getConnection();
        boolean previousAutoCommit = conn.getAutoCommit();
        int count = 0;
        try {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(UPSERT_SQL)) {
                for (Level level : levels) {
                    Objects.requireNonNull(level, "level");
                    ps.setInt(1, level.getId());
                    ps.setString(2, level.getWorld().name());
                    ps.setString(3, level.getSourcePath());
                    ps.setInt(4, level.getOptimalMoves());
                    ps.setInt(5, level.getStar3Sec());
                    ps.setInt(6, level.getStar2Sec());
                    ps.addBatch();
                    count++;
                }
                ps.executeBatch();
            }
            conn.commit();
            return count;
        } catch (SQLException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(previousAutoCommit);
        }
    }

    /**
     * Retourne tous les niveaux officiels enregistrés, triés par identifiant croissant.
     *
     * @return liste des niveaux
     * @throws SQLException en cas d'erreur SQLite
     */
    public List<LevelRecord> findAll() throws SQLException {
        List<LevelRecord> list = new ArrayList<>();
        Connection conn = database.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(SELECT_ALL_SQL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    /**
     * Retourne les niveaux appartenant à un monde donné, triés par identifiant croissant.
     *
     * @param world monde recherché
     * @return liste des niveaux de ce monde
     * @throws SQLException en cas d'erreur SQLite
     */
    public List<LevelRecord> findByWorld(World world) throws SQLException {
        Objects.requireNonNull(world, "world");
        List<LevelRecord> list = new ArrayList<>();
        Connection conn = database.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(SELECT_BY_WORLD_SQL)) {
            ps.setString(1, world.name());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    /**
     * Recherche un niveau officiel par son identifiant global.
     *
     * @param id identifiant global du niveau
     * @return le niveau s'il existe, sinon {@link Optional#empty()}
     * @throws SQLException en cas d'erreur SQLite
     */
    public Optional<LevelRecord> findById(int id) throws SQLException {
        Connection conn = database.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(SELECT_BY_ID_SQL)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        }
    }

    private static LevelRecord mapRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        World world = World.fromString(rs.getString("world"));
        String file = rs.getString("file");
        int optimalMoves = rs.getInt("optimal_moves");
        int star3Sec = rs.getInt("star3_sec");
        int star2Sec = rs.getInt("star2_sec");
        return new LevelRecord(id, world, file, optimalMoves, star3Sec, star2Sec);
    }
}
