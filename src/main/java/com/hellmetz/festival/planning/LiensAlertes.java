package com.hellmetz.festival.planning;

import com.hellmetz.festival.model.TypeAlerte;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.LocalDate;

/**
 * Construit les liens des filtres de l'onglet « Alertes ».
 * Le jour du planning n'est ajouté que s'il a été choisi : l'adresse reste propre
 * (pas de « jour= » vide) et l'onglet Alertes garde le jour affiché.
 */
public record LiensAlertes(LocalDate jour) {

    /** Exemple : /planning?onglet=alertes&type=PROPRETE&statut=OUVERTES */
    public String filtre(TypeAlerte type, FiltreStatut statut) {
        UriComponentsBuilder url = UriComponentsBuilder.fromPath("/planning")
                .queryParam("onglet", "alertes");
        if (jour != null) {
            url.queryParam("jour", jour);
        }
        if (type != null) {
            url.queryParam("type", type.name());
        }
        url.queryParam("statut", statut.name());
        return url.build().toUriString();
    }
}
