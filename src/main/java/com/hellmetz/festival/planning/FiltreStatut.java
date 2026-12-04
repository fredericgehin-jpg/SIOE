package com.hellmetz.festival.planning;

/**
 * Filtre de l'onglet « Alertes » : alertes ouvertes (par défaut), réglées ou toutes.
 */
public enum FiltreStatut {

    OUVERTES("Ouvertes"),
    REGLEES("Réglées"),
    TOUTES("Toutes");

    private final String libelle;

    FiltreStatut(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() { return libelle; }

    /** Lit la valeur passée dans l'URL ; une valeur absente ou inconnue donne OUVERTES. */
    public static FiltreStatut depuis(String valeur) {
        if (valeur != null) {
            for (FiltreStatut f : values()) {
                if (f.name().equalsIgnoreCase(valeur.trim())) {
                    return f;
                }
            }
        }
        return OUVERTES;
    }

    /** Vrai si une alerte réglée (ou non) passe ce filtre. */
    public boolean accepte(boolean resolue) {
        return switch (this) {
            case OUVERTES -> !resolue;
            case REGLEES -> resolue;
            case TOUTES -> true;
        };
    }
}
