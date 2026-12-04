/*
 * Page « Planning » : interactions côté navigateur.
 *  - popup de détail au clic sur un concert (avec ses onglets) ;
 *  - choix de la vue : planning, liste ou compacte (mémorisé dans le navigateur) ;
 *  - plein écran ;
 *  - défilement automatique jusqu'à l'heure actuelle ;
 *  - onglets « Planning du concert » / « Alertes » ;
 *  - actualisation automatique chaque minute pendant la journée en cours.
 * Aucune donnée n'est chargée ici : tout est déjà dans la page générée par Thymeleaf.
 */
(function () {
    'use strict';

    const page = document.getElementById('pl-page');
    if (!page) {
        return;
    }

    const popup = document.getElementById('pl-popup');
    const contenuPopup = document.getElementById('pl-popup-contenu');
    const carte = document.getElementById('pl-planning');
    const gantt = page.querySelector('.pl-gantt');
    const zoneDefilement = page.querySelector('.pl-defilement');
    const CLE_VUE = 'planning-vue';
    const DELAI_ACTUALISATION = 60 * 1000;

    // ------------------------------------------------------------------
    // Popup de détail
    // ------------------------------------------------------------------

    function ouvrirPopup(concertId, onglet) {
        const modele = document.getElementById('pl-detail-' + concertId);
        if (!modele) {
            return;
        }
        contenuPopup.replaceChildren(modele.content.cloneNode(true));
        afficherOnglet(onglet || 'details');
        if (!popup.open) {
            popup.showModal();
        }
    }

    function afficherOnglet(nom) {
        const onglets = contenuPopup.querySelectorAll('[role="tab"]');
        if (!contenuPopup.querySelector('[role="tab"][data-onglet="' + nom + '"]')) {
            nom = 'details';
        }
        onglets.forEach(function (bouton) {
            const actif = bouton.dataset.onglet === nom;
            bouton.setAttribute('aria-selected', actif ? 'true' : 'false');
            bouton.tabIndex = actif ? 0 : -1;
        });
        contenuPopup.querySelectorAll('.pl-onglet').forEach(function (panneau) {
            panneau.hidden = panneau.dataset.onglet !== nom;
        });
    }

    // « Voir sur le planning » : ferme la popup et met le bloc en évidence
    function montrerBloc(concertId) {
        popup.close();
        choisirVue('planning');
        const bloc = page.querySelector('.pl-bloc[data-concert-id="' + concertId + '"][data-onglet="details"]')
            || page.querySelector('.pl-bloc[data-concert-id="' + concertId + '"]');
        if (!bloc) {
            return;
        }
        bloc.scrollIntoView({behavior: 'smooth', block: 'center', inline: 'center'});
        bloc.classList.remove('pl-bloc--surligne');
        void bloc.offsetWidth; // relance l'animation si on clique deux fois
        bloc.classList.add('pl-bloc--surligne');
        bloc.focus({preventScroll: true});
    }

    page.addEventListener('click', function (evenement) {
        const cible = evenement.target;

        // Dans la popup : onglets, fermeture, « Voir sur le planning »
        if (popup.contains(cible)) {
            const onglet = cible.closest('[role="tab"]');
            if (onglet) {
                afficherOnglet(onglet.dataset.onglet);
                return;
            }
            if (cible.closest('[data-fermer]')) {
                popup.close();
                return;
            }
            const voir = cible.closest('[data-voir-bloc]');
            if (voir) {
                montrerBloc(voir.dataset.voirBloc);
                return;
            }
            // clic sur le fond assombri (en dehors du cadre de la popup)
            if (cible === popup) {
                popup.close();
            }
            return;
        }

        // Ailleurs : tout élément portant data-concert-id ouvre la popup
        const declencheur = cible.closest('[data-concert-id]');
        if (declencheur) {
            ouvrirPopup(declencheur.dataset.concertId, declencheur.dataset.onglet);
            return;
        }

        // Vue liste : un clic sur la ligne entière ouvre aussi le détail
        const ligne = cible.closest('.pl-table tbody tr');
        if (ligne) {
            const bouton = ligne.querySelector('[data-concert-id]');
            if (bouton) {
                ouvrirPopup(bouton.dataset.concertId, bouton.dataset.onglet);
            }
        }
    });

    // Flèches gauche / droite pour passer d'un onglet à l'autre
    popup.addEventListener('keydown', function (evenement) {
        const onglet = evenement.target.closest('[role="tab"]');
        if (!onglet || (evenement.key !== 'ArrowRight' && evenement.key !== 'ArrowLeft')) {
            return;
        }
        const onglets = Array.from(contenuPopup.querySelectorAll('[role="tab"]'));
        const decalage = evenement.key === 'ArrowRight' ? 1 : -1;
        const suivant = onglets[(onglets.indexOf(onglet) + decalage + onglets.length) % onglets.length];
        afficherOnglet(suivant.dataset.onglet);
        suivant.focus();
        evenement.preventDefault();
    });

    // ------------------------------------------------------------------
    // Vues : planning / liste / compacte
    // ------------------------------------------------------------------

    function choisirVue(vue) {
        if (['planning', 'liste', 'compacte'].indexOf(vue) === -1) {
            vue = 'planning';
        }
        page.querySelectorAll('.pl-vue[data-vue]').forEach(function (bouton) {
            const actif = bouton.dataset.vue === vue;
            bouton.classList.toggle('actif', actif);
            bouton.setAttribute('aria-pressed', actif ? 'true' : 'false');
        });
        page.querySelector('[data-panneau="planning"]').hidden = vue === 'liste';
        page.querySelector('[data-panneau="liste"]').hidden = vue !== 'liste';
        if (gantt) {
            gantt.classList.toggle('pl-gantt--compacte', vue === 'compacte');
        }
        try {
            localStorage.setItem(CLE_VUE, vue);
        } catch (e) {
            // stockage indisponible (navigation privée…) : on ne mémorise pas
        }
    }

    page.querySelectorAll('.pl-vue[data-vue]').forEach(function (bouton) {
        bouton.addEventListener('click', function () {
            choisirVue(bouton.dataset.vue);
            defilerVersMaintenant();
        });
    });

    let vueMemorisee = 'planning';
    try {
        vueMemorisee = localStorage.getItem(CLE_VUE) || 'planning';
    } catch (e) {
        vueMemorisee = 'planning';
    }
    choisirVue(vueMemorisee);

    // ------------------------------------------------------------------
    // Plein écran
    // ------------------------------------------------------------------

    const boutonPleinEcran = document.getElementById('pl-plein-ecran');
    if (boutonPleinEcran && carte) {
        if (!document.fullscreenEnabled) {
            boutonPleinEcran.hidden = true;
        }
        boutonPleinEcran.addEventListener('click', function () {
            if (document.fullscreenElement) {
                document.exitFullscreen();
            } else {
                carte.requestFullscreen().catch(function () {
                    // refus du navigateur : on reste en affichage normal
                });
            }
        });
        document.addEventListener('fullscreenchange', function () {
            const plein = document.fullscreenElement === carte;
            const icone = boutonPleinEcran.querySelector('.bi');
            icone.classList.toggle('bi-arrows-fullscreen', !plein);
            icone.classList.toggle('bi-fullscreen-exit', plein);
            boutonPleinEcran.setAttribute('aria-label', plein ? 'Quitter le plein écran' : 'Afficher le planning en plein écran');
            boutonPleinEcran.title = plein ? 'Quitter le plein écran' : 'Plein écran';
        });
    }

    // ------------------------------------------------------------------
    // Défilement jusqu'à l'heure actuelle
    // ------------------------------------------------------------------

    function defilerVersMaintenant() {
        const repere = page.querySelector('.pl-maintenant');
        if (!repere || !zoneDefilement || zoneDefilement.scrollWidth <= zoneDefilement.clientWidth) {
            return;
        }
        const position = repere.getBoundingClientRect().left
            - zoneDefilement.getBoundingClientRect().left
            + zoneDefilement.scrollLeft;
        // l'heure actuelle est placée au tiers de la zone visible
        zoneDefilement.scrollLeft = Math.max(0, position - zoneDefilement.clientWidth / 3);
    }

    defilerVersMaintenant();

    // ------------------------------------------------------------------
    // Onglets « Planning du concert » / « Alertes »
    // ------------------------------------------------------------------

    const ongletsPrincipaux = Array.from(page.querySelectorAll('[data-onglet-principal]'));

    function afficherOngletPrincipal(nom) {
        ongletsPrincipaux.forEach(function (bouton) {
            const actif = bouton.dataset.ongletPrincipal === nom;
            bouton.classList.toggle('actif', actif);
            bouton.setAttribute('aria-selected', actif ? 'true' : 'false');
            bouton.tabIndex = actif ? 0 : -1;
        });
        page.querySelectorAll('[data-panneau-principal]').forEach(function (panneau) {
            panneau.hidden = panneau.dataset.panneauPrincipal !== nom;
        });
        // boutons des vues et du plein écran : uniquement pour le planning
        page.querySelectorAll('[data-outils-onglet]').forEach(function (outils) {
            outils.hidden = outils.dataset.outilsOnglet !== nom;
        });
        // l'onglet est gardé dans l'adresse : l'actualisation automatique reste sur le même onglet
        const url = new URL(window.location.href);
        url.searchParams.set('onglet', nom);
        window.history.replaceState(null, '', url);
        if (nom === 'planning') {
            defilerVersMaintenant();
        }
    }

    ongletsPrincipaux.forEach(function (bouton) {
        bouton.addEventListener('click', function () {
            afficherOngletPrincipal(bouton.dataset.ongletPrincipal);
        });
        // flèches gauche / droite pour passer d'un onglet à l'autre
        bouton.addEventListener('keydown', function (evenement) {
            if (evenement.key !== 'ArrowRight' && evenement.key !== 'ArrowLeft') {
                return;
            }
            const decalage = evenement.key === 'ArrowRight' ? 1 : -1;
            const index = (ongletsPrincipaux.indexOf(bouton) + decalage + ongletsPrincipaux.length) % ongletsPrincipaux.length;
            afficherOngletPrincipal(ongletsPrincipaux[index].dataset.ongletPrincipal);
            ongletsPrincipaux[index].focus();
            evenement.preventDefault();
        });
        // seul l'onglet actif est atteignable avec Tab (les flèches servent à changer d'onglet)
        bouton.tabIndex = bouton.classList.contains('actif') ? 0 : -1;
    });

    // ------------------------------------------------------------------
    // Actualisation automatique (journée en cours uniquement)
    // ------------------------------------------------------------------

    if (page.dataset.direct === 'true') {
        setInterval(function () {
            // on n'interrompt pas l'utilisateur pendant qu'il lit une popup ou que l'onglet est caché
            if (!popup.open && document.visibilityState === 'visible') {
                window.location.reload();
            }
        }, DELAI_ACTUALISATION);
    }
})();
