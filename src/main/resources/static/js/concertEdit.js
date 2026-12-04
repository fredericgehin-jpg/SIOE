/* =====================================================================
   concertEdit.js — formulaire concert, mise en page « deux colonnes »

   À l'écran : un champ « Jour » + 4 champs heure (balance début/fin,
   concert début/fin). Le contrôleur, lui, attend toujours 4 LocalDateTime :
   ce script remplit les 4 champs cachés dateHeureDebut, dateHeureFin,
   heureBalanceDebut et heureBalanceFin au format « 2026-11-30T14:00 ».

   Passage de minuit : chaque heure est placée le jour le plus proche
   de l'heure qui lui sert de repère.
     - fin du concert      : le jour même ou le lendemain du début ;
     - fin de la balance   : la veille ou le jour même du début du concert ;
     - début de la balance : la veille ou le jour même de la fin de balance.
   Ex. : concert 23:30 → 01:00 = fin le lendemain ;
         concert à 00:30, balance 23:45 → 00:15 = balance commencée la veille.

   Balance automatique : sa durée vient de la page Paramètres
   (Programmation › Temps de balance), transmise par le contrôleur dans
   l'attribut data-temps-balance du formulaire. Quand on saisit l'heure de
   début du concert, la balance est recalculée : [début − durée ; début].
   Elle reste modifiable à la main (bouton « Recalculer » pour revenir au calcul).
   ===================================================================== */

const MINUTES_PAR_JOUR = 24 * 60;

/* ---------- Fonctions de calcul (sans DOM, testables seules) ---------- */

/** « 2026-11-30 » + « 14:00 » → minutes depuis 1970 (en UTC : pas de souci d'heure d'été). */
function versMinutes(jour, heure) {
  const [a, mo, j] = jour.split('-').map(Number);
  const [h, mi] = heure.split(':').map(Number);
  return Date.UTC(a, mo - 1, j, h, mi) / 60000;
}

/** minutes depuis 1970 → « 2026-11-30T14:00 » (format des champs datetime-local). */
function versTexteDateHeure(minutes) {
  const d = new Date(minutes * 60000);
  const p = n => String(n).padStart(2, '0');
  return d.getUTCFullYear() + '-' + p(d.getUTCMonth() + 1) + '-' + p(d.getUTCDate())
      + 'T' + p(d.getUTCHours()) + ':' + p(d.getUTCMinutes());
}

/** Place « heure » le jour (parmi les décalages proposés) le plus proche du repère. */
function placerPresDe(jour, heure, repere, decalages) {
  const base = versMinutes(jour, heure);
  let meilleur = base;
  decalages.forEach(function (dj) {
    const candidat = base + dj * MINUTES_PAR_JOUR;
    if (Math.abs(candidat - repere) < Math.abs(meilleur - repere)) {
      meilleur = candidat;
    }
  });
  return meilleur;
}

/**
 * Calcule les 4 dates à envoyer à partir du jour et des 4 heures saisies.
 * h = { balanceDebut, balanceFin, concertDebut, concertFin } (« HH:mm » ou '').
 * Retourne les 4 valeurs au format datetime-local ('' si non saisie).
 */
function calculerDates(jour, h) {
  const res = { dateHeureDebut: '', dateHeureFin: '', heureBalanceDebut: '', heureBalanceFin: '' };
  if (!jour) {
    return res;
  }
  const minutes = {};
  if (h.concertDebut) {
    minutes.concertDebut = versMinutes(jour, h.concertDebut);
  }
  if (h.concertFin) {
    minutes.concertFin = minutes.concertDebut !== undefined
        ? placerPresDe(jour, h.concertFin, minutes.concertDebut, [0, 1])
        : versMinutes(jour, h.concertFin);
  }
  if (h.balanceFin) {
    minutes.balanceFin = minutes.concertDebut !== undefined
        ? placerPresDe(jour, h.balanceFin, minutes.concertDebut, [-1, 0])
        : versMinutes(jour, h.balanceFin);
  }
  if (h.balanceDebut) {
    const repere = minutes.balanceFin !== undefined ? minutes.balanceFin : minutes.concertDebut;
    minutes.balanceDebut = repere !== undefined
        ? placerPresDe(jour, h.balanceDebut, repere, [-1, 0])
        : versMinutes(jour, h.balanceDebut);
  }
  if (minutes.concertDebut !== undefined) res.dateHeureDebut = versTexteDateHeure(minutes.concertDebut);
  if (minutes.concertFin !== undefined) res.dateHeureFin = versTexteDateHeure(minutes.concertFin);
  if (minutes.balanceDebut !== undefined) res.heureBalanceDebut = versTexteDateHeure(minutes.balanceDebut);
  if (minutes.balanceFin !== undefined) res.heureBalanceFin = versTexteDateHeure(minutes.balanceFin);
  return res;
}

/** Mêmes règles que ConcertService.validerDates (le serveur revalide de toute façon). */
function verifierDates(d) {
  const erreurs = [];
  if (d.dateHeureDebut && d.dateHeureFin && d.dateHeureFin <= d.dateHeureDebut) {
    erreurs.push('La fin du concert doit être après son début.');
  }
  if (d.heureBalanceDebut && d.heureBalanceFin && d.heureBalanceFin <= d.heureBalanceDebut) {
    erreurs.push('La fin de la balance doit être après son début.');
  }
  if (d.dateHeureDebut && d.heureBalanceDebut && d.heureBalanceDebut >= d.dateHeureDebut) {
    erreurs.push('La balance doit commencer avant le début du concert.');
  }
  if (d.dateHeureDebut && d.heureBalanceFin && d.heureBalanceFin > d.dateHeureDebut) {
    erreurs.push('La balance doit se terminer au plus tard au début du concert.');
  }
  return erreurs;
}

/** Nombre de minutes entre deux valeurs datetime-local (null si l'une manque). */
function ecartMinutes(debut, fin) {
  if (!debut || !fin) return null;
  return versMinutes(fin.substring(0, 10), fin.substring(11))
      - versMinutes(debut.substring(0, 10), debut.substring(11));
}

/** Heure « HH:mm » décalée de n minutes, en restant sur 24 h (ex. « 00:15 » − 45 → « 23:30 »). */
function decalerHeure(heure, minutes) {
  const [h, m] = heure.split(':').map(Number);
  const total = ((h * 60 + m + minutes) % MINUTES_PAR_JOUR + MINUTES_PAR_JOUR) % MINUTES_PAR_JOUR;
  return String(Math.floor(total / 60)).padStart(2, '0') + ':' + String(total % 60).padStart(2, '0');
}

/** Créneau de balance [début − durée ; début] pour une heure de début de concert « HH:mm ». */
function calculerBalance(heureDebutConcert, tempsBalance) {
  return { debut: decalerHeure(heureDebutConcert, -tempsBalance), fin: heureDebutConcert };
}

/** Durée entre deux valeurs datetime-local : « 45 min », « 1 h 30 », ou '' . */
function formaterDuree(debut, fin) {
  const minutes = ecartMinutes(debut, fin);
  if (!minutes || minutes <= 0) return '';
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  if (h === 0) return m + ' min';
  return h + ' h ' + String(m).padStart(2, '0');
}

/* ---------- Comportement de la page ---------- */

if (typeof document !== 'undefined') {
  initialiserFormulaireConcert();
}

function initialiserFormulaireConcert() {
  const form = document.getElementById('form-concert');
  if (!form) return;

  const $ = id => document.getElementById(id);
  const champsCaches = ['dateHeureDebut', 'dateHeureFin', 'heureBalanceDebut', 'heureBalanceFin'];
  const champsHeure = {
    balanceDebut: $('ce-balance-debut'),
    balanceFin: $('ce-balance-fin'),
    concertDebut: $('ce-concert-debut'),
    concertFin: $('ce-concert-fin')
  };
  const jour = $('ce-jour');
  const tempsBalance = parseInt(form.dataset.tempsBalance, 10) > 0
      ? parseInt(form.dataset.tempsBalance, 10) : 45;

  /* 1. Au chargement : on découpe les 4 dates reçues du serveur en jour + heures */
  function chargerDepuisChampsCaches() {
    const valeurs = {
      concertDebut: $('dateHeureDebut').value,
      concertFin: $('dateHeureFin').value,
      balanceDebut: $('heureBalanceDebut').value,
      balanceFin: $('heureBalanceFin').value
    };
    // Le jour est celui du début du concert (à défaut, celui de la première date connue)
    const reference = valeurs.concertDebut || valeurs.balanceFin || valeurs.balanceDebut || valeurs.concertFin;
    jour.value = reference ? reference.substring(0, 10) : '';
    Object.keys(champsHeure).forEach(function (cle) {
      champsHeure[cle].value = valeurs[cle] ? valeurs[cle].substring(11, 16) : '';
    });
  }

  /* 2. À chaque saisie : on recalcule les champs cachés, les durées, la frise et le statut */
  function synchroniser() {
    const heures = {};
    Object.keys(champsHeure).forEach(cle => { heures[cle] = champsHeure[cle].value; });
    const dates = calculerDates(jour.value, heures);
    champsCaches.forEach(id => { $(id).value = dates[id]; });

    const dureeBalance = formaterDuree(dates.heureBalanceDebut, dates.heureBalanceFin);
    const dureeConcert = formaterDuree(dates.dateHeureDebut, dates.dateHeureFin);
    // La durée de balance s'affiche en orange si elle diffère du paramètre
    const minutesBalance = ecartMinutes(dates.heureBalanceDebut, dates.heureBalanceFin);
    const ecartParametre = minutesBalance > 0 && minutesBalance !== tempsBalance;
    const spanBalance = $('ce-duree-balance');
    spanBalance.textContent = dureeBalance
        ? '· ' + dureeBalance + (ecartParametre ? ' ⚠ paramètre : ' + tempsBalance + ' min' : '')
        : '';
    spanBalance.classList.toggle('ce-ecart', ecartParametre);
    $('ce-duree-concert').textContent = dureeConcert ? '· ' + dureeConcert : '';

    majStatut(dates);
    majFrise(dates);
    return dates;
  }

  function majStatut(dates) {
    const statut = $('ce-statut');
    const toutesVides = champsCaches.every(id => !dates[id]);
    if (toutesVides) {
      statut.classList.add('d-none');
      return;
    }
    const erreurs = verifierDates(dates);
    statut.classList.remove('d-none', 'ce-statut--ok', 'ce-statut--alerte');
    if (erreurs.length === 0) {
      statut.classList.add('ce-statut--ok');
      statut.textContent = '✓ Horaires cohérents';
    } else {
      statut.classList.add('ce-statut--alerte');
      statut.textContent = '⚠ ' + erreurs[0];
    }
  }

  /* Frise : balance + concert sur une échelle en heures pleines (au moins 2 h) */
  function majFrise(d) {
    const zone = $('ce-frise-zone');
    if (!d.dateHeureDebut || !d.dateHeureFin || d.dateHeureFin <= d.dateHeureDebut) {
      zone.classList.add('d-none');
      return;
    }
    const enMinutes = v => versMinutes(v.substring(0, 10), v.substring(11));
    const concertDebut = enMinutes(d.dateHeureDebut);
    const concertFin = enMinutes(d.dateHeureFin);
    const balanceOk = d.heureBalanceDebut && d.heureBalanceFin && d.heureBalanceFin > d.heureBalanceDebut;
    const balanceDebut = balanceOk ? enMinutes(d.heureBalanceDebut) : null;
    const balanceFin = balanceOk ? enMinutes(d.heureBalanceFin) : null;

    let debut = Math.floor(Math.min(concertDebut, balanceOk ? balanceDebut : concertDebut) / 60) * 60;
    let fin = Math.ceil(concertFin / 60) * 60;
    if (fin - debut < 120) fin = debut + 120;
    const largeur = fin - debut;
    const pourcent = m => ((m - debut) / largeur * 100) + '%';

    const barreConcert = $('ce-frise-concert');
    barreConcert.style.left = pourcent(concertDebut);
    barreConcert.style.width = ((concertFin - concertDebut) / largeur * 100) + '%';
    barreConcert.textContent = nomGroupeChoisi() || 'Concert';

    const barreBalance = $('ce-frise-balance');
    barreBalance.classList.toggle('d-none', !balanceOk);
    if (balanceOk) {
      barreBalance.style.left = pourcent(balanceDebut);
      barreBalance.style.width = ((balanceFin - balanceDebut) / largeur * 100) + '%';
      barreBalance.title = 'Balance ' + d.heureBalanceDebut.substring(11) + ' → ' + d.heureBalanceFin.substring(11);
    }

    // Graduations : toutes les heures, ou toutes les 2 h si la frise est longue
    const pas = largeur > 8 * 60 ? 120 : 60;
    const graduations = $('ce-graduations');
    graduations.textContent = '';
    for (let m = debut; m <= fin; m += pas) {
      const span = document.createElement('span');
      span.style.left = pourcent(m);
      span.textContent = String(Math.floor(m / 60) % 24).padStart(2, '0') + ':00';
      graduations.appendChild(span);
    }
    zone.classList.remove('d-none');
  }

  /* Balance automatique à partir de l'heure de début du concert */
  function recalculerBalance() {
    if (!champsHeure.concertDebut.value) return;
    const balance = calculerBalance(champsHeure.concertDebut.value, tempsBalance);
    champsHeure.balanceDebut.value = balance.debut;
    champsHeure.balanceFin.value = balance.fin;
    synchroniser();
  }

  function balanceVide() {
    return !champsHeure.balanceDebut.value && !champsHeure.balanceFin.value;
  }

  /* 3. Bornes du champ Jour : dates de l'édition choisie, sinon dates des Paramètres */
  function majBornes(corrigerValeur) {
    const sel = $('edition');
    const opt = sel.options[sel.selectedIndex];
    let min = (form.dataset.defautMin || '').substring(0, 10);
    let max = (form.dataset.defautMax || '').substring(0, 10);
    if (opt && opt.dataset.debut && opt.dataset.fin) {
      min = opt.dataset.debut;
      max = opt.dataset.fin;
    }
    if (min) { jour.min = min; } else { jour.removeAttribute('min'); }
    if (max) { jour.max = max; } else { jour.removeAttribute('max'); }

    // Changement d'édition : jour hors bornes → premier jour, concert à 18:00 par défaut
    if (corrigerValeur && min && (!jour.value || jour.value < min || jour.value > max)) {
      jour.value = min;
      if (!champsHeure.concertDebut.value) champsHeure.concertDebut.value = '18:00';
      if (balanceVide()) recalculerBalance();
    }
    synchroniser();
  }

  /* 4. Colonne de droite : carte du groupe choisi + recherche */
  const radios = Array.from(form.querySelectorAll('input[name="groupeId"]'));
  const idInitial = form.dataset.groupeInitial || '';
  const nomInitial = form.dataset.groupeInitialNom || '';

  function optionChoisie() {
    const radio = radios.find(r => r.checked);
    return radio ? radio.closest('.ce-option-groupe') : null;
  }

  function nomGroupeChoisi() {
    const option = optionChoisie();
    return option && option.dataset.nom ? option.dataset.nom : '';
  }

  function majCarteGroupe() {
    const option = optionChoisie();
    const avecGroupe = option && option.dataset.nom;
    $('ce-carte-groupe').classList.toggle('d-none', !avecGroupe);
    $('ce-carte-vide').classList.toggle('d-none', !!avecGroupe);
    if (avecGroupe) {
      $('ce-carte-nom').textContent = option.dataset.nom;
      $('ce-carte-infos').textContent = option.dataset.infos || '';
      $('ce-carte-desc').textContent = option.dataset.description || '';
      $('ce-carte-logo').src = option.dataset.logo;
    }
    const valeur = radios.find(r => r.checked)?.value || '';
    const estActuel = idInitial !== '' && valeur === idInitial;
    $('ce-badge-actuel').classList.toggle('d-none', !estActuel);
    const remplace = $('ce-badge-remplace');
    const changement = idInitial !== '' && valeur !== idInitial;
    remplace.classList.toggle('d-none', !changement);
    remplace.textContent = changement ? 'Remplace ' + nomInitial : '';
    synchroniser(); // le nom du groupe apparaît dans la frise
  }

  function filtrerGroupes() {
    const saisie = $('rechercheGroupe').value.trim().toLowerCase();
    let visibles = 0;
    form.querySelectorAll('.ce-option-groupe').forEach(function (option) {
      if (option.dataset.toujoursVisible) return;
      const ok = !saisie || (option.dataset.recherche || '').includes(saisie);
      option.classList.toggle('d-none', !ok);
      if (ok) visibles++;
    });
    $('ce-aucun-resultat').classList.toggle('d-none', visibles > 0);
    $('ce-compteur').textContent = visibles + (visibles > 1 ? ' groupes' : ' groupe');
  }

  /* 5. Envoi : contrôle de cohérence affiché dans la page (plus d'alert()) */
  form.addEventListener('submit', function (e) {
    const erreurs = verifierDates(synchroniser());
    const alerte = $('ce-alerte-js');
    if (erreurs.length > 0) {
      e.preventDefault();
      alerte.innerHTML = '';
      const ul = document.createElement('ul');
      ul.className = 'mb-0';
      erreurs.forEach(function (texte) {
        const li = document.createElement('li');
        li.textContent = texte;
        ul.appendChild(li);
      });
      alerte.appendChild(ul);
      alerte.classList.remove('d-none');
      alerte.focus();
      alerte.scrollIntoView({ behavior: 'smooth', block: 'center' });
    } else {
      alerte.classList.add('d-none');
    }
  });

  /* 6. Scène obligatoire : message lisible quand le navigateur bloque l'envoi
        (la bulle native du « required » ne s'affiche pas toujours) */
  const scene = $('scene');
  scene.addEventListener('invalid', function () {
    scene.classList.add('is-invalid');
    scene.scrollIntoView({ behavior: 'smooth', block: 'center' });
  });
  scene.addEventListener('change', function () {
    if (scene.value) scene.classList.remove('is-invalid');
  });

  /* Branchement des événements */
  [jour].concat(Object.values(champsHeure)).forEach(champ => champ.addEventListener('input', synchroniser));
  champsHeure.concertDebut.addEventListener('input', recalculerBalance);
  $('btn-recalcul').addEventListener('click', recalculerBalance);
  $('edition').addEventListener('change', () => majBornes(true));
  radios.forEach(r => r.addEventListener('change', majCarteGroupe));
  $('rechercheGroupe').addEventListener('input', filtrerGroupes);

  chargerDepuisChampsCaches();
  // Nouveau concert (ou balance jamais saisie) : on propose tout de suite la balance paramétrée
  if (balanceVide()) recalculerBalance();
  majBornes(false);
  majCarteGroupe();
  filtrerGroupes();
}

/* Pour les tests unitaires sous Node (sans effet dans le navigateur) */
if (typeof module !== 'undefined') {
  module.exports = { calculerDates, verifierDates, formaterDuree, calculerBalance };
}
