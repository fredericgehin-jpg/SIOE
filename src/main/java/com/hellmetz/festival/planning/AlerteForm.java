package com.hellmetz.festival.planning;

import com.hellmetz.festival.model.Alerte;
import com.hellmetz.festival.model.GraviteAlerte;
import com.hellmetz.festival.model.TypeAlerte;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Données saisies dans le formulaire de création / modification d'une alerte.
 *
 * On ne lie pas le formulaire directement à l'entité Alerte : l'utilisateur ne doit
 * pouvoir envoyer que ces 5 champs (pas l'auteur, ni le statut, ni les dates).
 *
 * Les messages utilisent l'apostrophe typographique (’) : Spring lit ces messages comme des
 * modèles MessageFormat, où l'apostrophe droite (') est un caractère spécial qui disparaîtrait.
 */
public class AlerteForm {

    @NotNull(message = "Choisis la gravité de l’alerte.")
    private GraviteAlerte gravite;

    @NotNull(message = "Choisis le type de l’alerte.")
    private TypeAlerte type;

    @NotBlank(message = "Le titre est obligatoire.")
    @Size(max = Alerte.TITRE_MAX, message = "Le titre ne doit pas dépasser " + Alerte.TITRE_MAX + " caractères.")
    private String titre;

    @NotBlank(message = "La description est obligatoire.")
    @Size(max = Alerte.DESCRIPTION_MAX, message = "La description ne doit pas dépasser " + Alerte.DESCRIPTION_MAX + " caractères.")
    private String description;

    @NotBlank(message = "L’emplacement est obligatoire.")
    @Size(max = Alerte.EMPLACEMENT_MAX, message = "L’emplacement ne doit pas dépasser " + Alerte.EMPLACEMENT_MAX + " caractères.")
    private String emplacement;

    public AlerteForm() {}

    /** Formulaire pré-rempli avec une alerte existante (page de modification). */
    public static AlerteForm depuis(Alerte alerte) {
        AlerteForm form = new AlerteForm();
        form.setGravite(alerte.getGravite());
        form.setType(alerte.getType());
        form.setTitre(alerte.getTitre());
        form.setDescription(alerte.getDescription());
        form.setEmplacement(alerte.getEmplacement());
        return form;
    }

    public GraviteAlerte getGravite() { return gravite; }
    public void setGravite(GraviteAlerte gravite) { this.gravite = gravite; }

    public TypeAlerte getType() { return type; }
    public void setType(TypeAlerte type) { this.type = type; }

    public String getTitre() { return titre; }
    public void setTitre(String titre) { this.titre = titre; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getEmplacement() { return emplacement; }
    public void setEmplacement(String emplacement) { this.emplacement = emplacement; }
}
