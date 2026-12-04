package com.hellmetz.festival.planning;

import java.time.LocalDateTime;

/**
 * Situation d'un événement du planning par rapport à l'heure actuelle.
 * Le libellé est affiché à l'écran, la classe CSS sert à colorer le bloc.
 */
public enum StatutPlanning {

    TERMINE("Terminé", "termine"),
    EN_COURS("En cours", "en-cours"),
    A_VENIR("À venir", "a-venir");

    private final String libelle;
    private final String classeCss;

    StatutPlanning(String libelle, String classeCss) {
        this.libelle = libelle;
        this.classeCss = classeCss;
    }

    public String getLibelle() { return libelle; }

    public String getClasseCss() { return classeCss; }

    /**
     * Calcule le statut d'un événement [debut ; fin[ à un instant donné :
     * terminé si la fin est passée, en cours si le début est passé, sinon à venir.
     */
    public static StatutPlanning calculer(LocalDateTime debut, LocalDateTime fin, LocalDateTime maintenant) {
        if (!maintenant.isBefore(fin)) {
            return TERMINE;
        }
        if (!maintenant.isBefore(debut)) {
            return EN_COURS;
        }
        return A_VENIR;
    }
}
