package com.hellmetz.festival.planning;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Tout ce dont la page « Planning » a besoin pour une journée de festival.
 * Construit par PlanningService, lu par le template Thymeleaf.
 */
public record PlanningVue(
        String nomEdition,                    // null si aucune édition active
        LocalDate jour,                       // journée affichée (de 06:00 à 06:00 le lendemain)
        List<LocalDate> joursFestival,        // jours de l'édition, pour la navigation
        LocalDateTime maintenant,
        boolean jourEnCours,                  // true si la journée affichée est celle en cours
        List<PlanningGraduation> graduations, // axe du temps
        int nbHeures,                         // nombre d'heures affichées (largeur de la timeline)
        List<PlanningScene> scenes,
        Double positionMaintenantPct,         // null si l'heure actuelle est hors de la plage
        PlanningResume resume,
        List<PlanningBloc> enCours,           // prestations en cours
        PlanningBloc prochain,                // prochaine prestation à commencer (null si aucune)
        List<PlanningBloc> evenements,        // tous les blocs dans l'ordre chronologique (vue liste)
        List<PlanningDetail> details          // contenu des popups, un par concert affiché
) {

    /** « Vendredi 3 juillet 2026 » */
    public String jourLibelle() { return FormatPlanning.date(jour); }

    /** « ven. 3 juil. » (boutons de navigation entre les jours). */
    public String jourCourt(LocalDate date) { return FormatPlanning.dateCourte(date); }

    /** Heure de génération de la page, par exemple « 19h15 ». */
    public String heureMaintenant() { return FormatPlanning.heure(maintenant); }

    /** Vrai si aucune scène n'a d'événement ce jour-là. */
    public boolean isVide() { return scenes.stream().allMatch(PlanningScene::isVide); }

    /** Prestation en cours mise en avant dans la carte « Détails de l'événement en cours ». */
    public PlanningBloc enCoursPrincipal() { return enCours.isEmpty() ? null : enCours.get(0); }

    /** Détail (popup) d'un concert, pour les cartes du bas de page. */
    public PlanningDetail detail(Long concertId) {
        return details.stream()
                .filter(d -> d.concert().concertId().equals(concertId))
                .findFirst()
                .orElse(null);
    }

    /** « dans 30 min » pour la carte « Prochain événement » (vide si la journée n'est pas en cours). */
    public String delaiProchain() {
        if (prochain == null || !jourEnCours) return "";
        long minutes = java.time.Duration.between(maintenant, prochain.debut()).toMinutes();
        return "dans " + FormatPlanning.duree(Math.max(0, minutes));
    }

    /** Libellé de l'en-tête : « Concert actif » pendant le direct, sinon « Planning ». */
    public String etiquette() {
        return jourEnCours && resume.etat() == StatutPlanning.EN_COURS ? "Concert actif" : "Planning";
    }
}
