package com.hellmetz.festival.service;

import com.hellmetz.festival.model.Concert;
import com.hellmetz.festival.model.Edition;
import com.hellmetz.festival.model.Groupe;
import com.hellmetz.festival.parametre.CodesParametres;
import com.hellmetz.festival.repository.ConcertRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;


@Service
@Transactional
public class ConcertService {

    private final ConcertRepository concertRepository;
    private final ParametreService parametreService;
    private static final Sort TRI_CONCERT = Sort.by("id").ascending();

    /** Heure proposée par défaut à la création d'un concert. */
    public static final LocalTime HEURE_DEBUT_PAR_DEFAUT = LocalTime.of(18, 0);

    /** Format attendu par les champs HTML datetime-local (min / max / value). */
    public static final DateTimeFormatter FMT_DATETIME_LOCAL =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    private static final DateTimeFormatter FMT_AFFICHAGE =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");

    /** Fenêtre autorisée pour les concerts : [début 00:00 ; fin 23:59]. */
    public record FenetreFestival(LocalDateTime debut, LocalDateTime fin) {
        public String debutHtml() { return debut.format(FMT_DATETIME_LOCAL); }
        public String finHtml()   { return fin.format(FMT_DATETIME_LOCAL); }
    }

    public ConcertService(ConcertRepository concertRepository, ParametreService parametreService) {
        this.concertRepository = concertRepository;
        this.parametreService = parametreService;
    }

    @Transactional(readOnly = true)
    public Page<Concert> findPage(int page, int taille) {
        return concertRepository.findAll(PageRequest.of(page, taille, TRI_CONCERT));
    }

    @Transactional(readOnly = true)
    public Page<Concert> findTout() {
        return concertRepository.findAll(Pageable.unpaged(TRI_CONCERT));
    }

    @Transactional(readOnly = true)
    public List<Concert> findAll() {
        return concertRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Concert findById(Long id) {
        return concertRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Concert introuvable : " + id));
    }

    @Transactional(readOnly = true)
    public List<Concert> findByGroupeId(Long groupeId) {
        return concertRepository.findByGroupeId(groupeId);
    }


    @Transactional(readOnly = true)
    public Page<Concert> findDisponiblesOuAnnulesOuGroupe(Long groupeId, int page, int taille) {
        return concertRepository.findDisponiblesOuAnnulesOuGroupe(groupeId, PageRequest.of(page, taille, TRI_CONCERT));
    }

    @Transactional(readOnly = true)
    public Page<Concert> findDisponiblesOuAnnulesOuGroupeTout(Long groupeId) {
        return concertRepository.findDisponiblesOuAnnulesOuGroupe(groupeId, Pageable.unpaged(TRI_CONCERT));
    }

    @Transactional(readOnly = true)
    public Page<Concert> findDisponiblesOuAnnules(int page, int taille) {
        return concertRepository.findDisponiblesOuAnnules(PageRequest.of(page, taille, TRI_CONCERT));
    }

    @Transactional(readOnly = true)
    public Page<Concert> findDisponiblesOuAnnulesTout() {
        return concertRepository.findDisponiblesOuAnnules(Pageable.unpaged(TRI_CONCERT));
    }

    // sauvegarde des concerts cochés pour un groupe
    public void updateGroupeConcerts(Long groupeId, List<Long> concertIds, List<Long> visibleConcertIds, Groupe groupe) {
        for (Long visibleId : visibleConcertIds) {
            concertRepository.findById(visibleId).ifPresent(c -> {
                if (concertIds.contains(visibleId)) {
                    c.setGroupe(groupe);
                } else if (c.getGroupe() != null && c.getGroupe().getId().equals(groupeId)) {
                    c.setGroupe(null);
                }
                concertRepository.save(c);
            });
        }
    }

    public void save(Concert concert) {
        concertRepository.save(concert);
    }

    // Ticket #14 : nouvelle méthode. La logique de statut était avant dans
    // ConcertController.save(), elle est déplacée ici car c'est une règle métier.
    /**
     * Enregistre un concert depuis le formulaire et calcule son statut :
     *  - un groupe est choisi -> « Programmé »
     *  - plus de groupe alors qu'il en avait un -> « Annulé »
     *  - jamais eu de groupe -> « Non programmé »
     */
    public void enregistrer(Concert concert, Groupe groupe) {
        // Garde-fou métier : un concert sans scène ne doit jamais être persisté
        if (concert.getScene() == null) {
            throw new IllegalArgumentException("Une scène est obligatoire.");
        }

        // Ticket #14 : on regarde si le concert avait déjà un groupe avant la modification
        boolean avaitUnGroupe = false;
        if (concert.getId() != null) {
            Concert existant = findById(concert.getId());
            avaitUnGroupe = existant.getGroupe() != null;
        }

        // Ticket #14 : on associe le groupe choisi (ou null si aucun groupe coché)
        concert.setGroupe(groupe);

        // Ticket #14 : calcul du statut selon le groupe
        if (groupe != null) {
            concert.setStatut("Programmé");
        } else if (avaitUnGroupe) {
            concert.setStatut("Annulé");
        } else {
            concert.setStatut("Non programmé");
        }

        // Ticket #14 : enregistrement en base
        concertRepository.save(concert);
    }

    public void deleteById(Long id) {
        concertRepository.deleteById(id);
    }

    // ------------------------------------------------------------------
    // Fenêtre de dates du festival
    // ------------------------------------------------------------------

    /**
     * Fenêtre autorisée : dates de l'édition si elle est fournie et complète,
     * sinon paramètres festival.date_debut / festival.date_fin.
     * Lu en base à chaque appel : une modification des Paramètres est prise en compte sans redémarrage.
     * Retourne vide si aucune date exploitable n'est trouvée (aucun contrôle de fenêtre dans ce cas).
     */
    @Transactional(readOnly = true)
    public Optional<FenetreFestival> getFenetre(Edition edition) {
        LocalDate debut = null;
        LocalDate fin = null;

        if (edition != null) {
            debut = edition.getDateDebut();
            fin = edition.getDateFin();
        }
        if (debut == null || fin == null) {
            debut = parametreService.getDate(CodesParametres.FESTIVAL_DATE_DEBUT, null);
            fin = parametreService.getDate(CodesParametres.FESTIVAL_DATE_FIN, null);
        }
        if (debut == null || fin == null) {
            return Optional.empty();
        }
        return Optional.of(new FenetreFestival(debut.atStartOfDay(), fin.atTime(23, 59)));
    }

    /**
     * Valide la présence de la scène (obligatoire pour le planning et l'occupation des scènes).
     * @return map champ -> message d'erreur (vide si tout est valide)
     */
    public Map<String, String> validerScene(Concert concert) {
        Map<String, String> erreurs = new LinkedHashMap<>();
        if (concert.getScene() == null) {
            erreurs.put("scene", "Une scène est obligatoire.");
        }
        return erreurs;
    }

    /**
     * Valide les dates d'un concert :
     *  - début / fin du concert et début / fin de balance dans la fenêtre du festival ;
     *  - fin du concert après son début ;
     *  - fin de balance après son début.
     * @return map champ -> message d'erreur (vide si tout est valide)
     */
    @Transactional(readOnly = true)
    public Map<String, String> validerDates(Concert concert) {
        Map<String, String> erreurs = new LinkedHashMap<>();

        getFenetre(concert.getEdition()).ifPresent(f -> {
            verifierDansFenetre(erreurs, "dateHeureDebut",   "La date de début",           concert.getDateHeureDebut(),   f);
            verifierDansFenetre(erreurs, "dateHeureFin",     "La date de fin",             concert.getDateHeureFin(),     f);
            verifierDansFenetre(erreurs, "heureBalanceDebut", "La date de début de balance", concert.getHeureBalanceDebut(), f);
            verifierDansFenetre(erreurs, "heureBalanceFin",  "La date de fin de balance",  concert.getHeureBalanceFin(),  f);
        });

        verifierOrdre(erreurs, "dateHeureFin",
                "La date de fin", "la date de début",
                concert.getDateHeureDebut(), concert.getDateHeureFin());
        verifierOrdre(erreurs, "heureBalanceFin",
                "La date de fin de balance", "la date de début de balance",
                concert.getHeureBalanceDebut(), concert.getHeureBalanceFin());

        // La balance doit avoir lieu avant le début du concert
        LocalDateTime debutConcert = concert.getDateHeureDebut();
        if (debutConcert != null) {
            String heureConcert = debutConcert.format(FMT_AFFICHAGE);
            LocalDateTime balanceDebut = concert.getHeureBalanceDebut();
            LocalDateTime balanceFin = concert.getHeureBalanceFin();

            if (balanceDebut != null && !balanceDebut.isBefore(debutConcert)) {
                erreurs.putIfAbsent("heureBalanceDebut",
                        "La date de début de balance doit être antérieure au début du concert (" + heureConcert + ").");
            }
            if (balanceFin != null && balanceFin.isAfter(debutConcert)) {
                erreurs.putIfAbsent("heureBalanceFin",
                        "La balance doit se terminer au plus tard au début du concert (" + heureConcert + ").");
            }
        }

        return erreurs;
    }

    private void verifierDansFenetre(Map<String, String> erreurs, String champ, String libelle,
                                     LocalDateTime valeur, FenetreFestival f) {
        if (valeur == null) return;
        LocalDateTime minute = valeur.truncatedTo(ChronoUnit.MINUTES);
        if (minute.isBefore(f.debut()) || minute.isAfter(f.fin())) {
            erreurs.put(champ, libelle + " doit être comprise entre le "
                    + f.debut().format(FMT_AFFICHAGE) + " et le " + f.fin().format(FMT_AFFICHAGE) + ".");
        }
    }

    private void verifierOrdre(Map<String, String> erreurs, String champFin, String libelleFin,
                               String libelleDebut, LocalDateTime debut, LocalDateTime fin) {
        if (debut != null && fin != null && !fin.isAfter(debut)) {
            erreurs.putIfAbsent(champFin, libelleFin + " doit être postérieure à " + libelleDebut + ".");
        }
    }

    private static LocalDate toLocalDate(Date d) {
        if (d == null) return null;
        // java.sql.Date.toInstant() lève une exception : cas à traiter à part
        if (d instanceof java.sql.Date sd) return sd.toLocalDate();
        return d.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    @Transactional(readOnly = true)
    public Map<String, String> validerChevauchement(Concert concert) {
        Map<String, String> erreurs = new LinkedHashMap<>();

        if (concert.getScene() == null || concert.getScene().getId() == null
                || concert.getDateHeureDebut() == null || concert.getDateHeureFin() == null) {
            return erreurs;
        }

        int marge = Math.max(0, parametreService.getInt(CodesParametres.PROGRAMMATION_TEMPS_ENTRE_CONCERTS, 0));
        LocalDateTime debut = debutOccupation(concert).minusMinutes(marge);
        LocalDateTime fin = concert.getDateHeureFin().plusMinutes(marge);
        Long idExclu = concert.getId() != null ? concert.getId() : -1L;

        List<Concert> conflits = concertRepository.findChevauchements(
                concert.getScene().getId(), idExclu, debut, fin);

        if (!conflits.isEmpty()) {
            String message = "Conflit sur la scène « " + concert.getScene().getNom() + " » : "
                    + decrire(conflits.get(0));
            if (marge > 0) {
                message += " (prévoir une marge de " + marge + " min entre deux concerts)";
            }
            erreurs.put("scene", message + ".");
        }
        return erreurs;
    }

    private LocalDateTime debutOccupation(Concert concert) {
        LocalDateTime balance = concert.getHeureBalanceDebut();
        LocalDateTime debut = concert.getDateHeureDebut();
        return (balance != null && balance.isBefore(debut)) ? balance : debut;
    }

    private String decrire(Concert c) {
        String groupe = c.getGroupe() != null ? c.getGroupe().getNomGroupe() : "aucun groupe";
        return "le concert du groupe " + groupe + ", du "
                + c.getDateHeureDebut().format(FMT_AFFICHAGE) + " au "
                + c.getDateHeureFin().format(FMT_AFFICHAGE);
    }
}