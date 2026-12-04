package com.hellmetz.festival.controller;

import com.hellmetz.festival.model.Artiste;
import com.hellmetz.festival.service.ArtisteService;
import com.hellmetz.festival.service.PaginationService;
import com.hellmetz.festival.service.StyleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

@Controller
@RequestMapping("/artistes")
public class ArtisteController {

    @Autowired
    private ArtisteService artisteService;
    @Autowired
    private StyleService styleService;
    @Autowired
    private PaginationService paginationService; // Ticket #8 : éléments par page

    @GetMapping("/liste")
    public String liste(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(required = false) String taille,
            Model model,
            Principal principal) {

        // Ticket #8 : si aucune taille n'est choisie, on prend celle des paramètres
        if (taille == null) {
            taille = paginationService.tailleParDefaut(principal);
        }

        boolean tout = "tout".equalsIgnoreCase(taille);
        Page<Artiste> pageArtistes = tout
                ? artisteService.findTout()
                : artisteService.findPage(page, parseTaille(taille));

        model.addAttribute("artistes", pageArtistes.getContent());
        model.addAttribute("page", pageArtistes);
        model.addAttribute("taille", taille);
        model.addAttribute("pageTitle", "Artistes");
        model.addAttribute("activeMenu", "artiste");
        return "artiste/list";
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
    public String edit(@RequestParam(required = false) Long id,
                       @RequestParam(required = false) Integer idGroupeParam,
                       Model model) {
        if (id != null) {
            try {
                model.addAttribute("artiste", artisteService.findById(id));
                model.addAttribute("pageTitle", "Modifier l'artiste");
            } catch (RuntimeException e) {
                return "redirect:/artistes/liste";
            }
        } else {
            model.addAttribute("artiste", new Artiste());
            model.addAttribute("pageTitle", "Nouvel artiste");
        }

        if (idGroupeParam != null) {
            model.addAttribute("idGroupeParam", idGroupeParam);
        }

        model.addAttribute("styles", styleService.findAll());
        return "artiste/edit";
    }

    @PostMapping("/edit")
    public String save(@ModelAttribute Artiste artiste,
                       @RequestParam(required = false) Integer idGroupeParam,
                       @RequestParam(value = "artistePhoto", required = false) MultipartFile file,
                       @RequestParam(value = "supprimerPhoto", defaultValue = "false") boolean supprimerPhoto,
                       RedirectAttributes redirectAttributes) {

        try {
            if (artiste.getId() != null) {
                Artiste existing = artisteService.findById(artiste.getId());
                existing.setNom(artiste.getNom());
                existing.setPrenom(artiste.getPrenom());
                existing.setNomScene(artiste.getNomScene());
                existing.setBiographie(artiste.getBiographie());
                existing.setNationalite(artiste.getNationalite());
                existing.setCachet(artiste.getCachet());
                existing.setUrlFacebook(artiste.getUrlFacebook());
                existing.setUrlInstagram(artiste.getUrlInstagram());
                existing.setUrlSpotify(artiste.getUrlSpotify());
                existing.setExigencesCatering(artiste.getExigencesCatering());
                existing.setStyle(artiste.getStyle());
                existing.setGroupe(artiste.getGroupe());

                if (supprimerPhoto) {
                    artisteService.supprimerPhoto(existing);
                } else {
                    artisteService.enregistrerPhoto(existing, file);
                }
                artisteService.save(existing);
            } else {
                if (supprimerPhoto) {
                    artisteService.supprimerPhoto(artiste);
                } else {
                    artisteService.enregistrerPhoto(artiste, file);
                }
                artisteService.save(artiste);
            }

            if (idGroupeParam != null) {
                return "redirect:/groupes/ajouter?id=" + idGroupeParam;
            }
            return "redirect:/artistes/liste";
        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute("erreur", e.getMessage());
            String redirectUrl = "/artistes/ajouter";
            if (artiste.getId() != null) {
                redirectUrl += "?id=" + artiste.getId();
                if (idGroupeParam != null) {
                    redirectUrl += "&idGroupeParam=" + idGroupeParam;
                }
            } else if (idGroupeParam != null) {
                redirectUrl += "?idGroupeParam=" + idGroupeParam;
            }
            return "redirect:" + redirectUrl;
        }
    }

    @GetMapping("/photo/{id}")
    public ResponseEntity<Resource> voirPhoto(@PathVariable Long id) {
        try {
            return repondrePhoto(artisteService.findById(id));
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/uploads/{nomFichier:.+}")
    public ResponseEntity<Resource> voirPhotoParNom(@PathVariable String nomFichier) {
        Artiste artiste = artisteService.findAll().stream()
                .filter(a -> nomFichier.equals(a.getUrlPhoto()))
                .findFirst()
                .orElse(null);
        return repondrePhoto(artiste);
    }

    private ResponseEntity<Resource> repondrePhoto(Artiste artiste) {
        if (artiste == null || !artiste.hasPhoto()) {
            return ResponseEntity.notFound().build();
        }
        String contentType = artiste.getPhotoContentType();
        if (contentType == null || contentType.isBlank()) {
            contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }
        String fileName = artiste.getUrlPhoto() != null ? artiste.getUrlPhoto() : "photo";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, contentType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + fileName + "\"")
                .contentLength(artiste.getContenuPhoto().length)
                .body(new ByteArrayResource(artiste.getContenuPhoto()));
    }

    @GetMapping("/delete/{id}")
    public String delete(@PathVariable Long id, RedirectAttributes flash) {
        try {
            artisteService.deleteById(id);
            flash.addFlashAttribute("message", "Artiste supprimé.");
        } catch (RuntimeException e) {
            flash.addFlashAttribute("erreur", "Artiste introuvable.");
        }
        return "redirect:/artistes/liste";
    }
}
