package com.hellmetz.festival.service;

import com.hellmetz.festival.model.Utilisateur;
import com.hellmetz.festival.parametre.CodesParametres;
import com.hellmetz.festival.repository.UtilisateurRepository;
import org.springframework.stereotype.Service;

import java.security.Principal;

/**
 * Ticket #8 : nombre d'éléments affichés par page dans les listes.
 * Ordre de priorité :
 *  1. le choix de l'utilisateur connecté (Paramètres > Éléments par page) ;
 *  2. sinon le paramètre commun "affichage.elements_par_page" ;
 *  3. sinon 10.
 */
@Service
public class PaginationService {

    private final UtilisateurRepository utilisateurRepository;
    private final ParametreService parametreService;

    public PaginationService(UtilisateurRepository utilisateurRepository, ParametreService parametreService) {
        this.utilisateurRepository = utilisateurRepository;
        this.parametreService = parametreService;
    }

    public String tailleParDefaut(Principal principal) {
        // 1. Choix de l'utilisateur connecté
        if (principal != null) {
            Utilisateur utilisateur = utilisateurRepository.findByIdentifiant(principal.getName()).orElse(null);
            if (utilisateur != null && utilisateur.getElementsParPage() != null && utilisateur.getElementsParPage() > 0) {
                return String.valueOf(utilisateur.getElementsParPage());
            }
        }

        // 2. Paramètre commun
        int taille = parametreService.getInt(CodesParametres.AFFICHAGE_ELEMENTS_PAR_PAGE, 10);
        if (taille > 0) {
            return String.valueOf(taille);
        }

        // 3. Valeur par défaut
        return "10";
    }
}
