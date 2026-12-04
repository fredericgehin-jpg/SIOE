package com.hellmetz.festival.repository;

import com.hellmetz.festival.model.Alerte;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AlerteRepository extends JpaRepository<Alerte, Long> {

    // toutes les alertes, avec leur auteur et la personne qui les a réglées (une seule requête)
    @Query("SELECT a FROM Alerte a LEFT JOIN FETCH a.auteur LEFT JOIN FETCH a.resoluePar")
    List<Alerte> findAllAvecUtilisateurs();

    // nombre d'alertes encore ouvertes (compteur de l'onglet « Alertes »)
    long countByResolueFalse();
}
