package ma.estk.gridlock3d.control;

import com.jme3.input.KeyInput;

/**
 * Dispositions clavier prises en charge pour la conduite (AZERTY, QWERTY ou détection mixte AUTO).
 * Couche : contrôleur 3D.
 * Concept POO : énumération riche avec attributs et méthodes encapsulant les codes de touches jME.
 */
public enum KeyLayout {

    // POO : enum avec attributs et méthodes — supprime les switch/if dispersés
    AZERTY("AZERTY", new int[]{KeyInput.KEY_Z}, new int[]{KeyInput.KEY_Q},
            new int[]{KeyInput.KEY_S}, new int[]{KeyInput.KEY_D}),
    QWERTY("QWERTY", new int[]{KeyInput.KEY_W}, new int[]{KeyInput.KEY_A},
            new int[]{KeyInput.KEY_S}, new int[]{KeyInput.KEY_D}),
    AUTO("AUTO", new int[]{KeyInput.KEY_Z, KeyInput.KEY_W}, new int[]{KeyInput.KEY_Q, KeyInput.KEY_A},
            new int[]{KeyInput.KEY_S}, new int[]{KeyInput.KEY_D});

    private final String label;
    private final int[] upKeys;
    private final int[] leftKeys;
    private final int[] downKeys;
    private final int[] rightKeys;

    KeyLayout(String label, int[] upKeys, int[] leftKeys, int[] downKeys, int[] rightKeys) {
        this.label = label;
        this.upKeys = upKeys;
        this.leftKeys = leftKeys;
        this.downKeys = downKeys;
        this.rightKeys = rightKeys;
    }

    /** @return libellé lisible de la disposition */
    public String getLabel() {
        return label;
    }

    /** @return codes jME des touches « haut écran » */
    public int[] getUpKeys() {
        return upKeys.clone();
    }

    /** @return codes jME des touches « gauche écran » */
    public int[] getLeftKeys() {
        return leftKeys.clone();
    }

    /** @return codes jME des touches « bas écran » */
    public int[] getDownKeys() {
        return downKeys.clone();
    }

    /** @return codes jME des touches « droite écran » */
    public int[] getRightKeys() {
        return rightKeys.clone();
    }
}
