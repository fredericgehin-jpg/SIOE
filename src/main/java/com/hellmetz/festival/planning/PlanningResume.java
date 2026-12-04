package com.hellmetz.festival.planning;

import java.time.LocalDateTime;

/**
 * Chiffres clés de la journée (« le concert ») : cartes du haut de page
 * et carte « Résumé du concert ».
 */
public record PlanningResume(
        int nbScenes,               // scènes ayant au moins un événement ce jour-là
        int nbGroupes,              // groupes différents qui jouent ce jour-là
        int nbBalances,
        LocalDateTime debut,        // début de la première prestation (null si aucune)
        LocalDateTime fin,          // fin de la dernière prestation
        StatutPlanning etat,        // journée à venir / en cours / terminée (null si aucune prestation)
        long minutesTotales,
        long minutesEcoulees,
        long minutesRestantes,
        int progressionPct,         // 0 à 100
        int groupesJoues,           // prestations terminées
        int groupesTotal,
        int artistesJoues,          // membres des groupes qui ont déjà joué
        int artistesTotal,
        PlanningBloc dernierTermine // dernière prestation terminée (null si aucune)
) {

    public boolean hasPrestations() { return debut != null; }

    /** « 14h00 – 02h00 » */
    public String horaires() { return hasPrestations() ? FormatPlanning.horaires(debut, fin) : "—"; }

    public String finLibelle() { return hasPrestations() ? FormatPlanning.heure(fin) : "—"; }

    public String tempsEcouleLibelle() { return FormatPlanning.duree(minutesEcoulees); }

    /** Carte « Temps restant » : son libellé et sa valeur dépendent de l'état de la journée. */
    public String tempsRestantTitre() {
        if (etat == StatutPlanning.A_VENIR) return "Durée prévue";
        return "Temps restant";
    }

    public String tempsRestantLibelle() {
        if (!hasPrestations()) return "—";
        if (etat == StatutPlanning.A_VENIR) return FormatPlanning.duree(minutesTotales);
        if (etat == StatutPlanning.TERMINE) return "0 min";
        return FormatPlanning.duree(minutesRestantes);
    }
}

