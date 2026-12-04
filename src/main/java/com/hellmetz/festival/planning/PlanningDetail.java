package com.hellmetz.festival.planning;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Contenu de la popup affichée au clic sur un concert du planning.
 * Regroupe les informations déjà présentes dans le back-office (concert, groupe,
 * membres, scène) et quelques informations calculées (prochaine étape, notes).
 */
public record PlanningDetail(
        PlanningBloc concert,             // horaires, statut, scène, nom, logo

        // --- Concert ---
        String date,                      // « Vendredi 3 juillet 2026 »
        int decibelsMax,
        long minutesRestantes,            // si le concert est en cours
        int progressionPct,               // part déjà jouée du concert (0 à 100)

        // --- Balance ---
        LocalDateTime balanceDebut,       // null si aucune balance
        LocalDateTime balanceFin,
        String balanceDate,               // renseignée si la balance n'a pas lieu le jour du concert
        Long minutesBalanceAvantConcert,  // temps entre la fin de la balance et le concert

        // --- Groupe ---
        String description,
        String origine,                   // « Paris, France »
        Integer anneeCreation,
        List<String> styles,
        List<String> membres,             // « Prénom Nom (nom de scène) »
        String siteWeb,
        String email,
        String telephone,
        String ficheTechnique,

        // --- Scène ---
        String typeScene,
        Integer capacite,
        Integer superficie,
        String planTechnique,             // nom du fichier PDF (servi par /scenes/uploads/…)

        // --- Enchaînement sur la scène ---
        PlanningBloc suivant,             // prochaine prestation sur la même scène (null si aucune)
        Long minutesAvantSuivant,         // négatif si les deux concerts se chevauchent

        // --- Informations calculées ---
        List<String> notes,               // points d'attention (le premier est mis en avant)
        List<PlanningHistorique> historique
) {

    public boolean hasBalance() { return balanceDebut != null && balanceFin != null; }

    public String balanceHoraires() { return hasBalance() ? FormatPlanning.horaires(balanceDebut, balanceFin) : ""; }

    public String balanceDuree() {
        return hasBalance()
                ? FormatPlanning.duree(java.time.Duration.between(balanceDebut, balanceFin).toMinutes())
                : "";
    }

    /** « se termine 15 min avant le début » (ou chevauchement si la balance déborde sur le concert). */
    public String balanceAvantConcertLibelle() {
        if (minutesBalanceAvantConcert == null) return "";
        if (minutesBalanceAvantConcert < 0) return "chevauche le début du concert";
        if (minutesBalanceAvantConcert == 0) return "se termine au début du concert";
        return "se termine " + FormatPlanning.duree(minutesBalanceAvantConcert) + " avant le début";
    }

    public String tempsRestantLibelle() { return FormatPlanning.duree(minutesRestantes); }

    /** Le point le plus important, affiché dans l'encadré « À noter ». */
    public String notePrincipale() { return notes.isEmpty() ? null : notes.get(0); }
}
