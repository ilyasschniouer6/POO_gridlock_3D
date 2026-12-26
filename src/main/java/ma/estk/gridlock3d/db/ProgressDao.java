package ma.estk.gridlock3d.db;

import ma.estk.gridlock3d.model.World;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * DAO gérant la progression du joueur dans la table {@code progress} :
 * enregistrement des meilleurs scores (upsert), calcul des étoiles totales,
 * déblocage des niveaux/mondes et réinitialisation.
 * Couche {@code db} : aucune dépendance à jMonkeyEngine.
 */
public class ProgressDao {

    /**
     * Enregistrement immuable représentant la progression sauvegardée pour un niveau.
     *
     * @param levelId    identifiant global du niveau
     * @param stars      meilleur nombre d'étoiles obtenu (0 à 3)
     * @param bestTimeMs meilleur temps en millisecondes (ou {@code null})
     * @param bestMoves  meilleur nombre de coups (ou {@code null})
     * @param attempts   nombre total de tentatives réussies enregistrées
     * @param lastPlayed horodatage SQLite de la dernière partie
     */
    public record ProgressRecord(
            int levelId,
            int stars,
            Long bestTimeMs,
            Integer bestMoves,
            int attempts,
            String lastPlayed
    ) {}

    private static final String UPSERT_RESULT_SQL = """
            INSERT INTO progress(level_id, stars, best_time_ms, best_moves, attempts, last_played)
            VALUES (?, ?, ?, ?, 1, datetime('now'))
            ON CONFLICT(level_id) DO UPDATE SET
                stars = MAX(stars, excluded.stars),
                best_time_ms = MIN(COALESCE(best_time_ms, excluded.best_time_ms), excluded.best_time_ms),
                best_moves = MIN(COALESCE(best_moves, excluded.best_moves), excluded.best_moves),
                attempts = attempts + 1,
                last_played = datetime('now');
            """;

    private static final String SELECT_BY_LEVEL_SQL = """
            SELECT level_id, stars, best_time_ms, best_moves, attempts, last_played
            FROM progress
            WHERE level_id = ?;
            """;

    private static final String SELECT_ALL_SQL = """
            SELECT level_id, stars, best_time_ms, best_moves, attempts, last_played
            FROM progress
            ORDER BY level_id ASC;
            """;

    private static final String SELECT_STARS_SQL = "SELECT stars FROM progress WHERE level_id = ?;";
    private static final String SELECT_TOTAL_STARS_SQL = "SELECT COALESCE(SUM(stars), 0) AS total FROM progress;";
    private static final String DELETE_ALL_SQL = "DELETE FROM progress;";

    private final Database database;

    /**
     * Crée un DAO de progression rattaché à la base SQLite fournie.
     *
     * @param database gestionnaire de connexion SQLite
     */
    public ProgressDao(Database database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    /**
     * Enregistre le résultat d'un niveau par upsert : conserve toujours le meilleur
     * nombre d'étoiles, le meilleur temps et le meilleur nombre de coups, tout en
     * incrémentant {@code attempts} et en mettant à jour {@code last_played}.
     *
     * @param levelId identifiant global du niveau
     * @param stars   étoiles obtenues (entre 0 et 3)
     * @param timeMs  temps réalisé en millisecondes (≥ 0)
     * @param moves   nombre de coups réalisés (≥ 0)
     * @throws SQLException en cas d'erreur SQLite ou de violation de clé étrangère
     */
    public void saveResult(int levelId, int stars, long timeMs, int moves) throws SQLException {
        if (stars < 0 || stars > 3) {
            throw new IllegalArgumentException("Le nombre d'étoiles doit être compris entre 0 et 3 : " + stars);
        }
        if (timeMs < 0L) {
            throw new IllegalArgumentException("Le temps ne peut pas être négatif : " + timeMs);
        }
        if (moves < 0) {
            throw new IllegalArgumentException("Le nombre de coups ne peut pas être négatif : " + moves);
        }
        Connection conn = database.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(UPSERT_RESULT_SQL)) {
            ps.setInt(1, levelId);
            ps.setInt(2, stars);
            ps.setLong(3, timeMs);
            ps.setInt(4, moves);
            ps.executeUpdate();
        }
    }

    /**
     * Retourne la progression enregistrée pour un niveau donné.
     *
     * @param levelId identifiant global du niveau
     * @return l'enregistrement s'il existe, sinon {@link Optional#empty()}
     * @throws SQLException en cas d'erreur SQLite
     */
    public Optional<ProgressRecord> getProgress(int levelId) throws SQLException {
        Connection conn = database.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(SELECT_BY_LEVEL_SQL)) {
            ps.setInt(1, levelId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        }
    }

    /**
     * Retourne toutes les progressions enregistrées, triées par {@code level_id}.
     *
     * @return liste des progressions
     * @throws SQLException en cas d'erreur SQLite
     */
    public List<ProgressRecord> getAllProgress() throws SQLException {
        List<ProgressRecord> list = new ArrayList<>();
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
     * Retourne le meilleur nombre d'étoiles obtenu sur un niveau (0 si non joué).
     *
     * @param levelId identifiant global du niveau
     * @return nombre d'étoiles entre 0 et 3
     * @throws SQLException en cas d'erreur SQLite
     */
    public int getStars(int levelId) throws SQLException {
        Connection conn = database.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(SELECT_STARS_SQL)) {
            ps.setInt(1, levelId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt("stars") : 0;
            }
        }
    }

    /**
     * Calcule la somme totale des étoiles obtenues sur l'ensemble des niveaux.
     *
     * @return total des étoiles (0 si aucune progression)
     * @throws SQLException en cas d'erreur SQLite
     */
    public int getTotalStars() throws SQLException {
        Connection conn = database.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(SELECT_TOTAL_STARS_SQL);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt("total") : 0;
        }
    }

    /**
     * Indique si un niveau est débloqué selon la règle R7 :
     * le niveau 1 l'est toujours ; le niveau {@code n} l'est si le niveau {@code n - 1}
     * possède au moins 1 étoile.
     *
     * @param levelId identifiant global du niveau (≥ 1)
     * @return {@code true} si le niveau est jouable
     * @throws SQLException en cas d'erreur SQLite
     */
    public boolean isUnlocked(int levelId) throws SQLException {
        if (levelId <= 1) {
            return levelId == 1;
        }
        return getStars(levelId - 1) >= 1;
    }

    /**
     * Indique si un monde est débloqué selon la règle R7 :
     * {@link World#GARDEN} est toujours ouvert ; {@link World#TOWN} s'ouvre après le niveau 10.
     *
     * @param world monde à vérifier
     * @return {@code true} si le monde est accessible
     * @throws SQLException en cas d'erreur SQLite
     */
    public boolean isWorldUnlocked(World world) throws SQLException {
        Objects.requireNonNull(world, "world");
        return isUnlocked(world.getFirstLevelId());
    }

    /**
     * Efface toute la progression enregistrée dans la table {@code progress}.
     *
     * @throws SQLException en cas d'erreur SQLite
     */
    public void resetAll() throws SQLException {
        Connection conn = database.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(DELETE_ALL_SQL)) {
            ps.executeUpdate();
        }
    }

    private static ProgressRecord mapRow(ResultSet rs) throws SQLException {
        int levelId = rs.getInt("level_id");
        int stars = rs.getInt("stars");
        long rawTime = rs.getLong("best_time_ms");
        Long bestTimeMs = rs.wasNull() ? null : rawTime;
        int rawMoves = rs.getInt("best_moves");
        Integer bestMoves = rs.wasNull() ? null : rawMoves;
        int attempts = rs.getInt("attempts");
        String lastPlayed = rs.getString("last_played");
        return new ProgressRecord(levelId, stars, bestTimeMs, bestMoves, attempts, lastPlayed);
    }
}
