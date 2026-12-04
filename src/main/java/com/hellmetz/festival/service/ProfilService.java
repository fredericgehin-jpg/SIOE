
package com.hellmetz.festival.service;

import com.hellmetz.festival.model.Utilisateur;
import com.hellmetz.festival.repository.UtilisateurRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.regex.Pattern;

@Service
public class ProfilService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final UtilisateurRepository utilisateurRepository;
    private final UtilisateurDetailService utilisateurDetailService;
    private final PasswordEncoder passwordEncoder;

    public ProfilService(
            UtilisateurRepository utilisateurRepository,
            UtilisateurDetailService utilisateurDetailService,
            PasswordEncoder passwordEncoder) {

        this.utilisateurRepository = utilisateurRepository;
        this.utilisateurDetailService = utilisateurDetailService;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public Utilisateur getByIdentifiant(String identifiant) {
        return utilisateurRepository.findByIdentifiant(identifiant)
                .orElseThrow(() -> new IllegalStateException(
                        "Utilisateur authentifié introuvable : " + identifiant
                ));
    }

    @Transactional
    public void mettreAJourProfil(
            String identifiant,
            String email,
            String nouveauMotDePasse,
            String confirmationMotDePasse,
            MultipartFile photoFile) {

        Utilisateur utilisateur = getByIdentifiant(identifiant);

        // 1. Vérification et mise à jour de l'adresse e-mail
        String emailNettoye = email != null ? email.trim() : "";

        if (emailNettoye.isEmpty()) {
            throw new IllegalArgumentException(
                    "L'adresse e-mail est obligatoire."
            );
        }

        if (!EMAIL_PATTERN.matcher(emailNettoye).matches()) {
            throw new IllegalArgumentException(
                    "Le format de l'adresse e-mail est invalide."
            );
        }

        if (utilisateurRepository.existsByEmailIgnoreCaseAndIdNot(
                emailNettoye, utilisateur.getId())) {

            throw new IllegalArgumentException(
                    "Cette adresse e-mail est déjà utilisée par un autre compte."
            );
        }

        utilisateur.setEmail(emailNettoye);

        // 2. Modification facultative du mot de passe
        if (nouveauMotDePasse != null && !nouveauMotDePasse.isBlank()) {

            if (nouveauMotDePasse.length() < 8) {
                throw new IllegalArgumentException(
                        "Le nouveau mot de passe doit contenir au moins 8 caractères."
                );
            }

            if (!nouveauMotDePasse.equals(confirmationMotDePasse)) {
                throw new IllegalArgumentException(
                        "La confirmation du mot de passe ne correspond pas."
                );
            }

            utilisateur.setMotDePasse(
                    passwordEncoder.encode(nouveauMotDePasse)
            );
        }

        // 3. Modification facultative de la photo
        // Utilisation du même système que la page de gestion des utilisateurs
        if (photoFile != null && !photoFile.isEmpty()) {

            utilisateurDetailService.enregistrerPhoto(
                    utilisateur,
                    photoFile
            );
        }

        // 4. Enregistrement de toutes les modifications
        utilisateurRepository.save(utilisateur);
    }

    @Transactional
    public void supprimerPhotoProfil(String identifiant) {

        Utilisateur utilisateur = getByIdentifiant(identifiant);

        // Utilise le même système de suppression que la page Utilisateurs
        utilisateurDetailService.supprimerPhoto(utilisateur);

        utilisateurRepository.save(utilisateur);
    }
}
