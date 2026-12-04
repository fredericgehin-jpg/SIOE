package com.hellmetz.festival.planning;

import java.util.List;

/**
 * Une ligne de la timeline : une scène et ses blocs.
 *
 * Les blocs sont répartis en « pistes » : deux blocs qui se chevauchent sur la même
 * scène (une balance pendant un concert, une erreur de saisie…) sont placés sur deux
 * pistes différentes pour ne jamais se superposer à l'écran.
 */
public record PlanningScene(
        Long id,                         // null pour la ligne « Sans scène »
        String nom,
        String type,                     // « Plein air », « Chapiteau »… (peut être null)
        String icone,                    // icône Bootstrap Icons
        List<List<PlanningBloc>> pistes
) {
    public boolean isVide() { return pistes.isEmpty(); }
}
