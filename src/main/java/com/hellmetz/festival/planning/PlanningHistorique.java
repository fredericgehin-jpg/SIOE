package com.hellmetz.festival.planning;

/**
 * Une ligne de l'onglet « Historique » de la popup :
 * un concert du même groupe (y compris celui affiché, signalé par courant = true).
 */
public record PlanningHistorique(
        String date,          // « ven. 3 juil. »
        String scene,
        String horaires,      // « 19h00 – 20h30 »
        String statut,        // « Terminé », « À venir », « Annulé »…
        boolean courant
) {}
