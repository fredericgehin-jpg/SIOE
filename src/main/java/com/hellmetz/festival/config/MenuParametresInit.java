package com.hellmetz.festival.config;

import com.hellmetz.festival.model.Parametre;
import com.hellmetz.festival.service.ParametreService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * Au démarrage de l'application, crée les paramètres du menu (nom + emoji de chaque entrée)
 * s'ils n'existent pas encore en base. Ils sont ensuite modifiables dans Paramètres > Menu.
 * Un paramètre qui existe déjà n'est jamais modifié.
 */
@Component
public class MenuParametresInit implements CommandLineRunner {

    // { code, libellé affiché dans Paramètres, valeur par défaut }
    private static final String[][] PARAMETRES_MENU = {
            {"menu.dashboard.nom",      "Tableau de bord : nom",     "Tableau de bord"},
            {"menu.dashboard.emoji",    "Tableau de bord : emoji",   "🏠"},
            {"menu.planning.nom",       "Planning : nom",            "Planning"},
            {"menu.planning.emoji",     "Planning : emoji",          "📅"},
            {"menu.scenes.nom",         "Scènes : nom",              "Scènes"},
            {"menu.scenes.emoji",       "Scènes : emoji",            "🪩"},
            {"menu.artistes.nom",       "Artistes : nom",            "Artistes"},
            {"menu.artistes.emoji",     "Artistes : emoji",          "🧑‍🎤"},
            {"menu.groupes.nom",        "Groupes : nom",             "Groupes"},
            {"menu.groupes.emoji",      "Groupes : emoji",           "🎸"},
            {"menu.concerts.nom",       "Concerts : nom",            "Concerts"},
            {"menu.concerts.emoji",     "Concerts : emoji",          "🎵"},
            {"menu.parametres.nom",     "Paramètres : nom",          "Paramètres"},
            {"menu.parametres.emoji",   "Paramètres : emoji",        "⚙️"},
            {"menu.utilisateurs.nom",   "Utilisateurs : nom",        "Utilisateurs"},
            {"menu.utilisateurs.emoji", "Utilisateurs : emoji",      "👥"},
            {"menu.logistique.nom",     "Logistique : nom",          "Logistique & Matériel"},
            {"menu.logistique.emoji",   "Logistique : emoji",        "📦"},
            {"menu.rh.nom",             "RH : nom",                  "RH & Bénévoles"},
            {"menu.rh.emoji",           "RH : emoji",                "🧑‍🤝‍🧑"},
            {"menu.poi.nom",            "Points d'intérêt : nom",    "Points d'intérêt"},
            {"menu.poi.emoji",          "Points d'intérêt : emoji",  "📍"}
    };

    private final ParametreService parametreService;

    public MenuParametresInit(ParametreService parametreService) {
        this.parametreService = parametreService;
    }

    @Override
    public void run(String... args) {
        for (String[] ligne : PARAMETRES_MENU) {
            // On ne crée le paramètre que s'il n'existe pas déjà
            if (parametreService.findByCode(ligne[0]) == null) {
                Parametre parametre = new Parametre();
                parametre.setCodeParametre(ligne[0]);
                parametre.setLibelleParametre(ligne[1]);
                parametre.setValeurParametre(ligne[2]);
                parametreService.save(parametre);
            }
        }
    }
}
