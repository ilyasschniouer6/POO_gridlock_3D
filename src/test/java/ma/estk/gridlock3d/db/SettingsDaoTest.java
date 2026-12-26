package ma.estk.gridlock3d.db;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests unitaires de {@link SettingsDao} sur base SQLite en mémoire.
 */
class SettingsDaoTest {

    private Database database;
    private SettingsDao settingsDao;

    @BeforeEach
    void setUp() throws SQLException {
        database = new Database("jdbc:sqlite::memory:");
        database.init();
        settingsDao = new SettingsDao(database);
    }

    @AfterEach
    void tearDown() throws SQLException {
        database.close();
    }

    @Test
    void returnsDefaultsWhenTableIsEmpty() throws SQLException {
        assertTrue(settingsDao.getSetting("unknown").isEmpty());
        assertEquals("fallback", settingsDao.getSettingOrDefault("unknown", "fallback"));
        assertEquals(SettingsDao.DEFAULT_MUSIC_VOLUME, settingsDao.getMusicVolume(), 0.0001f);
        assertEquals(SettingsDao.DEFAULT_SFX_VOLUME, settingsDao.getSfxVolume(), 0.0001f);
        assertTrue(settingsDao.isShadowsEnabled());
        assertTrue(settingsDao.isAntiAliasingEnabled());
        assertEquals(SettingsDao.DEFAULT_KEY_MODE, settingsDao.getKeyMode());
    }

    @Test
    void saveAndUpdateSettingsViaUpsert() throws SQLException {
        settingsDao.saveSetting("custom_key", "v1");
        assertEquals("v1", settingsDao.getSetting("custom_key").orElseThrow());

        settingsDao.saveSetting("custom_key", "v2");
        assertEquals("v2", settingsDao.getSetting("custom_key").orElseThrow());

        settingsDao.setMusicVolume(0.4f);
        settingsDao.setSfxVolume(1.5f); // borné à 1.0
        settingsDao.setShadowsEnabled(false);
        settingsDao.setAntiAliasingEnabled(false);
        settingsDao.setKeyMode("VEHICLE_AXIS");

        assertEquals(0.4f, settingsDao.getMusicVolume(), 0.0001f);
        assertEquals(1.0f, settingsDao.getSfxVolume(), 0.0001f);
        assertFalse(settingsDao.isShadowsEnabled());
        assertFalse(settingsDao.isAntiAliasingEnabled());
        assertEquals("VEHICLE_AXIS", settingsDao.getKeyMode());

        settingsDao.setMusicVolume(-0.2f); // borné à 0.0
        assertEquals(0.0f, settingsDao.getMusicVolume(), 0.0001f);
    }

    @Test
    void rejectsBlankOrNullKeysAndValues() {
        assertThrows(IllegalArgumentException.class, () -> settingsDao.saveSetting("   ", "val"));
        assertThrows(NullPointerException.class, () -> settingsDao.saveSetting(null, "val"));
        assertThrows(NullPointerException.class, () -> settingsDao.saveSetting("k", null));
        assertThrows(IllegalArgumentException.class, () -> settingsDao.setKeyMode(" "));
    }
}
