package com.hellmetz.festival.planning;

import com.hellmetz.festival.model.TypeAlerte;

import java.util.List;
import java.util.Map;

/**
 * Contenu de l'onglet « Alertes » de la page Planning.
 */
public record PlanningAlertes(
        List<AlerteVue> alertes,            // alertes filtrées et triées
        TypeAlerte typeFiltre,              // null = toutes les catégories
        FiltreStatut statutFiltre,
        long nbOuvertes,                    // compteur affiché sur l'onglet
        long nbTotal,                       // alertes du statut choisi, toutes catégories
        Map<TypeAlerte, Long> nbParType     // alertes du statut choisi, par catégorie
) {

    /** Nombre d'alertes d'une catégorie pour le statut choisi (affiché sur le filtre). */
    public long nombre(TypeAlerte type) {
        return nbParType.getOrDefault(type, 0L);
    }

    public boolean isVide() { return alertes.isEmpty(); }
}
