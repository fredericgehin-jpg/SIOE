package com.hellmetz.festival.model;

/**
 * Catégorie d'une alerte : sert aussi de filtre dans l'onglet « Alertes » du planning.
 */
public enum TypeAlerte {

    LOGISTIQUE("Logistique", "bi-truck"),
    HORAIRES("Horaires", "bi-clock"),
    ALIMENTAIRE("Alimentaire", "bi-cup-hot"),
    COSMETIQUE("Cosmétique", "bi-brush"),
    BILLETTERIE("Billetterie", "bi-ticket-perforated"),
    PROPRETE("Propreté", "bi-trash3"),
    PERSONNEL("Personnel", "bi-people");

    private final String libelle;
    private final String icone;

    TypeAlerte(String libelle, String icone) {
        this.libelle = libelle;
        this.icone = icone;
    }

    public String getLibelle() { return libelle; }

    /** Icône Bootstrap Icons. */
    public String getIcone() { return icone; }
}
