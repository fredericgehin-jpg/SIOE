package com.hellmetz.festival.controller;

import com.hellmetz.festival.model.Alerte;
import com.hellmetz.festival.model.GraviteAlerte;
import com.hellmetz.festival.model.TypeAlerte;
import com.hellmetz.festival.planning.AlerteForm;
import com.hellmetz.festival.planning.FiltreStatut;
import com.hellmetz.festival.security.UtilisateurDetails;
import com.hellmetz.festival.service.AlerteService;
import jakarta.validation.Valid;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Pages des alertes de la rubrique Planning :
 *  GET  /planning/alertes/nouvelle        formulaire de création
 *  POST /planning/alertes                 création
 *  GET  /planning/alertes/{id}            détail
 *  GET  /planning/alertes/{id}/modifier   formulaire de modification
 *  POST /planning/alertes/{id}/modifier   modification
 *  POST /planning/alertes/{id}/supprimer  suppression
 *  POST /planning/alertes/{id}/valider    alerte réglée
 *  POST /planning/alertes/{id}/rouvrir    annule la validation
 * La liste des alertes est affichée dans l'onglet « Alertes » de /planning.
 */
@Controller
@RequestMapping("/planning/alertes")
public class AlerteController {

    private final AlerteService alerteService;

    public AlerteController(AlerteService alerteService) {
        this.alerteService = alerteService;
    }

    /** Champs texte : espaces retirés, et texte vide transformé en null (géré par @NotBlank). */
    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    // ------------------------------------------------------------------
    // Création
    // ------------------------------------------------------------------

    @GetMapping("/nouvelle")
    public String nouvelle(Model model) {
        return afficherFormulaire(new AlerteForm(), null, model);
    }

    @PostMapping
    public String creer(@Valid @ModelAttribute("alerte") AlerteForm form,
                        BindingResult erreurs,
                        @AuthenticationPrincipal UtilisateurDetails utilisateur,
                        Model model,
                        RedirectAttributes redirect) {
        if (erreurs.hasErrors()) {
            return afficherFormulaire(form, null, model);
        }
        Alerte alerte = alerteService.creer(form, utilisateur);
        redirect.addFlashAttribute("message", "Alerte créée.");
        return "redirect:/planning/alertes/" + alerte.getId();
    }

    // ------------------------------------------------------------------
    // Détail
    // ------------------------------------------------------------------

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id,
                         @AuthenticationPrincipal UtilisateurDetails utilisateur,
                         Model model) {
        model.addAttribute("vue", alerteService.detail(id, utilisateur));
        model.addAttribute("pageTitle", "Alerte #" + id);
        model.addAttribute("activeMenu", "planning");
        return "planning/alerte-detail";
    }

    // ------------------------------------------------------------------
    // Modification
    // ------------------------------------------------------------------

    @GetMapping("/{id}/modifier")
    public String modifier(@PathVariable Long id,
                           @AuthenticationPrincipal UtilisateurDetails utilisateur,
                           Model model) {
        Alerte alerte = alerteService.pourModification(id, utilisateur);
        return afficherFormulaire(AlerteForm.depuis(alerte), id, model);
    }

    @PostMapping("/{id}/modifier")
    public String enregistrer(@PathVariable Long id,
                              @Valid @ModelAttribute("alerte") AlerteForm form,
                              BindingResult erreurs,
                              @AuthenticationPrincipal UtilisateurDetails utilisateur,
                              Model model,
                              RedirectAttributes redirect) {
        if (erreurs.hasErrors()) {
            alerteService.pourModification(id, utilisateur); // vérifie les droits avant de réafficher
            return afficherFormulaire(form, id, model);
        }
        alerteService.modifier(id, form, utilisateur);
        redirect.addFlashAttribute("message", "Alerte modifiée.");
        return "redirect:/planning/alertes/" + id;
    }

    // ------------------------------------------------------------------
    // Suppression, validation
    // ------------------------------------------------------------------

    @PostMapping("/{id}/supprimer")
    public String supprimer(@PathVariable Long id,
                            @AuthenticationPrincipal UtilisateurDetails utilisateur,
                            RedirectAttributes redirect) {
        alerteService.supprimer(id, utilisateur);
        redirect.addFlashAttribute("message", "Alerte #" + id + " supprimée.");
        return "redirect:/planning?onglet=alertes";
    }

    @PostMapping("/{id}/valider")
    public String valider(@PathVariable Long id,
                          @RequestParam(required = false) String retour,
                          @RequestParam(required = false) String type,
                          @RequestParam(required = false) String statut,
                          @AuthenticationPrincipal UtilisateurDetails utilisateur,
                          RedirectAttributes redirect) {
        alerteService.valider(id, utilisateur);
        redirect.addFlashAttribute("message", "Alerte #" + id + " marquée comme réglée.");
        return redirectionApresAction(id, retour, type, statut);
    }

    @PostMapping("/{id}/rouvrir")
    public String rouvrir(@PathVariable Long id,
                          @AuthenticationPrincipal UtilisateurDetails utilisateur,
                          RedirectAttributes redirect) {
        alerteService.rouvrir(id, utilisateur);
        redirect.addFlashAttribute("message", "Alerte #" + id + " rouverte.");
        return "redirect:/planning/alertes/" + id;
    }

    // ------------------------------------------------------------------
    // Utilitaires
    // ------------------------------------------------------------------

    private String afficherFormulaire(AlerteForm form, Long id, Model model) {
        model.addAttribute("alerte", form);
        model.addAttribute("idAlerte", id); // null = création
        model.addAttribute("gravites", GraviteAlerte.values());
        model.addAttribute("types", TypeAlerte.values());
        model.addAttribute("titreMax", Alerte.TITRE_MAX);
        model.addAttribute("emplacementMax", Alerte.EMPLACEMENT_MAX);
        model.addAttribute("descriptionMax", Alerte.DESCRIPTION_MAX);
        model.addAttribute("pageTitle", id == null ? "Nouvelle alerte" : "Modifier l'alerte #" + id);
        model.addAttribute("activeMenu", "planning");
        return "planning/alerte-form";
    }

    /**
     * Après « Valider » : retour à la page de détail, ou à la liste avec les mêmes filtres.
     * Les filtres sont relus et contrôlés : on ne redirige jamais vers une adresse fournie telle quelle.
     */
    private static String redirectionApresAction(Long id, String retour, String type, String statut) {
        if ("detail".equals(retour)) {
            return "redirect:/planning/alertes/" + id;
        }
        UriComponentsBuilder url = UriComponentsBuilder.fromPath("/planning")
                .queryParam("onglet", "alertes")
                .queryParam("statut", FiltreStatut.depuis(statut).name());
        TypeAlerte typeAlerte = PlanningController.lireType(type);
        if (typeAlerte != null) {
            url.queryParam("type", typeAlerte.name());
        }
        return "redirect:" + url.build().toUriString();
    }
}
