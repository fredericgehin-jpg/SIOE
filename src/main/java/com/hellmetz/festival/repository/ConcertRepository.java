package com.hellmetz.festival.repository;

import com.hellmetz.festival.model.Concert;
import com.hellmetz.festival.model.Edition;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface ConcertRepository extends JpaRepository<Concert, Long> {
    // tous les concerts d'une journée donnée
    List<Concert> findByDateHeureDebutBetween(LocalDateTime debut, LocalDateTime fin);

    // concerts d'une édition (pour la progression)
    List<Concert> findByEdition(Edition edition);

    List<Concert> findAllByOrderByIdAsc();

    List<Concert> findByGroupeId(Long groupeId);

    // trouver des concerts sans groupe ou annulés ou déjà assignés à ce groupe
    @Query("SELECT c FROM Concert c WHERE (c.groupe IS NULL AND (c.statut = 'Non programmé' OR c.statut = 'Annulé')) " +
            "OR (c.groupe.id = :groupeId) " +
            "ORDER BY CASE WHEN c.groupe.id = :groupeId THEN 0 ELSE 1 END ASC, c.dateHeureDebut ASC")
    Page<Concert> findDisponiblesOuAnnulesOuGroupe(@Param("groupeId") Long groupeId, Pageable pageable);

    // troyver un concert qui est anullé ou qui na pas de groupe
    @Query("SELECT c FROM Concert c WHERE c.groupe IS NULL OR c.statut = 'Annulé'")
    Page<Concert> findDisponiblesOuAnnules(Pageable pageable);

    // planning : concerts dont le concert OU la balance chevauche la plage [debut ; fin[
    // (JOIN FETCH : la scène et le groupe sont chargés dans la même requête)
    @Query("SELECT c FROM Concert c " +
            "LEFT JOIN FETCH c.scene " +
            "LEFT JOIN FETCH c.groupe " +
            "WHERE (c.dateHeureDebut < :fin AND c.dateHeureFin > :debut) " +
            "OR (c.heureBalanceDebut < :fin AND c.heureBalanceFin > :debut) " +
            "ORDER BY c.dateHeureDebut ASC")
    List<Concert> findChevauchantPlage(@Param("debut") LocalDateTime debut,
                                       @Param("fin") LocalDateTime fin);

    // planning : tous les concerts d'une liste de groupes (onglet « Historique » de la popup)
    @Query("SELECT c FROM Concert c " +
            "LEFT JOIN FETCH c.scene " +
            "WHERE c.groupe.id IN :groupeIds " +
            "ORDER BY c.dateHeureDebut ASC")
    List<Concert> findByGroupeIds(@Param("groupeIds") Collection<Long> groupeIds);

    // conflits de créneau : concerts de la même scène dont le créneau chevauche [debut ; fin],
    // hors concert exclu (le concert qu'on est en train de modifier)
    @Query("SELECT c FROM Concert c WHERE c.scene.id = :sceneId AND c.id <> :concertId " +
            "AND c.dateHeureDebut < :fin AND c.dateHeureFin > :debut " +
            "ORDER BY c.dateHeureDebut ASC")
    List<Concert> findChevauchements(@Param("sceneId") Long sceneId,
                                     @Param("concertId") Long concertId,
                                     @Param("debut") LocalDateTime debut,
                                     @Param("fin") LocalDateTime fin);

}
