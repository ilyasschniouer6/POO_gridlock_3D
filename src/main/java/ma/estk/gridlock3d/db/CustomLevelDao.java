package ma.estk.gridlock3d.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * DAO gérant les niveaux créés dans l'éditeur (table {@code custom_level}).
 * Couche {@code db} : aucune dépendance à jMonkeyEngine.
 */
public class CustomLevelDao {

    public static final int GRID_LENGTH = 36;

    /**
     * Enregistrement immuable d'un niveau personnalisé sauvegardé en base.
     *
     * @param id           identifiant auto-incrémenté
     * @param name         nom du niveau
     * @param grid36       représentation compacte de la grille (36 caractères)
     * @param optimalMoves nombre optimal de coups calculé par le BFS (ou {@code null})
     * @param createdAt    date de création SQLite
     */
    public record CustomLevelRecord(
            int id,
            String name,
            String grid36,
            Integer optimalMoves,
            String createdAt
    ) {}

    private static final String INSERT_SQL = """
            INSERT INTO custom_level(name, grid, optimal_moves)
            VALUES (?, ?, ?);
            """;

    private static final String SELECT_ALL_SQL = """
            SELECT id, name, grid, optimal_moves, created_at
            FROM custom_level
            ORDER BY id DESC;
            """;

    private static final String SELECT_BY_ID_SQL = """
            SELECT id, name, grid, optimal_moves, created_at
            FROM custom_level
            WHERE id = ?;
            """;

    private static final String DELETE_BY_ID_SQL = "DELETE FROM custom_level WHERE id = ?;";

    private final Database database;

    /**
     * Crée un DAO pour les niveaux personnalisés rattaché à la base SQLite fournie.
     *
     * @param database gestionnaire de connexion SQLite
     */
    public CustomLevelDao(Database database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    /**
     * Enregistre un nouveau niveau personnalisé dans {@code custom_level}.
     *
     * @param name         nom du niveau (non vide)
     * @param grid36       grille sérialisée de 36 caractères exactement
     * @param optimalMoves nombre optimal de coups (peut être {@code null})
     * @return l'identifiant auto-généré de la ligne insérée
     * @throws SQLException en cas d'erreur SQLite
     */
    public int save(String name, String grid36, Integer optimalMoves) throws SQLException {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(grid36, "grid36");
        String trimmedName = name.trim();
        if (trimmedName.isEmpty()) {
            throw new IllegalArgumentException("Le nom du niveau personnalisé ne peut pas être vide.");
        }
        if (grid36.length() != GRID_LENGTH) {
            throw new IllegalArgumentException(
                    "La grille doit contenir exactement 36 caractères (trouvé : " + grid36.length() + ").");
        }
        Connection conn = database.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, trimmedName);
            ps.setString(2, grid36);
            if (optimalMoves == null) {
                ps.setNull(3, Types.INTEGER);
            } else {
                ps.setInt(3, optimalMoves);
            }
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new SQLException("Impossible de récupérer l'identifiant du niveau personnalisé inséré.");
    }

    /**
     * Liste tous les niveaux personnalisés (du plus récent au plus ancien).
     * Signature attendue par {@code EditorState}.
     *
     * @return liste des niveaux personnalisés
     * @throws SQLException en cas d'erreur SQLite
     */
    public List<CustomLevelRecord> listAll() throws SQLException {
        List<CustomLevelRecord> results = new ArrayList<>();
        Connection conn = database.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(SELECT_ALL_SQL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                results.add(mapRow(rs));
            }
        }
        return results;
    }

    /**
     * Alias de {@link #listAll()} retournant tous les niveaux personnalisés.
     *
     * @return liste des niveaux personnalisés
     * @throws SQLException en cas d'erreur SQLite
     */
    public List<CustomLevelRecord> findAll() throws SQLException {
        return listAll();
    }

    /**
     * Recherche un niveau personnalisé par son identifiant.
     *
     * @param id identifiant du niveau
     * @return l'enregistrement s'il existe, sinon {@link Optional#empty()}
     * @throws SQLException en cas d'erreur SQLite
     */
    public Optional<CustomLevelRecord> findById(int id) throws SQLException {
        Connection conn = database.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(SELECT_BY_ID_SQL)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        }
    }

    /**
     * Supprime un niveau personnalisé à partir de son identifiant.
     *
     * @param id identifiant du niveau à supprimer
     * @return {@code true} si une ligne a été supprimée
     * @throws SQLException en cas d'erreur SQLite
     */
    public boolean delete(int id) throws SQLException {
        Connection conn = database.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(DELETE_BY_ID_SQL)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    private static CustomLevelRecord mapRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String name = rs.getString("name");
        String grid = rs.getString("grid");
        int rawOpt = rs.getInt("optimal_moves");
        Integer optimalMoves = rs.wasNull() ? null : rawOpt;
        String createdAt = rs.getString("created_at");
        return new CustomLevelRecord(id, name, grid, optimalMoves, createdAt);
    }
}
