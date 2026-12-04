package com.hellmetz.festival.planning;

/**
 * Repère de l'axe du temps (« 18h00 », « 18h30 »…), positionné en % de la plage affichée.
 * heurePleine = true pour 18h00, false pour 18h30 (trait plus discret).
 */
public record PlanningGraduation(
        String libelle,
        double positionPct,
        boolean heurePleine
) {}
