package ma.estk.gridlock3d.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;

/**
 * DAO d'accès aux réglages du joueur stockés dans la table {@code setting}.
 * Couche {@code db} : aucune dépendance à jMonkeyEngine.
 */
public class SettingsDao {

    public static final String KEY_MUSIC_VOLUME = "music_volume";
    public static final String KEY_SFX_VOLUME = "sfx_volume";
    public static final String KEY_SHADOWS = "shadows";
    public static final String KEY_ANTI_ALIASING = "anti_aliasing";
    public static final String KEY_KEY_MODE = "key_mode";

    public static final float DEFAULT_MUSIC_VOLUME = 0.65f;
    public static final float DEFAULT_SFX_VOLUME = 0.85f;
    public static final boolean DEFAULT_SHADOWS = true;
    public static final boolean DEFAULT_ANTI_ALIASING = true;
    public static final String DEFAULT_KEY_MODE = "CAMERA";

    private static final String UPSERT_SQL = """
            INSERT INTO setting(key, value)
            VALUES (?, ?)
            ON CONFLICT(key) DO UPDATE SET value = excluded.value;
            """;

    private static final String SELECT_BY_KEY_SQL = "SELECT value FROM setting WHERE key = ?;";

    private final Database database;

    /**
     * Crée un DAO des réglages rattaché à la base SQLite fournie.
     *
     * @param database gestionnaire de connexion SQLite
     */
    public SettingsDao(Database database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    /**
     * Enregistre ou met à jour un réglage clé/valeur (upsert).
     *
     * @param key   clé du réglage (non vide)
     * @param value valeur sérialisée (non nulle)
     * @throws SQLException en cas d'erreur SQLite
     */
    public void saveSetting(String key, String value) throws SQLException {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        String trimmedKey = key.trim();
        if (trimmedKey.isEmpty()) {
            throw new IllegalArgumentException("La clé du réglage ne peut pas être vide.");
        }
        Connection conn = database.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(UPSERT_SQL)) {
            ps.setString(1, trimmedKey);
            ps.setString(2, value);
            ps.executeUpdate();
        }
    }

    /**
     * Lit la valeur brute d'un réglage à partir de sa clé.
     *
     * @param key clé du réglage
     * @return la valeur si présente, sinon {@link Optional#empty()}
     * @throws SQLException en cas d'erreur SQLite
     */
    public Optional<String> getSetting(String key) throws SQLException {
        Objects.requireNonNull(key, "key");
        Connection conn = database.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(SELECT_BY_KEY_SQL)) {
            ps.setString(1, key.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(rs.getString("value")) : Optional.empty();
            }
        }
    }

    /**
     * Lit un réglage ou retourne {@code defaultValue} s'il est absent.
     *
     * @param key          clé du réglage
     * @param defaultValue valeur par défaut
     * @return la valeur enregistrée ou {@code defaultValue}
     * @throws SQLException en cas d'erreur SQLite
     */
    public String getSettingOrDefault(String key, String defaultValue) throws SQLException {
        return getSetting(key).orElse(defaultValue);
    }

    /** @return le volume de la musique compris entre {@code 0.0} et {@code 1.0} */
    public float getMusicVolume() throws SQLException {
        return parseClampedFloat(getSetting(KEY_MUSIC_VOLUME).orElse(null), DEFAULT_MUSIC_VOLUME);
    }

    /**
     * Enregistre le volume de la musique (borné entre {@code 0.0} et {@code 1.0}).
     *
     * @param volume volume souhaité
     */
    public void setMusicVolume(float volume) throws SQLException {
        saveSetting(KEY_MUSIC_VOLUME, Float.toString(clamp01(volume)));
    }

    /** @return le volume des effets sonores compris entre {@code 0.0} et {@code 1.0} */
    public float getSfxVolume() throws SQLException {
        return parseClampedFloat(getSetting(KEY_SFX_VOLUME).orElse(null), DEFAULT_SFX_VOLUME);
    }

    /**
     * Enregistre le volume des effets sonores (borné entre {@code 0.0} et {@code 1.0}).
     *
     * @param volume volume souhaité
     */
    public void setSfxVolume(float volume) throws SQLException {
        saveSetting(KEY_SFX_VOLUME, Float.toString(clamp01(volume)));
    }

    /** @return {@code true} si les ombres 3D sont activées */
    public boolean isShadowsEnabled() throws SQLException {
        return parseBoolean(getSetting(KEY_SHADOWS).orElse(null), DEFAULT_SHADOWS);
    }

    /**
     * Active ou désactive les ombres 3D dans les réglages persistés.
     *
     * @param enabled état souhaité
     */
    public void setShadowsEnabled(boolean enabled) throws SQLException {
        saveSetting(KEY_SHADOWS, Boolean.toString(enabled));
    }

    /** @return {@code true} si l'anti-aliasing est activé */
    public boolean isAntiAliasingEnabled() throws SQLException {
        return parseBoolean(getSetting(KEY_ANTI_ALIASING).orElse(null), DEFAULT_ANTI_ALIASING);
    }

    /**
     * Active ou désactive l'anti-aliasing dans les réglages persistés.
     *
     * @param enabled état souhaité
     */
    public void setAntiAliasingEnabled(boolean enabled) throws SQLException {
        saveSetting(KEY_ANTI_ALIASING, Boolean.toString(enabled));
    }

    /** @return le mode de touches actif ({@code "CAMERA"} par défaut) */
    public String getKeyMode() throws SQLException {
        return getSettingOrDefault(KEY_KEY_MODE, DEFAULT_KEY_MODE);
    }

    /**
     * Enregistre le mode de touches choisi par le joueur.
     *
     * @param keyMode identifiant du mode de touches (non vide)
     */
    public void setKeyMode(String keyMode) throws SQLException {
        Objects.requireNonNull(keyMode, "keyMode");
        String trimmed = keyMode.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Le mode de touches ne peut pas être vide.");
        }
        saveSetting(KEY_KEY_MODE, trimmed);
    }

    private static float clamp01(float value) {
        if (Float.isNaN(value)) {
            return 0f;
        }
        return Math.max(0f, Math.min(1f, value));
    }

    private static float parseClampedFloat(String raw, float fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return clamp01(Float.parseFloat(raw.trim()));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static boolean parseBoolean(String raw, boolean fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        if ("true".equalsIgnoreCase(raw.trim()) || "1".equals(raw.trim())) {
            return true;
        }
        if ("false".equalsIgnoreCase(raw.trim()) || "0".equals(raw.trim())) {
            return false;
        }
        return fallback;
    }
}
