package com.hellmetz.festival.service;

import com.hellmetz.festival.model.Alerte;
import com.hellmetz.festival.model.TypeAlerte;
import com.hellmetz.festival.model.Utilisateur;
import com.hellmetz.festival.planning.AlerteForm;
import com.hellmetz.festival.planning.AlerteVue;
import com.hellmetz.festival.planning.FiltreStatut;
import com.hellmetz.festival.planning.PlanningAlertes;
import com.hellmetz.festival.repository.AlerteRepository;
import com.hellmetz.festival.repository.UtilisateurRepository;
import com.hellmetz.festival.security.UtilisateurDetails;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Gestion des alertes : liste, création, modification, suppression, validation.
 *
 * Règles d'accès (décidées pour le ticket) :
 *  - créer : tout utilisateur connecté ;
 *  - modifier / supprimer : l'admin pour toutes les alertes, les autres seulement les leurs ;
 *  - valider / rouvrir : l'admin, les organisateurs et l'auteur.
 * Elles sont vérifiées ici, côté serveur : masquer un bouton ne suffit pas à protéger une action.
 */
@Service
@Transactional
public class AlerteService {

    /** Tri : la plus grave d'abord, puis la plus récente. */
    private static final Comparator<Alerte> TRI =
            Comparator.comparing(Alerte::getGravite, Comparator.reverseOrder())
                    .thenComparing(Alerte::getDateCreation, Comparator.reverseOrder());

    private final AlerteRepository alerteRepository;
    private final UtilisateurRepository utilisateurRepository;

    public AlerteService(AlerteRepository alerteRepository, UtilisateurRepository utilisateurRepository) {
        this.alerteRepository = alerteRepository;
        this.utilisateurRepository = utilisateurRepository;
    }

    // ------------------------------------------------------------------
    // Lecture
    // ------------------------------------------------------------------

    /** Contenu de l'onglet « Alertes » : filtré par catégorie et par statut, puis trié. */
    @Transactional(readOnly = true)
    public PlanningAlertes lister(TypeAlerte typeFiltre, FiltreStatut statutFiltre, UtilisateurDetails utilisateur) {
        List<Alerte> toutes = alerteRepository.findAllAvecUtilisateurs();

        long nbOuvertes = toutes.stream().filter(a -> !a.isResolue()).count();

        // alertes du statut choisi, toutes catégories (sert aux compteurs des filtres)
        List<Alerte> duStatut = toutes.stream()
                .filter(a -> statutFiltre.accepte(a.isResolue()))
                .toList();

        Map<TypeAlerte, Long> nbParType = new EnumMap<>(TypeAlerte.class);
        for (Alerte a : duStatut) {
            nbParType.merge(a.getType(), 1L, Long::sum);
        }

        List<AlerteVue> affichees = duStatut.stream()
                .filter(a -> typeFiltre == null || a.getType() == typeFiltre)
                .sorted(TRI)
                .map(a -> vue(a, utilisateur))
                .toList();

        return new PlanningAlertes(affichees, typeFiltre, statutFiltre, nbOuvertes, duStatut.size(), nbParType);
    }

    /** Une alerte avec les droits de l'utilisateur connecté (page de détail). */
    @Transactional(readOnly = true)
    public AlerteVue detail(Long id, UtilisateurDetails utilisateur) {
        return vue(trouver(id), utilisateur);
    }

    /** Alerte à modifier : refuse l'accès à qui n'en a pas le droit. */
    @Transactional(readOnly = true)
    public Alerte pourModification(Long id, UtilisateurDetails utilisateur) {
        Alerte alerte = trouver(id);
        verifierModification(alerte, utilisateur);
        return alerte;
    }

    // ------------------------------------------------------------------
    // Écriture
    // ------------------------------------------------------------------

    /** Crée une alerte ; l'auteur est l'utilisateur connecté (jamais une valeur du formulaire). */
    public Alerte creer(AlerteForm form, UtilisateurDetails utilisateur) {
        if (utilisateur == null) {
            throw new AccessDeniedException("Utilisateur non connecté.");
        }
        Alerte alerte = new Alerte();
        remplir(alerte, form);
        alerte.setAuteur(compte(utilisateur));
        alerte.setDateCreation(LocalDateTime.now());
        alerte.setResolue(false);
        return alerteRepository.save(alerte);
    }

    public void modifier(Long id, AlerteForm form, UtilisateurDetails utilisateur) {
        Alerte alerte = trouver(id);
        verifierModification(alerte, utilisateur);
        remplir(alerte, form);
        alerte.setDateModification(LocalDateTime.now());
        alerteRepository.save(alerte);
    }

    public void supprimer(Long id, UtilisateurDetails utilisateur) {
        Alerte alerte = trouver(id);
        verifierModification(alerte, utilisateur);
        alerteRepository.delete(alerte);
    }

    /** Bouton « Valider » : le problème est réglé. */
    public void valider(Long id, UtilisateurDetails utilisateur) {
        Alerte alerte = trouver(id);
        verifierValidation(alerte, utilisateur);
        if (!alerte.isResolue()) {
            alerte.setResolue(true);
            alerte.setDateResolution(LocalDateTime.now());
            alerte.setResoluePar(compte(utilisateur));
            alerteRepository.save(alerte);
        }
    }

    /** Annule une validation faite par erreur. */
    public void rouvrir(Long id, UtilisateurDetails utilisateur) {
        Alerte alerte = trouver(id);
        verifierValidation(alerte, utilisateur);
        if (alerte.isResolue()) {
            alerte.setResolue(false);
            alerte.setDateResolution(null);
            alerte.setResoluePar(null);
            alerteRepository.save(alerte);
        }
    }

    // ------------------------------------------------------------------
    // Droits
    // ------------------------------------------------------------------

    /** Modifier et supprimer : l'admin pour toutes les alertes, sinon uniquement l'auteur. */
    public static boolean peutModifier(Alerte alerte, UtilisateurDetails utilisateur) {
        return utilisateur != null && (utilisateur.isAdmin() || estAuteur(alerte, utilisateur));
    }

    /** Valider et rouvrir : l'admin, les organisateurs et l'auteur. */
    public static boolean peutValider(Alerte alerte, UtilisateurDetails utilisateur) {
        return utilisateur != null
                && (utilisateur.isAdmin() || aLeRole(utilisateur, "ORGANISATEUR") || estAuteur(alerte, utilisateur));
    }

    private static boolean estAuteur(Alerte alerte, UtilisateurDetails utilisateur) {
        Utilisateur auteur = alerte.getAuteur();
        Long idConnecte = utilisateur.getUtilisateur().getId();
        return auteur != null && auteur.getId() != null && auteur.getId().equals(idConnecte);
    }

    private static boolean aLeRole(UtilisateurDetails utilisateur, String codeRole) {
        return utilisateur.getAuthorities().stream()
                .anyMatch(a -> ("ROLE_" + codeRole).equals(a.getAuthority()));
    }

    private static void verifierModification(Alerte alerte, UtilisateurDetails utilisateur) {
        if (!peutModifier(alerte, utilisateur)) {
            throw new AccessDeniedException("Seuls l'admin et l'auteur peuvent modifier ou supprimer cette alerte.");
        }
    }

    private static void verifierValidation(Alerte alerte, UtilisateurDetails utilisateur) {
        if (!peutValider(alerte, utilisateur)) {
            throw new AccessDeniedException("Seuls l'admin, les organisateurs et l'auteur peuvent valider cette alerte.");
        }
    }

    // ------------------------------------------------------------------
    // Utilitaires
    // ------------------------------------------------------------------

    private Alerte trouver(Long id) {
        return alerteRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Alerte introuvable : " + id));
    }

    /** Recharge le compte connecté depuis la base (celui de la session est détaché). */
    private Utilisateur compte(UtilisateurDetails utilisateur) {
        Long id = utilisateur.getUtilisateur().getId();
        return utilisateurRepository.findById(id)
                .orElseThrow(() -> new AccessDeniedException("Compte introuvable."));
    }

    private static AlerteVue vue(Alerte alerte, UtilisateurDetails utilisateur) {
        return new AlerteVue(alerte, peutModifier(alerte, utilisateur), peutValider(alerte, utilisateur));
    }

    /** Copie les champs du formulaire dans l'alerte (textes nettoyés des espaces inutiles). */
    private static void remplir(Alerte alerte, AlerteForm form) {
        alerte.setGravite(form.getGravite());
        alerte.setType(form.getType());
        alerte.setTitre(form.getTitre().trim());
        alerte.setDescription(form.getDescription().trim());
        alerte.setEmplacement(form.getEmplacement().trim());
    }
}
