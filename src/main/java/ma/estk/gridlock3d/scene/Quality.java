package ma.estk.gridlock3d.scene;

/**
 * Niveaux de qualité graphique contrôlant la densité des décors et l'activation des effets.
 * Couche : scène 3D (aucune règle de jeu).
 * Concept POO : énumération avec attributs et méthodes ({@code getDensityMultiplier()}).
 */
public enum Quality {

    // POO : enum avec attributs et méthodes — facteur de densité appliqué par DecorScatter
    LOW("BAS", 0.4f),
    MEDIUM("MOYEN", 0.7f),
    HIGH("HAUT", 1.0f);

    private final String label;
    private final float densityMultiplier;

    Quality(String label, float densityMultiplier) {
        this.label = label;
        this.densityMultiplier = densityMultiplier;
    }

    /** @return libellé français du préréglage qualité */
    public String getLabel() {
        return label;
    }

    /** @return multiplicateur de densité [0.4 .. 1.0] pour les anneaux de décor */
    public float getDensityMultiplier() {
        return densityMultiplier;
    }
}
