package com.hellmetz.festival.model;

/**
 * Niveau de gravité d'une alerte.
 * L'ordre de déclaration compte : du moins grave au plus grave (utilisé pour le tri).
 */
public enum GraviteAlerte {

    LEGER("Léger", "leger"),        // jaune
    MOYEN("Moyen", "moyen"),        // orange
    GRAVE("Grave", "grave"),        // rouge
    CRITIQUE("Critique", "critique"); // bordeaux

    private final String libelle;
    private final String classeCss;

    GraviteAlerte(String libelle, String classeCss) {
        this.libelle = libelle;
        this.classeCss = classeCss;
    }

    public String getLibelle() { return libelle; }

    /** Suffixe de la classe CSS (pl-gravite--leger, pl-gravite--critique…). */
    public String getClasseCss() { return classeCss; }
}
