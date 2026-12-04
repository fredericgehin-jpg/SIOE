package com.hellmetz.festival.planning;

/**
 * Nature d'un bloc affiché sur la timeline.
 *  - CONCERT    : la prestation d'un groupe ;
 *  - BALANCE    : la balance (réglages son) d'un concert ;
 *  - CHANGEMENT : le temps de changement de plateau entre deux concerts d'une même scène
 *                 (calculé à partir des horaires, il n'est pas stocké en base).
 */
public enum TypeBloc {

    CONCERT("Concert"),
    BALANCE("Balance"),
    CHANGEMENT("Changement de plateau");

    private final String libelle;

    TypeBloc(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() { return libelle; }
}
