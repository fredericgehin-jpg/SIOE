package com.hellmetz.festival.service;

import com.hellmetz.festival.model.Artiste;
import com.hellmetz.festival.model.Concert;
import com.hellmetz.festival.model.Edition;
import com.hellmetz.festival.model.Groupe;
import com.hellmetz.festival.model.Scene;
import com.hellmetz.festival.model.Style;
import com.hellmetz.festival.planning.*;
import com.hellmetz.festival.repository.ArtisteRepository;
import com.hellmetz.festival.repository.ConcertRepository;
import com.hellmetz.festival.repository.EditionRepository;
import com.hellmetz.festival.repository.SceneRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Construit la vue « Planning » d'une journée de festival : une timeline
 * (diagramme de Gantt) avec une ligne par scène et un bloc par concert, balance
 * ou changement de plateau, ainsi que les chiffres clés et le détail de chaque concert.
 *
 * Une « journée festival » va de 06:00 à 06:00 le lendemain, pour que les concerts
 * qui passent minuit (23:00 → 01:00) restent rattachés à la bonne soirée.
 */
@Service
@Transactional(readOnly = true)
public class PlanningService {

    /** Heure à laquelle on bascule d'une journée festival à la suivante. */
    public static final LocalTime HEURE_BASCULE = LocalTime.of(6, 0);

    /** Au-delà de cet écart entre deux concerts, on n'affiche pas de bloc « changement de plateau ». */
    private static final long CHANGEMENT_MAX_MINUTES = 60;

    /** En dessous de cet écart, le changement de plateau est signalé comme serré. */
    private static final long CHANGEMENT_SERRE_MINUTES = 15;

    /** À partir de ce niveau sonore, on rappelle les protections auditives. */
    private static final int SEUIL_DECIBELS = 105;

    /** Garde-fou : on ne propose jamais plus de jours que cela dans la navigation. */
    private static final int NB_JOURS_MAX = 31;

    /** Nombre de couleurs disponibles pour les groupes (classes CSS pl-couleur-0 à 5). */
    private static final int NB_COULEURS = 6;

    private static final String LIBELLE_SANS_SCENE = "Sans scène";
    private static final String LOGO_PAR_DEFAUT = "/images/groupes/defaultGroupeAvatar.png";
    private static final String DOSSIER_LOGOS = "/uploads/groupe_image/";

    /** Icônes des lignes de scène, attribuées dans l'ordre d'affichage. */
    private static final String[] ICONES_SCENES = {"bi-mic-fill", "bi-star-fill", "bi-triangle-fill", "bi-broadcast"};

    private final ConcertRepository concertRepository;
    private final SceneRepository sceneRepository;
    private final EditionRepository editionRepository;
    private final ArtisteRepository artisteRepository;
    private final ConcertService concertService;

    public PlanningService(ConcertRepository concertRepository,
                           SceneRepository sceneRepository,
                           EditionRepository editionRepository,
                           ArtisteRepository artisteRepository,
                           ConcertService concertService) {
        this.concertRepository = concertRepository;
        this.sceneRepository = sceneRepository;
        this.editionRepository = editionRepository;
        this.artisteRepository = artisteRepository;
        this.concertService = concertService;
    }

    /**
     * Intervalle de temps [debut ; fin[.
     * Sert à la fois pour la fenêtre de la journée et pour la plage affichée.
     */
    private record Plage(LocalDateTime debut, LocalDateTime fin) {

        long minutes() { return Duration.between(debut, fin).toMinutes(); }

        boolean chevauche(LocalDateTime autreDebut, LocalDateTime autreFin) {
            return autreDebut.isBefore(fin) && autreFin.isAfter(debut);
        }

        boolean contient(LocalDateTime instant) {
            return !instant.isBefore(debut) && !instant.isAfter(fin);
        }

        /** Position d'un instant dans la plage, en % (0 = bord gauche, 100 = bord droit). */
        double pourcentage(LocalDateTime instant) {
            return arrondir(Duration.between(debut, instant).toMinutes() * 100.0 / minutes());
        }
    }

    // ------------------------------------------------------------------
    // Point d'entrée
    // ------------------------------------------------------------------

    /** Planning d'une journée, à l'heure actuelle. jourDemande = null : journée par défaut. */
    public PlanningVue construire(LocalDate jourDemande) {
        return construire(jourDemande, LocalDateTime.now());
    }

    /** Même chose, avec l'heure « actuelle » fournie (utile pour tester un instant précis). */
    public PlanningVue construire(LocalDate jourDemande, LocalDateTime maintenant) {
        Edition edition = editionRepository.findByActifTrue().orElse(null);
        List<LocalDate> joursFestival = joursDuFestival(edition);
        LocalDate jourCourant = jourFestival(maintenant);
        LocalDate jour = choisirJour(jourDemande, jourCourant, joursFestival);

        // 1. Concerts dont le concert ou la balance tombe dans la journée [06:00 ; 06:00[
        Plage fenetre = new Plage(jour.atTime(HEURE_BASCULE), jour.plusDays(1).atTime(HEURE_BASCULE));
        List<Concert> concerts = concertRepository.findChevauchantPlage(fenetre.debut(), fenetre.fin());

        // 2. Plage réellement affichée : resserrée autour des événements, à l'heure près
        Plage plage = calculerPlage(concerts, fenetre, maintenant);

        // 3. Blocs concerts et balances
        List<PlanningBloc> blocs = new ArrayList<>();
        for (Concert c : concerts) {
            if (balanceAffichable(c) && fenetre.chevauche(c.getHeureBalanceDebut(), c.getHeureBalanceFin())) {
                blocs.add(creerBloc(c, TypeBloc.BALANCE, c.getHeureBalanceDebut(), c.getHeureBalanceFin(), plage, maintenant));
            }
            if (concertValide(c) && fenetre.chevauche(c.getDateHeureDebut(), c.getDateHeureFin())) {
                blocs.add(creerBloc(c, TypeBloc.CONCERT, c.getDateHeureDebut(), c.getDateHeureFin(), plage, maintenant));
            }
        }

        // 4. Prestations du jour, rangées par scène et dans l'ordre chronologique
        List<PlanningBloc> prestations = blocs.stream()
                .filter(PlanningBloc::isPrestation)
                .sorted(Comparator.comparing(PlanningBloc::debut))
                .toList();
        Map<String, List<PlanningBloc>> prestationsParScene = prestations.stream()
                .collect(Collectors.groupingBy(PlanningBloc::nomScene, LinkedHashMap::new, Collectors.toList()));

        // 5. Blocs « changement de plateau » entre deux prestations d'une même scène
        blocs.addAll(creerChangements(prestationsParScene, concerts, plage, maintenant));

        // 6. Une ligne par scène (+ une ligne « Sans scène » si nécessaire)
        List<PlanningScene> lignes = creerLignes(concerts, blocs);

        // 7. Membres des groupes du jour (une seule requête)
        Map<Long, List<Artiste>> membresParGroupe = chargerMembres(concerts);

        // 8. Chiffres clés, prestations en cours et à venir
        PlanningResume resume = creerResume(blocs, prestations, membresParGroupe, lignes, maintenant);

        List<PlanningBloc> enCours = prestations.stream()
                .filter(b -> b.statut() == StatutPlanning.EN_COURS)
                .sorted(Comparator.comparing(PlanningBloc::fin))
                .toList();

        PlanningBloc prochain = prestations.stream()
                .filter(b -> b.statut() == StatutPlanning.A_VENIR)
                .findFirst()
                .orElse(null);

        // 9. Détail (popup) de chaque concert affiché
        List<PlanningDetail> details = creerDetails(concerts, prestationsParScene, membresParGroupe, plage, maintenant);

        List<PlanningBloc> evenements = blocs.stream()
                .sorted(Comparator.comparing(PlanningBloc::debut).thenComparing(PlanningBloc::type))
                .toList();

        Double positionMaintenant = plage.contient(maintenant) ? plage.pourcentage(maintenant) : null;

        return new PlanningVue(
                edition != null ? edition.getNomEdition() : null,
                jour,
                joursFestival,
                maintenant,
                jour.equals(jourCourant),
                graduations(plage),
                (int) (plage.minutes() / 60),
                lignes,
                positionMaintenant,
                resume,
                enCours,
                prochain,
                evenements,
                details
        );
    }

    // ------------------------------------------------------------------
    // Choix de la journée
    // ------------------------------------------------------------------

    /** Journée festival d'un instant : avant 06:00, on est encore dans la soirée de la veille. */
    public static LocalDate jourFestival(LocalDateTime instant) {
        return instant.toLocalTime().isBefore(HEURE_BASCULE)
                ? instant.toLocalDate().minusDays(1)
                : instant.toLocalDate();
    }

    /**
     * Journée affichée :
     *  - celle demandée dans l'URL si elle est fournie ;
     *  - sinon la journée en cours, si elle fait partie du festival (ou si on ne connaît pas ses dates) ;
     *  - sinon le premier jour du festival.
     */
    private static LocalDate choisirJour(LocalDate demande, LocalDate jourCourant, List<LocalDate> joursFestival) {
        if (demande != null) {
            return demande;
        }
        if (joursFestival.isEmpty() || joursFestival.contains(jourCourant)) {
            return jourCourant;
        }
        return joursFestival.get(0);
    }

    /** Jours de l'édition, en réutilisant la fenêtre déjà calculée par ConcertService. */
    private List<LocalDate> joursDuFestival(Edition edition) {
        return concertService.getFenetre(edition)
                .map(f -> {
                    LocalDate premier = f.debut().toLocalDate();
                    LocalDate dernier = f.fin().toLocalDate();
                    if (dernier.isBefore(premier)) {
                        return List.<LocalDate>of();
                    }
                    return premier.datesUntil(dernier.plusDays(1)).limit(NB_JOURS_MAX).toList();
                })
                .orElse(List.of());
    }

    // ------------------------------------------------------------------
    // Plage affichée et graduations
    // ------------------------------------------------------------------

    /**
     * Calcule la plage horaire de l'axe du temps : du premier début à la dernière fin
     * (arrondis à l'heure), sans sortir de la journée. L'heure actuelle est incluse
     * pour que le repère « maintenant » reste visible pendant la journée en cours.
     */
    private Plage calculerPlage(List<Concert> concerts, Plage fenetre, LocalDateTime maintenant) {
        LocalDateTime min = null;
        LocalDateTime max = null;

        for (Concert c : concerts) {
            if (concertValide(c) && fenetre.chevauche(c.getDateHeureDebut(), c.getDateHeureFin())) {
                min = plusTot(min, c.getDateHeureDebut());
                max = plusTard(max, c.getDateHeureFin());
            }
            if (balanceAffichable(c) && fenetre.chevauche(c.getHeureBalanceDebut(), c.getHeureBalanceFin())) {
                min = plusTot(min, c.getHeureBalanceDebut());
                max = plusTard(max, c.getHeureBalanceFin());
            }
        }
        if (fenetre.contient(maintenant)) {
            min = plusTot(min, maintenant);
            max = plusTard(max, maintenant);
        }

        // Aucun événement : plage par défaut 12h → minuit
        if (min == null) {
            LocalDateTime debut = fenetre.debut().toLocalDate().atTime(12, 0);
            return new Plage(debut, debut.plusHours(12));
        }

        LocalDateTime debut = plusTard(min.truncatedTo(ChronoUnit.HOURS), fenetre.debut());
        LocalDateTime fin = plusTot(arrondirHeureSuperieure(max), fenetre.fin());
        if (!fin.isAfter(debut)) {
            fin = debut.plusHours(1);
        }
        return new Plage(debut, fin);
    }

    /** Un repère toutes les 30 minutes, de la première à la dernière heure de la plage. */
    private List<PlanningGraduation> graduations(Plage plage) {
        List<PlanningGraduation> liste = new ArrayList<>();
        LocalDateTime repere = plage.debut();
        while (!repere.isAfter(plage.fin())) {
            liste.add(new PlanningGraduation(
                    FormatPlanning.heure(repere),
                    plage.pourcentage(repere),
                    repere.getMinute() == 0));
            repere = repere.plusMinutes(30);
        }
        return liste;
    }

    // ------------------------------------------------------------------
    // Création des blocs
    // ------------------------------------------------------------------

    private PlanningBloc creerBloc(Concert c, TypeBloc type, LocalDateTime debut, LocalDateTime fin,
                                   Plage plage, LocalDateTime maintenant) {
        Groupe groupe = c.getGroupe();
        Long groupeId = groupe != null ? groupe.getId() : null;
        return new PlanningBloc(
                type,
                c.getId(),
                groupeId,
                titre(c),
                nomScene(c.getScene()),
                debut,
                fin,
                StatutPlanning.calculer(debut, fin, maintenant),
                c.getStatut(),
                logoUrl(groupe),
                groupeId != null ? Math.floorMod(groupeId, NB_COULEURS) : 0,
                position(debut, plage),
                largeur(debut, fin, plage)
        );
    }

    /**
     * Ajoute un bloc « changement de plateau » entre deux prestations consécutives
     * d'une même scène, quand l'écart est compris entre 1 et CHANGEMENT_MAX_MINUTES minutes.
     */
    private List<PlanningBloc> creerChangements(Map<String, List<PlanningBloc>> prestationsParScene,
                                                List<Concert> concerts, Plage plage, LocalDateTime maintenant) {
        Map<Long, Concert> concertsParId = concerts.stream()
                .collect(Collectors.toMap(Concert::getId, c -> c, (a, b) -> a));
        List<PlanningBloc> changements = new ArrayList<>();

        for (List<PlanningBloc> liste : prestationsParScene.values()) {
            for (int i = 0; i < liste.size() - 1; i++) {
                PlanningBloc avant = liste.get(i);
                PlanningBloc apres = liste.get(i + 1);
                long ecart = Duration.between(avant.fin(), apres.debut()).toMinutes();
                if (ecart <= 0 || ecart > CHANGEMENT_MAX_MINUTES) {
                    continue;
                }
                Concert concertAvant = concertsParId.get(avant.concertId());
                changements.add(new PlanningBloc(
                        TypeBloc.CHANGEMENT,
                        concertAvant.getId(),
                        null,
                        TypeBloc.CHANGEMENT.getLibelle(),
                        avant.nomScene(),
                        avant.fin(),
                        apres.debut(),
                        StatutPlanning.calculer(avant.fin(), apres.debut(), maintenant),
                        null,
                        null,
                        0,
                        position(avant.fin(), plage),
                        largeur(avant.fin(), apres.debut(), plage)
                ));
            }
        }
        return changements;
    }

    /** Une ligne par scène active (ou ayant des événements), puis « Sans scène » si besoin. */
    private List<PlanningScene> creerLignes(List<Concert> concerts, List<PlanningBloc> blocs) {
        Map<String, List<PlanningBloc>> blocsParScene = blocs.stream()
                .collect(Collectors.groupingBy(PlanningBloc::nomScene));

        List<PlanningScene> lignes = new ArrayList<>();
        for (Scene scene : sceneRepository.findAllByOrderByNomAsc()) {
            List<PlanningBloc> blocsScene = blocsParScene.getOrDefault(scene.getNom(), List.of());
            // une scène désactivée n'apparaît que si elle a quand même des événements
            if (scene.getActif() || !blocsScene.isEmpty()) {
                String icone = ICONES_SCENES[lignes.size() % ICONES_SCENES.length];
                lignes.add(new PlanningScene(scene.getId(), scene.getNom(), scene.getType(), icone,
                        repartirEnPistes(blocsScene)));
            }
        }
        List<PlanningBloc> sansScene = blocsParScene.getOrDefault(LIBELLE_SANS_SCENE, List.of());
        if (!sansScene.isEmpty()) {
            lignes.add(new PlanningScene(null, LIBELLE_SANS_SCENE, "Scène à attribuer", "bi-question-circle",
                    repartirEnPistes(sansScene)));
        }
        return lignes;
    }

    /**
     * Répartit les blocs d'une scène en pistes sans chevauchement.
     * Algorithme glouton : on trie par heure de début et on place chaque bloc
     * dans la première piste dont le dernier bloc est déjà terminé.
     */
    private static List<List<PlanningBloc>> repartirEnPistes(List<PlanningBloc> blocs) {
        List<PlanningBloc> tries = new ArrayList<>(blocs);
        tries.sort(Comparator.comparing(PlanningBloc::debut));

        List<List<PlanningBloc>> pistes = new ArrayList<>();
        for (PlanningBloc bloc : tries) {
            List<PlanningBloc> pisteLibre = null;
            for (List<PlanningBloc> piste : pistes) {
                PlanningBloc dernier = piste.get(piste.size() - 1);
                if (!dernier.fin().isAfter(bloc.debut())) {
                    pisteLibre = piste;
                    break;
                }
            }
            if (pisteLibre == null) {
                pisteLibre = new ArrayList<>();
                pistes.add(pisteLibre);
            }
            pisteLibre.add(bloc);
        }
        return pistes;
    }

    // ------------------------------------------------------------------
    // Chiffres clés
    // ------------------------------------------------------------------

    private PlanningResume creerResume(List<PlanningBloc> blocs, List<PlanningBloc> prestations,
                                       Map<Long, List<Artiste>> membresParGroupe,
                                       List<PlanningScene> lignes, LocalDateTime maintenant) {
        int nbScenes = (int) lignes.stream().filter(l -> l.id() != null && !l.isVide()).count();
        int nbGroupes = (int) prestations.stream().map(PlanningBloc::groupeId).distinct().count();
        int nbBalances = (int) blocs.stream().filter(PlanningBloc::isBalance).count();

        List<PlanningBloc> terminees = prestations.stream()
                .filter(b -> b.statut() == StatutPlanning.TERMINE)
                .toList();

        int artistesTotal = compterMembres(prestations, membresParGroupe);
        int artistesJoues = compterMembres(terminees, membresParGroupe);

        PlanningBloc dernierTermine = terminees.stream()
                .max(Comparator.comparing(PlanningBloc::fin))
                .orElse(null);

        if (prestations.isEmpty()) {
            return new PlanningResume(nbScenes, nbGroupes, nbBalances, null, null, null,
                    0, 0, 0, 0, 0, 0, artistesJoues, artistesTotal, null);
        }

        LocalDateTime debut = prestations.stream().map(PlanningBloc::debut).min(Comparator.naturalOrder()).orElseThrow();
        LocalDateTime fin = prestations.stream().map(PlanningBloc::fin).max(Comparator.naturalOrder()).orElseThrow();
        long total = Duration.between(debut, fin).toMinutes();
        long ecoulees = Math.max(0, Math.min(total, Duration.between(debut, maintenant).toMinutes()));
        int progression = total > 0 ? (int) Math.round(ecoulees * 100.0 / total) : 0;

        return new PlanningResume(
                nbScenes, nbGroupes, nbBalances,
                debut, fin,
                StatutPlanning.calculer(debut, fin, maintenant),
                total, ecoulees, total - ecoulees, progression,
                terminees.size(), prestations.size(),
                artistesJoues, artistesTotal,
                dernierTermine
        );
    }

    /** Nombre de musiciens différents dans les groupes de ces prestations. */
    private static int compterMembres(List<PlanningBloc> prestations, Map<Long, List<Artiste>> membresParGroupe) {
        return (int) prestations.stream()
                .map(PlanningBloc::groupeId)
                .distinct()
                .flatMap(id -> membresParGroupe.getOrDefault(id, List.of()).stream())
                .map(Artiste::getId)
                .distinct()
                .count();
    }

    // ------------------------------------------------------------------
    // Détail des concerts (popup)
    // ------------------------------------------------------------------

    private List<PlanningDetail> creerDetails(List<Concert> concerts,
                                              Map<String, List<PlanningBloc>> prestationsParScene,
                                              Map<Long, List<Artiste>> membresParGroupe,
                                              Plage plage, LocalDateTime maintenant) {
        // Historique : tous les concerts des groupes du jour, en une seule requête
        Set<Long> groupeIds = concerts.stream()
                .filter(c -> c.getGroupe() != null)
                .map(c -> c.getGroupe().getId())
                .collect(Collectors.toSet());
        Map<Long, List<Concert>> concertsParGroupe = groupeIds.isEmpty()
                ? Map.of()
                : concertRepository.findByGroupeIds(groupeIds).stream()
                        .collect(Collectors.groupingBy(c -> c.getGroupe().getId()));

        List<PlanningDetail> details = new ArrayList<>();
        for (Concert c : concerts) {
            if (!concertValide(c)) {
                continue;
            }
            PlanningBloc bloc = creerBloc(c, TypeBloc.CONCERT, c.getDateHeureDebut(), c.getDateHeureFin(), plage, maintenant);
            details.add(creerDetail(c, bloc, prestationsParScene, membresParGroupe, concertsParGroupe, maintenant));
        }
        return details;
    }

    private PlanningDetail creerDetail(Concert c, PlanningBloc bloc,
                                       Map<String, List<PlanningBloc>> prestationsParScene,
                                       Map<Long, List<Artiste>> membresParGroupe,
                                       Map<Long, List<Concert>> concertsParGroupe,
                                       LocalDateTime maintenant) {
        Groupe groupe = c.getGroupe();
        Scene scene = c.getScene();
        List<Artiste> membres = groupe != null
                ? membresParGroupe.getOrDefault(groupe.getId(), List.of())
                : List.of();

        // Progression du concert (utile s'il est en cours)
        long duree = bloc.dureeMinutes();
        long joue = Math.max(0, Math.min(duree, Duration.between(bloc.debut(), maintenant).toMinutes()));
        int progression = duree > 0 ? (int) Math.round(joue * 100.0 / duree) : 0;

        // Prochaine prestation sur la même scène
        PlanningBloc suivant = prestationsParScene.getOrDefault(bloc.nomScene(), List.of()).stream()
                .filter(b -> !b.concertId().equals(c.getId()))
                .filter(b -> !b.debut().isBefore(bloc.debut()))
                .findFirst()
                .orElse(null);
        Long minutesAvantSuivant = suivant != null
                ? Duration.between(bloc.fin(), suivant.debut()).toMinutes()
                : null;

        // Balance
        boolean avecBalance = balanceAffichable(c);
        LocalDateTime balanceDebut = avecBalance ? c.getHeureBalanceDebut() : null;
        LocalDateTime balanceFin = avecBalance ? c.getHeureBalanceFin() : null;
        String balanceDate = avecBalance
                && !jourFestival(balanceDebut).equals(jourFestival(bloc.debut()))
                ? FormatPlanning.date(balanceDebut.toLocalDate())
                : null;
        Long minutesBalanceAvantConcert = avecBalance
                ? Duration.between(balanceFin, bloc.debut()).toMinutes()
                : null;

        return new PlanningDetail(
                bloc,
                FormatPlanning.date(bloc.debut().toLocalDate()),
                c.getDecibelsMax(),
                Math.max(0, duree - joue),
                progression,
                balanceDebut,
                balanceFin,
                balanceDate,
                minutesBalanceAvantConcert,
                groupe != null ? vide(groupe.getDescription()) : null,
                groupe != null ? origine(groupe) : null,
                groupe != null ? groupe.getAnneeCreation() : null,
                groupe != null ? styles(groupe) : List.of(),
                membres.stream().map(PlanningService::libelleMembre).toList(),
                groupe != null ? vide(groupe.getSiteWeb()) : null,
                groupe != null ? vide(groupe.getEmailContact()) : null,
                groupe != null ? vide(groupe.getTelephoneContact()) : null,
                groupe != null ? vide(groupe.getUrlFicheTechnique()) : null,
                scene != null ? vide(scene.getType()) : null,
                scene != null && scene.getCapacite() > 0 ? scene.getCapacite() : null,
                scene != null && scene.getSuperficie() > 0 ? scene.getSuperficie() : null,
                scene != null ? vide(scene.getUrlPlanTechnique()) : null,
                suivant,
                minutesAvantSuivant,
                notes(c, bloc, suivant, minutesAvantSuivant, balanceDate, avecBalance, membres),
                historique(c, groupe, concertsParGroupe, maintenant)
        );
    }

    /** Points d'attention, du plus important au moins important. */
    private static List<String> notes(Concert c, PlanningBloc bloc, PlanningBloc suivant, Long minutesAvantSuivant,
                                      String balanceDate, boolean avecBalance, List<Artiste> membres) {
        List<String> notes = new ArrayList<>();

        if (bloc.isAnnule()) {
            notes.add("Concert annulé : le créneau est libre.");
        } else if (!bloc.isAttribue()) {
            notes.add("Aucun groupe n'est attribué à ce créneau.");
        }

        if (suivant == null) {
            notes.add("Dernière prestation de la journée sur " + bloc.nomScene() + ".");
        } else if (minutesAvantSuivant < 0) {
            notes.add("⚠ Chevauchement de " + FormatPlanning.duree(-minutesAvantSuivant)
                    + " avec " + suivant.titre() + " sur " + bloc.nomScene() + ".");
        } else if (minutesAvantSuivant < CHANGEMENT_SERRE_MINUTES) {
            notes.add("⚠ Changement de plateau serré : " + FormatPlanning.duree(minutesAvantSuivant)
                    + " seulement avant " + suivant.titre() + ".");
        } else {
            notes.add("Prévoir le changement de plateau après la prestation : "
                    + FormatPlanning.duree(minutesAvantSuivant) + " avant " + suivant.titre() + ".");
        }

        if (c.getDecibelsMax() >= SEUIL_DECIBELS) {
            notes.add("Volume élevé (jusqu'à " + c.getDecibelsMax()
                    + " dB) : prévoir les protections auditives pour les équipes.");
        }

        if (bloc.isPrestation()) {
            if (!avecBalance) {
                notes.add("Aucune balance n'est programmée pour ce concert.");
            } else if (balanceDate != null) {
                notes.add("Balance prévue un autre jour : " + balanceDate + ".");
            }
        }

        for (Artiste a : membres) {
            if (a.getExigencesCatering() != null && !a.getExigencesCatering().isBlank()) {
                notes.add("Catering – " + nomComplet(a) + " : " + a.getExigencesCatering().trim());
            }
        }
        return notes;
    }

    /** Tous les concerts du groupe, dans l'ordre chronologique. */
    private static List<PlanningHistorique> historique(Concert courant, Groupe groupe,
                                                       Map<Long, List<Concert>> concertsParGroupe,
                                                       LocalDateTime maintenant) {
        if (groupe == null) {
            return List.of();
        }
        return concertsParGroupe.getOrDefault(groupe.getId(), List.of()).stream()
                .filter(PlanningService::concertValide)
                .map(c -> new PlanningHistorique(
                        FormatPlanning.dateCourte(jourFestival(c.getDateHeureDebut())),
                        nomScene(c.getScene()),
                        FormatPlanning.horaires(c.getDateHeureDebut(), c.getDateHeureFin()),
                        PlanningBloc.STATUT_ANNULE.equals(c.getStatut())
                                ? PlanningBloc.STATUT_ANNULE
                                : StatutPlanning.calculer(c.getDateHeureDebut(), c.getDateHeureFin(), maintenant).getLibelle(),
                        c.getId().equals(courant.getId())))
                .toList();
    }

    private Map<Long, List<Artiste>> chargerMembres(List<Concert> concerts) {
        Set<Long> groupeIds = concerts.stream()
                .filter(c -> c.getGroupe() != null)
                .map(c -> c.getGroupe().getId())
                .collect(Collectors.toSet());
        if (groupeIds.isEmpty()) {
            return Map.of();
        }
        return artisteRepository.findByGroupeIdIn(groupeIds).stream()
                .collect(Collectors.groupingBy(a -> a.getGroupe().getId()));
    }

    // ------------------------------------------------------------------
    // Petites méthodes d'affichage
    // ------------------------------------------------------------------

    private static String titre(Concert c) {
        if (c.getGroupe() != null && c.getGroupe().getNomGroupe() != null) {
            return c.getGroupe().getNomGroupe();
        }
        if (PlanningBloc.STATUT_ANNULE.equals(c.getStatut())) {
            return "Concert annulé";
        }
        return "Créneau non attribué";
    }

    private static String nomScene(Scene scene) {
        return scene != null && scene.getNom() != null ? scene.getNom() : LIBELLE_SANS_SCENE;
    }

    /** Même règle que groupe/list.html : URL complète, fichier uploadé ou avatar par défaut. */
    private static String logoUrl(Groupe groupe) {
        if (groupe == null || groupe.getUrlLogo() == null || groupe.getUrlLogo().isBlank()) {
            return LOGO_PAR_DEFAUT;
        }
        String logo = groupe.getUrlLogo().trim();
        return logo.startsWith("http") ? logo : DOSSIER_LOGOS + logo;
    }

    private static String origine(Groupe groupe) {
        String texte = java.util.stream.Stream.of(groupe.getVilleOrigine(), groupe.getPaysOrigine())
                .filter(s -> s != null && !s.isBlank())
                .collect(Collectors.joining(", "));
        return texte.isEmpty() ? null : texte;
    }

    private static List<String> styles(Groupe groupe) {
        if (groupe.getStylesDuGroupe() == null) {
            return List.of();
        }
        return groupe.getStylesDuGroupe().stream()
                .map(Style::getLibelle)
                .filter(Objects::nonNull)
                .sorted()
                .toList();
    }

    private static String nomComplet(Artiste a) {
        return (Objects.toString(a.getPrenom(), "") + " " + Objects.toString(a.getNom(), "")).trim();
    }

    /** « Prénom Nom (nom de scène) », sans répéter le nom de scène s'il est identique au prénom. */
    private static String libelleMembre(Artiste a) {
        String nom = nomComplet(a);
        String nomScene = a.getNomScene();
        if (nomScene != null && !nomScene.isBlank() && !nomScene.equalsIgnoreCase(a.getPrenom())) {
            return nom + " (" + nomScene.trim() + ")";
        }
        return nom;
    }

    /** Chaîne vide ou blanche → null (le template n'affiche alors pas la ligne). */
    private static String vide(String texte) {
        return texte == null || texte.isBlank() ? null : texte.trim();
    }

    /** Un concert n'est affichable que si ses horaires sont cohérents. */
    private static boolean concertValide(Concert c) {
        return c.getDateHeureDebut() != null && c.getDateHeureFin() != null
                && c.getDateHeureFin().isAfter(c.getDateHeureDebut());
    }

    /** Une balance n'a de sens que pour un concert maintenu, avec un groupe et des horaires cohérents. */
    private static boolean balanceAffichable(Concert c) {
        return c.getGroupe() != null
                && !PlanningBloc.STATUT_ANNULE.equals(c.getStatut())
                && c.getHeureBalanceDebut() != null && c.getHeureBalanceFin() != null
                && c.getHeureBalanceFin().isAfter(c.getHeureBalanceDebut());
    }

    // ------------------------------------------------------------------
    // Calculs de position et de dates
    // ------------------------------------------------------------------

    /** Position du début d'un bloc, en % (bloqué au bord gauche s'il commence avant la plage). */
    private static double position(LocalDateTime debut, Plage plage) {
        return plage.pourcentage(plusTard(debut, plage.debut()));
    }

    /** Largeur de la partie visible d'un bloc, en % (0 si le bloc est hors de la plage). */
    private static double largeur(LocalDateTime debut, LocalDateTime fin, Plage plage) {
        LocalDateTime debutVisible = plusTard(debut, plage.debut());
        LocalDateTime finVisible = plusTot(fin, plage.fin());
        if (!finVisible.isAfter(debutVisible)) {
            return 0;
        }
        return arrondir(Duration.between(debutVisible, finVisible).toMinutes() * 100.0 / plage.minutes());
    }

    private static LocalDateTime plusTot(LocalDateTime a, LocalDateTime b) {
        if (a == null) return b;
        return a.isBefore(b) ? a : b;
    }

    private static LocalDateTime plusTard(LocalDateTime a, LocalDateTime b) {
        if (a == null) return b;
        return a.isAfter(b) ? a : b;
    }

    /** 18:00 → 18:00 ; 18:20 → 19:00. */
    private static LocalDateTime arrondirHeureSuperieure(LocalDateTime instant) {
        LocalDateTime heure = instant.truncatedTo(ChronoUnit.HOURS);
        return heure.isBefore(instant) ? heure.plusHours(1) : heure;
    }

    /** Arrondi à 2 décimales : suffisant pour un positionnement CSS en %. */
    private static double arrondir(double valeur) {
        return Math.round(valeur * 100.0) / 100.0;
    }
}
