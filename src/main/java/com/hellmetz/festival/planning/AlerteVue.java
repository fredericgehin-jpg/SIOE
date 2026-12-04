package com.hellmetz.festival.planning;

import com.hellmetz.festival.model.Alerte;
import com.hellmetz.festival.model.Utilisateur;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Une alerte prête à être affichée, avec les droits de l'utilisateur connecté sur elle.
 * Les droits sont calculés côté Java (AlerteService) : le template se contente
 * d'afficher ou non les boutons.
 */
public record AlerteVue(
        Alerte alerte,
        boolean peutModifier,   // modifier et supprimer : admin ou auteur
        boolean peutValider     // valider et rouvrir : admin, organisateur ou auteur
) {

    private static final DateTimeFormatter FMT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH'h'mm");
    private static final DateTimeFormatter FMT_DATE_COURTE = DateTimeFormatter.ofPattern("dd/MM 'à' HH'h'mm");

    /** Identifiant de connexion de l'auteur (« Compte supprimé » si le compte n'existe plus). */
    public String auteur() { return identifiant(alerte.getAuteur()); }

    /** Identifiant de la personne qui a réglé l'alerte. */
    public String resoluePar() { return identifiant(alerte.getResoluePar()); }

    /** « 30/11/2026 à 20h35 » */
    public String dateCreation() { return formater(alerte.getDateCreation(), FMT_DATE); }

    /** « 30/11 à 20h35 » (liste des alertes) */
    public String dateCreationCourte() { return formater(alerte.getDateCreation(), FMT_DATE_COURTE); }

    public String dateModification() { return formater(alerte.getDateModification(), FMT_DATE); }

    public String dateResolution() { return formater(alerte.getDateResolution(), FMT_DATE); }

    private static String identifiant(Utilisateur u) {
        return u != null && u.getIdentifiant() != null ? u.getIdentifiant() : "Compte supprimé";
    }

    private static String formater(LocalDateTime date, DateTimeFormatter format) {
        return date != null ? date.format(format) : null;
    }
}
