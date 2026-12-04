package com.hellmetz.festival.planning;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Formats d'affichage communs à la page Planning (heures « 19h00 », durées « 1h30 »…).
 * Classe utilitaire : uniquement des méthodes statiques, on ne l'instancie pas.
 */
public final class FormatPlanning {

    private static final DateTimeFormatter FMT_HEURE = DateTimeFormatter.ofPattern("HH'h'mm");
    private static final DateTimeFormatter FMT_DATE =
            DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH);
    private static final DateTimeFormatter FMT_DATE_COURTE =
            DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH);

    private FormatPlanning() {}

    /** 19:00 → « 19h00 ». */
    public static String heure(LocalDateTime instant) {
        return instant != null ? instant.format(FMT_HEURE) : "";
    }

    /** « 19h00 – 20h30 ». */
    public static String horaires(LocalDateTime debut, LocalDateTime fin) {
        return heure(debut) + " – " + heure(fin);
    }

    /** 45 → « 45 min » ; 60 → « 1h » ; 90 → « 1h30 ». */
    public static String duree(long minutes) {
        if (minutes < 60) {
            return Math.max(0, minutes) + " min";
        }
        long heures = minutes / 60;
        long reste = minutes % 60;
        return reste == 0 ? heures + "h" : heures + "h" + String.format("%02d", reste);
    }

    /** « Vendredi 3 juillet 2026 » (majuscule ajoutée). */
    public static String date(LocalDate jour) {
        String texte = jour.format(FMT_DATE);
        return Character.toUpperCase(texte.charAt(0)) + texte.substring(1);
    }

    /** « ven. 3 juil. » */
    public static String dateCourte(LocalDate jour) {
        return jour.format(FMT_DATE_COURTE);
    }
}
