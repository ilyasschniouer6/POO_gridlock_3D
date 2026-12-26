package ma.estk.gridlock3d.audio;

import com.jme3.asset.AssetManager;
import com.jme3.audio.AudioData;
import com.jme3.audio.AudioNode;
import com.jme3.scene.Node;
import ma.estk.gridlock3d.model.World;
import ma.estk.gridlock3d.util.Constants;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Gestionnaire audio centralisé (T8.1, T8.2) : effets sonores ({@code assets/Sounds/}),
 * musiques en boucle et ambiances par monde ({@code assets/Music/}), fondu enchaîné
 * entre pistes, contrôle du volume musique / effets et mode muet.
 * Tout fichier absent déclenche un avertissement sans faire planter le jeu.
 */
public class SoundManager {

    private static final Logger LOGGER = Logger.getLogger(SoundManager.class.getName());
    private static final float FADE_SPEED = 1.2f;
    private static final float AMBIENCE_RATIO = 0.45f;

    // --- Effets sonores (construits depuis Constants.SOUND_DIR) ---
    private static final String SFX_CLICK = Constants.SOUND_DIR + "click.wav";
    private static final String SFX_ENGINE_START = Constants.SOUND_DIR + "engine_start.wav";
    private static final String SFX_ENGINE_LOOP = Constants.SOUND_DIR + "engine_loop.wav";
    private static final String SFX_ENGINE_ACCEL = Constants.SOUND_DIR + "engine_accel.wav";
    private static final String SFX_BRAKE = Constants.SOUND_DIR + "brake.wav";
    private static final String SFX_BUMP = Constants.SOUND_DIR + "bump.wav";
    private static final String SFX_HORN = Constants.SOUND_DIR + "horn.wav";
    private static final String SFX_STAR = Constants.SOUND_DIR + "star.wav";
    private static final String SFX_WIN = Constants.SOUND_DIR + "win.wav";

    // --- Musiques et ambiances (construites depuis Constants.MUSIC_DIR) ---
    private static final String MUSIC_MENU = Constants.MUSIC_DIR + "menu.ogg";
    private static final String MUSIC_GARDEN = Constants.MUSIC_DIR + "garden.ogg";
    private static final String MUSIC_TOWN = Constants.MUSIC_DIR + "town.ogg";
    private static final String AMB_BIRDS = Constants.MUSIC_DIR + "amb_birds.ogg";
    private static final String AMB_CITY = Constants.MUSIC_DIR + "amb_city.ogg";

    private final AssetManager assetManager;
    private final Node audioRoot;
    private final Map<String, AudioNode> sfxCache = new HashMap<>();

    private AudioNode engineLoopNode;
    private AudioNode currentMusic;
    private AudioNode fadingOutMusic;
    private AudioNode currentAmbience;
    private String currentMusicPath;

    private float musicVolume = 0.65f;
    private float sfxVolume = 0.85f;
    private float fadeInLevel = 1f;
    private float fadeOutLevel = 0f;
    private boolean muted = false;

    /**
     * Crée le gestionnaire audio rattaché au nœud racine de la scène.
     *
     * @param assetManager gestionnaire d'assets jME
     * @param rootNode     nœud parent des {@link AudioNode}
     */
    public SoundManager(AssetManager assetManager, Node rootNode) {
        this.assetManager = Objects.requireNonNull(assetManager, "assetManager");
        this.audioRoot = new Node("AudioRoot");
        if (rootNode != null) {
            rootNode.attachChild(audioRoot);
        }
    }

    /** Met à jour le fondu enchaîné entre les pistes musicales. */
    public void update(float tpf) {
        if (fadingOutMusic != null) {
            fadeOutLevel = Math.max(0f, fadeOutLevel - FADE_SPEED * tpf);
            fadingOutMusic.setVolume(effectiveMusicVolume() * fadeOutLevel);
            if (fadeOutLevel <= 0f) {
                fadingOutMusic.stop();
                audioRoot.detachChild(fadingOutMusic);
                fadingOutMusic = null;
            }
        }
        if (currentMusic != null && fadeInLevel < 1f) {
            fadeInLevel = Math.min(1f, fadeInLevel + FADE_SPEED * tpf);
            currentMusic.setVolume(effectiveMusicVolume() * fadeInLevel);
        }
    }

    // --- Effets sonores (T8.1) ---

    /** Joue le son de clic d'interface. */
    public void playClick() {
        playSfx(SFX_CLICK, 1.0f);
    }

    /** Joue le son de choc / coup refusé. */
    public void playBump() {
        playSfx(SFX_BUMP, 1.0f);
    }

    /** Joue le son de démarrage moteur lors de la sélection d'un véhicule. */
    public void playEngineStart() {
        playSfx(SFX_ENGINE_START, 0.9f);
    }

    /** Joue le son d'accélération. */
    public void playEngineAccel() {
        playSfx(SFX_ENGINE_ACCEL, 0.85f);
    }

    /** Joue le son de freinage au relâchement. */
    public void playBrake() {
        playSfx(SFX_BRAKE, 0.85f);
    }

    /** Joue un bref coup de klaxon. */
    public void playHorn() {
        playSfx(SFX_HORN, 0.85f);
    }

    /** Joue le son d'apparition d'une étoile sur l'écran de résultat. */
    public void playStar() {
        playSfx(SFX_STAR, 1.0f);
    }

    /** Joue la fanfare de victoire. */
    public void playWin() {
        playSfx(SFX_WIN, 1.0f);
    }

    /** Démarre la boucle moteur si elle n'est pas déjà active. */
    public void playEngineLoop() {
        if (engineLoopNode == null) {
            engineLoopNode = loadAudio(SFX_ENGINE_LOOP, AudioData.DataType.Buffer, true);
            if (engineLoopNode != null) {
                audioRoot.attachChild(engineLoopNode);
            }
        }
        if (engineLoopNode != null) {
            engineLoopNode.setVolume(effectiveSfxVolume() * 0.45f);
            engineLoopNode.play();
        }
    }

    /** Arrête la boucle moteur. */
    public void stopEngineLoop() {
        if (engineLoopNode != null) {
            engineLoopNode.stop();
        }
    }

    // --- Musiques et ambiances (T8.2) ---

    /** Lance la musique du menu principal avec fondu enchaîné. */
    public void playMenuMusic() {
        switchMusic(MUSIC_MENU, null);
    }

    /** Lance la musique et l'ambiance d'oiseaux du monde Jardin. */
    public void playGardenMusic() {
        switchMusic(MUSIC_GARDEN, AMB_BIRDS);
    }

    /** Lance la musique et l'ambiance urbaine du monde Petite ville. */
    public void playTownMusic() {
        switchMusic(MUSIC_TOWN, AMB_CITY);
    }

    /**
     * Lance la musique et l'ambiance correspondant au monde donné.
     *
     * @param world monde actif ({@link World#GARDEN} ou {@link World#TOWN})
     */
    public void playWorldMusic(World world) {
        if (world == World.TOWN) {
            playTownMusic();
        } else {
            playGardenMusic();
        }
    }

    private void switchMusic(String musicPath, String ambiencePath) {
        if (musicPath.equals(currentMusicPath) && currentMusic != null) {
            return;
        }
        if (fadingOutMusic != null) {
            fadingOutMusic.stop();
            audioRoot.detachChild(fadingOutMusic);
            fadingOutMusic = null;
        }
        if (currentMusic != null) {
            fadingOutMusic = currentMusic;
            fadeOutLevel = fadeInLevel;
            currentMusic = null;
        }

        currentMusicPath = musicPath;
        currentMusic = loadAudio(musicPath, AudioData.DataType.Stream, true);
        if (currentMusic != null) {
            fadeInLevel = 0f;
            currentMusic.setVolume(0f);
            audioRoot.attachChild(currentMusic);
            currentMusic.play();
        }

        if (currentAmbience != null) {
            currentAmbience.stop();
            audioRoot.detachChild(currentAmbience);
            currentAmbience = null;
        }
        if (ambiencePath != null) {
            currentAmbience = loadAudio(ambiencePath, AudioData.DataType.Stream, true);
            if (currentAmbience != null) {
                currentAmbience.setVolume(effectiveMusicVolume() * AMBIENCE_RATIO);
                audioRoot.attachChild(currentAmbience);
                currentAmbience.play();
            }
        }
    }

    // --- Volumes et mode muet ---

    /**
     * Définit le volume des musiques et ambiances (borné entre 0 et 1).
     *
     * @param volume niveau souhaité
     */
    public void setMusicVolume(float volume) {
        this.musicVolume = clamp01(volume);
        applyMusicVolumes();
    }

    /** @return le volume actuel de la musique */
    public float getMusicVolume() {
        return musicVolume;
    }

    /**
     * Définit le volume des effets sonores (borné entre 0 et 1).
     *
     * @param volume niveau souhaité
     */
    public void setSfxVolume(float volume) {
        this.sfxVolume = clamp01(volume);
        if (engineLoopNode != null) {
            engineLoopNode.setVolume(effectiveSfxVolume() * 0.45f);
        }
    }

    /** @return le volume actuel des effets sonores */
    public float getSfxVolume() {
        return sfxVolume;
    }

    /**
     * Active ou désactive le mode muet global.
     *
     * @param muted {@code true} pour couper tout son
     */
    public void setMuted(boolean muted) {
        this.muted = muted;
        applyMusicVolumes();
        if (engineLoopNode != null) {
            engineLoopNode.setVolume(effectiveSfxVolume() * 0.45f);
        }
    }

    /** @return {@code true} si le son est coupé */
    public boolean isMuted() {
        return muted;
    }

    /** Arrête tous les sons et détache les nœuds audio. */
    public void cleanup() {
        stopEngineLoop();
        if (currentMusic != null) {
            currentMusic.stop();
            currentMusic = null;
        }
        if (fadingOutMusic != null) {
            fadingOutMusic.stop();
            fadingOutMusic = null;
        }
        if (currentAmbience != null) {
            currentAmbience.stop();
            currentAmbience = null;
        }
        sfxCache.clear();
        audioRoot.detachAllChildren();
        audioRoot.removeFromParent();
    }

    private void playSfx(String path, float gain) {
        if (muted || sfxVolume <= 0.001f) {
            return;
        }
        AudioNode node = sfxCache.computeIfAbsent(path, p -> {
            AudioNode loaded = loadAudio(p, AudioData.DataType.Buffer, false);
            if (loaded != null) {
                audioRoot.attachChild(loaded);
            }
            return loaded;
        });
        if (node != null) {
            node.setVolume(effectiveSfxVolume() * gain);
            node.playInstance();
        }
    }

    private AudioNode loadAudio(String path, AudioData.DataType type, boolean loop) {
        try {
            AudioNode node = new AudioNode(assetManager, path, type);
            node.setPositional(false);
            node.setLooping(loop);
            return node;
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Fichier audio manquant ou illisible : " + path, e);
            return null;
        }
    }

    private void applyMusicVolumes() {
        if (currentMusic != null) {
            currentMusic.setVolume(effectiveMusicVolume() * fadeInLevel);
        }
        if (fadingOutMusic != null) {
            fadingOutMusic.setVolume(effectiveMusicVolume() * fadeOutLevel);
        }
        if (currentAmbience != null) {
            currentAmbience.setVolume(effectiveMusicVolume() * AMBIENCE_RATIO);
        }
    }

    private float effectiveMusicVolume() {
        return muted ? 0f : musicVolume;
    }

    private float effectiveSfxVolume() {
        return muted ? 0f : sfxVolume;
    }

    private static float clamp01(float value) {
        if (Float.isNaN(value)) {
            return 0f;
        }
        return Math.max(0f, Math.min(1f, value));
    }
}
