package com.hellmetz.festival.controller;

import com.hellmetz.festival.model.Utilisateur;
import com.hellmetz.festival.service.ProfilService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

@Controller
@RequestMapping("/profil")
public class ProfilController {

    private final ProfilService profilService;

    public ProfilController(ProfilService profilService) {
        this.profilService = profilService;
    }

    @GetMapping
    public String afficherProfil(Principal principal, Model model) {
        Utilisateur utilisateur = profilService.getByIdentifiant(principal.getName());

        model.addAttribute("utilisateur", utilisateur);
        model.addAttribute("pageTitle", "Mon profil");
        model.addAttribute("activeMenu", "profil");
        return "profil/index";
    }

    @PostMapping
    public String enregistrerProfil(@RequestParam("email") String email,
                                    @RequestParam(value = "nouveauMotDePasse", required = false) String nouveauMotDePasse,
                                    @RequestParam(value = "confirmationMotDePasse", required = false) String confirmationMotDePasse,
                                    @RequestParam(value = "photoFile", required = false) MultipartFile photoFile,
                                    Principal principal,
                                    RedirectAttributes redirectAttributes) {
        try {
            profilService.mettreAJourProfil(
                    principal.getName(),
                    email,
                    nouveauMotDePasse,
                    confirmationMotDePasse,
                    photoFile
            );
            redirectAttributes.addFlashAttribute("success", "Votre profil a bien été mis à jour.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            redirectAttributes.addFlashAttribute("emailSaisi", email);
        }

        return "redirect:/profil";
    }

    @PostMapping("/photo/supprimer")
    public String supprimerPhoto(Principal principal, RedirectAttributes redirectAttributes) {
        profilService.supprimerPhotoProfil(principal.getName());
        redirectAttributes.addFlashAttribute("success", "Votre photo de profil a été supprimée.");
        return "redirect:/profil";
    }
}