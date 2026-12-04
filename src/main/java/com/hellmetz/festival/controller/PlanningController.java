package com.hellmetz.festival.controller;

import com.hellmetz.festival.model.TypeAlerte;
import com.hellmetz.festival.planning.FiltreStatut;
import com.hellmetz.festival.planning.LiensAlertes;
import com.hellmetz.festival.security.UtilisateurDetails;
import com.hellmetz.festival.service.AlerteService;
import com.hellmetz.festival.service.PlanningService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Rubrique « Planning » : timeline (diagramme de Gantt) des concerts et balances
 * d'une journée de festival, et onglet « Alertes ».
 *
 * Accessible à tout utilisateur connecté, comme le tableau de bord
 * (règle anyRequest().authenticated() de SecurityConfig).
 */
@Controller
public class PlanningController {

    private static final String ONGLET_ALERTES = "alertes";

    private final PlanningService planningService;
    private final AlerteService alerteService;

    public PlanningController(PlanningService planningService, AlerteService alerteService) {
        this.planningService = planningService;
        this.alerteService = alerteService;
    }

    /**
     * GET /planning                              : journée en cours (ou 1er jour du festival)
     * GET /planning?jour=2026-07-03              : journée demandée
     * GET /planning?onglet=alertes&type=PROPRETE&statut=REGLEES : onglet Alertes filtré
     */
    @GetMapping("/planning")
    public String planning(@RequestParam(required = false) String jour,
                           @RequestParam(required = false) String onglet,
                           @RequestParam(required = false) String type,
                           @RequestParam(required = false) String statut,
                           @AuthenticationPrincipal UtilisateurDetails utilisateur,
                           Model model) {
        model.addAttribute("vue", planningService.construire(lireDate(jour)));
        model.addAttribute("alertes", alerteService.lister(lireType(type), FiltreStatut.depuis(statut), utilisateur));
        model.addAttribute("onglet", ONGLET_ALERTES.equals(onglet) ? ONGLET_ALERTES : "planning");
        model.addAttribute("liens", new LiensAlertes(lireDate(jour))); // liens des filtres (gardent le jour)
        model.addAttribute("types", TypeAlerte.values());
        model.addAttribute("statuts", FiltreStatut.values());
        model.addAttribute("pageTitle", "Planning");
        model.addAttribute("activeMenu", "planning");
        return "planning/index";
    }

    /**
     * Lit la date passée dans l'URL (format AAAA-MM-JJ).
     * Une date absente ou mal écrite affiche la journée par défaut au lieu d'une page d'erreur.
     */
    private static LocalDate lireDate(String jour) {
        if (jour == null || jour.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(jour.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** Lit la catégorie passée dans l'URL ; absente ou inconnue = toutes les catégories (null). */
    static TypeAlerte lireType(String type) {
        if (type == null || type.isBlank()) {
            return null;
        }
        try {
            return TypeAlerte.valueOf(type.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
