package com.hellmetz.festival.model;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

/**
 * Alerte signalée par un utilisateur pendant le festival
 * (problème de logistique, de propreté, de billetterie…).
 */
@Entity
@Table(name = "alerte")
public class Alerte {

    /** Longueurs maximales, reprises par le formulaire et le script SQL. */
    public static final int TITRE_MAX = 40;
    public static final int EMPLACEMENT_MAX = 100;
    public static final int DESCRIPTION_MAX = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_alerte")
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "gravite", nullable = false, length = 20)
    private GraviteAlerte gravite;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_alerte", nullable = false, length = 20)
    private TypeAlerte type;

    @Column(name = "titre", nullable = false, length = TITRE_MAX)
    private String titre;

    @Column(name = "description", nullable = false, length = DESCRIPTION_MAX)
    private String description;

    @Column(name = "emplacement", nullable = false, length = EMPLACEMENT_MAX)
    private String emplacement;

    /** Compte qui a créé l'alerte (null si ce compte a été supprimé depuis). */
    @ManyToOne
    @JoinColumn(name = "id_auteur")
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private Utilisateur auteur;

    @Column(name = "date_creation", nullable = false)
    private LocalDateTime dateCreation;

    @Column(name = "date_modification")
    private LocalDateTime dateModification;

    /** true quand le problème a été réglé (bouton « Valider »). */
    @Column(name = "resolue", nullable = false)
    private boolean resolue;

    @Column(name = "date_resolution")
    private LocalDateTime dateResolution;

    /** Compte qui a validé l'alerte (null tant qu'elle est ouverte). */
    @ManyToOne
    @JoinColumn(name = "id_resolue_par")
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private Utilisateur resoluePar;

    public Alerte() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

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

    public Utilisateur getAuteur() { return auteur; }
    public void setAuteur(Utilisateur auteur) { this.auteur = auteur; }

    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }

    public LocalDateTime getDateModification() { return dateModification; }
    public void setDateModification(LocalDateTime dateModification) { this.dateModification = dateModification; }

    public boolean isResolue() { return resolue; }
    public void setResolue(boolean resolue) { this.resolue = resolue; }

    public LocalDateTime getDateResolution() { return dateResolution; }
    public void setDateResolution(LocalDateTime dateResolution) { this.dateResolution = dateResolution; }

    public Utilisateur getResoluePar() { return resoluePar; }
    public void setResoluePar(Utilisateur resoluePar) { this.resoluePar = resoluePar; }
}
