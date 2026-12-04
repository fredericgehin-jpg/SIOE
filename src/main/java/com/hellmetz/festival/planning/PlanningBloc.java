package com.hellmetz.festival.planning;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Un bloc de la timeline (concert, balance ou changement de plateau), prêt à être affiché.
 *
 * On ne transmet pas l'entité Concert au template : ce record ne contient que
 * ce dont la vue a besoin, déjà calculé (position et largeur en % de la plage affichée).
 */
public record PlanningBloc(
        TypeBloc type,
        Long concertId,             // concert concerné (pour un changement : le concert qui vient de finir)
        Long groupeId,              // null si aucun groupe n'est attribué
        String titre,               // nom du groupe, « Concert annulé », « Changement de plateau »…
        String nomScene,
        LocalDateTime debut,        // horaires réels (non tronqués par la plage affichée)
        LocalDateTime fin,
        StatutPlanning statut,      // terminé / en cours / à venir (par rapport à l'heure actuelle)
        String statutConcert,       // statut enregistré en base : Programmé, Annulé, Non programmé
        String logoUrl,             // chemin du logo du groupe (avatar par défaut si aucun)
        int couleur,                // n° de couleur (0 à 5) : un même groupe garde toujours la même
        double positionPct,         // décalage depuis la gauche de la timeline, en %
        double largeurPct           // largeur du bloc, en %
) {

    public static final String STATUT_ANNULE = "Annulé";

    public String heureDebut() { return FormatPlanning.heure(debut); }

    public String heureFin() { return FormatPlanning.heure(fin); }

    /** « 19h00 – 20h30 » */
    public String horaires() { return FormatPlanning.horaires(debut, fin); }

    public long dureeMinutes() { return Duration.between(debut, fin).toMinutes(); }

    /** « 45 min », « 1h », « 1h30 » */
    public String dureeLibelle() { return FormatPlanning.duree(dureeMinutes()); }

    public boolean isConcert() { return type == TypeBloc.CONCERT; }

    public boolean isBalance() { return type == TypeBloc.BALANCE; }

    public boolean isChangement() { return type == TypeBloc.CHANGEMENT; }

    public boolean isAnnule() { return STATUT_ANNULE.equals(statutConcert); }

    public boolean isAttribue() { return groupeId != null; }

    /** Vraie prestation : un concert maintenu, avec un groupe. */
    public boolean isPrestation() { return isConcert() && isAttribue() && !isAnnule(); }

    /** Onglet de la popup à ouvrir quand on clique sur ce bloc. */
    public String onglet() {
        if (isBalance()) return "balance";
        if (isChangement()) return "notes";
        return "details";
    }

    /** Icône Bootstrap Icons affichée dans le bloc (null : on affiche le logo du groupe). */
    public String icone() {
        if (isBalance()) return "bi-soundwave";
        if (isChangement()) return "bi-wrench-adjustable";
        if (isAnnule() || !isAttribue()) return "bi-slash-circle";
        return null;
    }

    /** Classes CSS du bloc, calculées ici pour garder le template lisible. */
    public String classesCss() {
        StringBuilder css = new StringBuilder("pl-bloc--").append(statut.getClasseCss());
        if (isChangement()) {
            css.append(" pl-bloc--changement");
        } else if (isAnnule() || !isAttribue()) {
            css.append(" pl-bloc--annule");
        } else {
            css.append(" pl-couleur-").append(couleur);
            if (isBalance()) {
                css.append(" pl-bloc--balance");
            }
        }
        return css.toString();
    }
}
