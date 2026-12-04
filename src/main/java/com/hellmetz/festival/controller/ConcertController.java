package com.hellmetz.festival.controller;

import com.hellmetz.festival.model.Concert;
import com.hellmetz.festival.model.Edition;
import com.hellmetz.festival.model.Groupe;
import com.hellmetz.festival.parametre.CodesParametres;
import com.hellmetz.festival.service.ConcertService;
import com.hellmetz.festival.service.ConcertService.FenetreFestival;
import com.hellmetz.festival.service.EditionService;
import com.hellmetz.festival.service.GroupeService;
import com.hellmetz.festival.service.PaginationService;
import com.hellmetz.festival.service.ParametreService;
import com.hellmetz.festival.service.SceneService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

@Controller
@RequestMapping("/concerts")
public class ConcertController {

    @Autowired
    private ConcertService concertService;
    @Autowired
    private SceneService sceneService;
    @Autowired
    private EditionService editionService;
    @Autowired
    private GroupeService groupeService;
    @Autowired
    private ParametreService parametreService;
    @Autowired
    private PaginationService paginationService; // Ticket #8 : éléments par page

    @GetMapping("/liste")
    public String listConcerts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(required = false) String taille,
            Model model,
            Principal principal) {

        // Ticket #8 : si aucune taille n'est choisie, on prend celle des paramètres
        if (taille == null) {
            taille = paginationService.tailleParDefaut(principal);
        }

        boolean tout = "tout".equalsIgnoreCase(taille);
        Page<Concert> pageConcerts = tout
                ? concertService.findTout()
                : concertService.findPage(page, parseTaille(taille));

        model.addAttribute("concerts", pageConcerts.getContent());
        model.addAttribute("page", pageConcerts);
        model.addAttribute("taille", taille);
        model.addAttribute("pageTitle", "Concerts");
        model.addAttribute("activeMenu", "concerts");
        return "concert/list";
    }

    private int parseTaille(String taille) {
        try {
            int t = Integer.parseInt(taille);
            return t > 0 ? t : 10;
        } catch (NumberFormatException e) {
            return 10;
        }
    }

    @GetMapping("/ajouter")
    public String edit(@RequestParam(required = false) Long id, Model model) {

        Concert concert;
        if (id != null) {
            concert = concertService.findById(id);
        } else {
            concert = new Concert();
            // Édition active présélectionnée, puis début pré-rempli à 18h00 le 1er jour du festival
            editionService.findAll().stream()
                    .filter(Edition::isActif)
                    .findFirst()
                    .ifPresent(concert::setEdition);

            concertService.getFenetre(concert.getEdition()).ifPresent(f ->
                    concert.setDateHeureDebut(
                            f.debut().toLocalDate().atTime(ConcertService.HEURE_DEBUT_PAR_DEFAUT)));
        }

        preparerFormulaire(concert, new LinkedHashMap<>(), model);
        return "concert/edit";
    }

    @PostMapping("/edit")
    public String save(@ModelAttribute Concert concert,
                       BindingResult binding,
                       @RequestParam(value = "groupeId", required = false) Long groupeId,
                       Model model,
                       RedirectAttributes flash) { // Ticket #14 : pour le message flash

        // 1. Validation (avant toute écriture)
        Map<String, String> erreurs = new LinkedHashMap<>();
        binding.getFieldErrors().forEach(e -> erreurs.putIfAbsent(e.getField(),
                e.getField().startsWith("dateHeure")
                        ? "Format de date invalide pour le champ « " + e.getField() + " »."
                        : "Valeur invalide pour le champ « " + e.getField() + " »."));
        concertService.validerScene(concert).forEach(erreurs::putIfAbsent);
        concertService.validerDates(concert).forEach(erreurs::putIfAbsent);
        concertService.validerChevauchement(concert).forEach(erreurs::putIfAbsent);

        if (!erreurs.isEmpty()) {
            // On conserve le groupe coché pour ré-afficher le formulaire tel quel
            if (groupeId != null) {
                concert.setGroupe(groupeService.findById(groupeId));
            }
            preparerFormulaire(concert, erreurs, model);
            return "concert/edit";
        }

        // 2. Enregistrement
        // Ticket #14 : le statut est maintenant calculé dans ConcertService
        Groupe groupe = null;
        if (groupeId != null) {
            groupe = groupeService.findById(groupeId);
        }
        concertService.enregistrer(concert, groupe);

        flash.addFlashAttribute("message", "Concert enregistré."); // Ticket #14 : message flash
        return "redirect:/concerts/liste";
    }

    @GetMapping("/delete/{id}")
    public String delete(@PathVariable Long id, RedirectAttributes flash) {
        concertService.deleteById(id);
        flash.addFlashAttribute("message", "Concert supprimé."); // Ticket #14 : message flash
        return "redirect:/concerts/liste";
    }

    /** Alimente le modèle du formulaire (GET initial et ré-affichage après erreur). */
    private void preparerFormulaire(Concert concert, Map<String, String> erreurs, Model model) {

        // Mise en page « deux colonnes » : tous les groupes sans concert sont chargés
        // dans une liste à défilement, pour que la recherche porte sur tous les groupes
        // (avec la pagination par 10, elle ne filtrait que la page affichée).
        model.addAttribute("groupesSansConcert", groupeService.findGroupesSansConcert());

        model.addAttribute("concert", concert);
        model.addAttribute("pageTitle", concert.getId() != null
                ? "Modifier le concert - HellMetz"
                : "Nouveau concert - HellMetz");
        model.addAttribute("scenes", sceneService.findAll());
        model.addAttribute("editions", editionService.findAll());
        model.addAttribute("erreurs", erreurs);

        // Bornes des datetime-local : édition du concert, sinon paramètres
        Optional<FenetreFestival> fenetre = concertService.getFenetre(concert.getEdition());
        model.addAttribute("dateMin", fenetre.map(FenetreFestival::debutHtml).orElse(null));
        model.addAttribute("dateMax", fenetre.map(FenetreFestival::finHtml).orElse(null));

        // Bornes « paramètres » : utilisées par le JS quand aucune édition n'est sélectionnée
        Optional<FenetreFestival> parDefaut = concertService.getFenetre(null);
        model.addAttribute("defautMin", parDefaut.map(FenetreFestival::debutHtml).orElse(""));
        model.addAttribute("defautMax", parDefaut.map(FenetreFestival::finHtml).orElse(""));

        model.addAttribute("tempsBalance",
                parametreService.getInt(CodesParametres.PROGRAMMATION_TEMPS_BALANCE, 45));
        model.addAttribute("tempsEntreConcerts",
                parametreService.getInt(CodesParametres.PROGRAMMATION_TEMPS_ENTRE_CONCERTS, 30));
    }
}