# Rapport d'audit de sécurité — HellMetz Festival (exploitation dynamique)

- **Date** : 2026-12-04
- **Commit audité** : `a62e825` (branche `main`)
- **Mode** : `dynamique` (instance locale lancée + revue de code) — périmètre : dépôt + `https://localhost:8443` (base PostgreSQL de test jetable)
- **Auditeur** : Claude, skill `audit-securite` (posture d'attaquant, périmètre local autorisé)

> **Ce rapport complète** `RAPPORT-2026-12-04.md` (revue de code seule). Ici, les failles ont été
> **réellement exploitées** sur une instance locale : une application compilée (`web-hellmetz.war`),
> une base PostgreSQL de test avec 4 comptes (`admin`, `orga`, `bene`, `rh`, mot de passe de test
> `Test1234!`). Les requêtes et réponses réelles sont citées. Aucune donnée de production n'a été
> touchée ; la base de test a été détruite après l'audit ; aucun fichier du dépôt n'a été modifié.

## 1. Synthèse

| Sévérité | Nombre |
|---|---|
| Critique | 2 |
| Élevée | 3 |
| Moyenne | 3 |
| Faible | 3 |
| Info | 1 |

**Ce que le pirate obtient (prouvé en local, pas seulement supposé) :**

1. **Prise de contrôle totale en un POST** — avec un simple compte bénévole, j'ai créé le compte
   ADMIN `pirate`, je m'y suis connecté et j'ai obtenu l'accès complet au back-office `/festival/**`
   (HTTP 200). *(VULN-01, confirmée exploitée.)*
2. **Destruction du compte admin** — en ajoutant `id=1` au même formulaire, j'ai **écrasé** le
   compte administrateur n°1 (identifiant, e-mail, mot de passe, rôle remplacés par les miens).
   *(VULN-02, confirmée exploitée.)*
3. **XSS stockée exécutée dans la session de l'admin** — en tant que bénévole, j'ai envoyé comme
   « photo de profil » un fichier HTML ; quand l'admin ouvre ma photo, le serveur la renvoie en
   `text/html` et mon JavaScript s'exécute sur le domaine de l'application. *(VULN-04, confirmée
   exploitée.)*

## 2. Surface d'attaque — matrice route × rôle (observée en direct)

Réponses HTTP réelles. `302` sur une route protégée = redirection vers `/login` (non authentifié) ;
`403` = accès refusé ; `200`/`302 (succès)` = action exécutée. Les cases **en gras** sont des
écarts entre le rôle attendu et le rôle constaté.

| Route | anon | bene | rh | orga | admin | Attendu | Verdict |
|---|---|---|---|---|---|---|---|
| `GET /dashboard` | 302 | 200 | 200 | 200 | 200 | connecté | OK |
| **`GET /register`** | 302 | **200** | **200** | **200** | 200 | ADMIN | **KO (VULN-01)** |
| `GET /festival/utilisateurs/liste` | 302 | 403 | 403 | 403 | 200 | ADMIN | OK |
| `GET /festival/utilisateurs/photo/{id}` | 302 | 403 | 403 | 403 | 200 | ADMIN | OK (accès) |
| `GET /artistes|groupes|scenes|concerts/liste` | 302 | 200 | 200 | 200 | 200 | connecté | OK |
| `GET /*/ajouter` | 302 | 403 | 403 | 200 | 200 | ADMIN/ORGA | OK |
| `GET /parametres/liste` | 302 | 403 | 403 | 200 | 200 | ADMIN/ORGA | OK |
| **`POST /editions/{id}/activer`** | 302 | **302 succès** | — | 302 | 302 | ADMIN/ORGA | **KO (VULN-03)** |
| **`POST /editions/{id}/supprimer`** | 302 | **302 succès** | — | 302 | 302 | ADMIN | **KO (VULN-03)** |
| **`POST /groupes/{id}/concerts`** | 302 | **302 succès** | — | 302 | 302 | ADMIN/ORGA | **KO (VULN-03)** |
| **`GET /uploads/scenes_plans/mainstage2.pdf`** | 302 | **200** | **200** | 200 | 200 | ADMIN/ORGA | **KO (VULN-06)** |
| `GET /scenes/uploads/mainstage2.pdf` | 302 | 403 | 403 | 200 | 200 | ADMIN/ORGA | OK |
| **`GET /*/delete/{id}`** | 302 | 403 | 403 | 403 | **302 traité** | ADMIN (POST) | **KO (VULN-07)** |
| `GET /parametres/logo` | **200** | 200 | 200 | 200 | 200 | public (voulu) | KO contenu (VULN-05) |

Contrôle d'accès **correctement** appliqué : tout `/festival/**` (403 hors admin), `/parametres/liste`,
`/*/ajouter`, `/scenes/uploads/**`. Les variantes de contournement de motif testées
(`/SCENES/uploads/…`, `//`, `;x=1`, slash final) renvoient 404/400, **pas** de contournement de casse
ou de normalisation.

## 3. Vulnérabilités (exploitées en local)

### VULN-01 — Création d'un compte ADMIN par n'importe quel utilisateur connecté
- **Sévérité** : **Critique** (impact : contrôle total du back-office / exploitation : un POST)
- **Catégorie** : OWASP A01 — CWE-862, CWE-269
- **Localisation** : `config/SecurityConfig.java:37-73` (aucune règle pour `/register` → `anyRequest().authenticated()`) ; `controller/UtilisateurController.java:92-111` (rôle lu depuis `idRole` sans contrôle de l'appelant).
- **Statut** : **Confirmée (exploitée en local)**.
- **Scénario** : « Bénévole, j'ouvre `/register` (HTTP 200), je choisis le rôle ADMIN, je crée `pirate`, je me reconnecte : j'ai tout le back-office. »
- **Preuve** (déroulé réel) :
  ```
  Avant : utilisateurs = admin(1), orga(2), bene(3), rh(4)
  [bene] POST /register  identifiant=pirate idRole=1(ADMIN)  -> 302 /login?success=created
  Après : utilisateur pirate(5) créé
  [pirate / Test1234!] login ok ; GET /festival/utilisateurs/liste -> 200
  ```
- **Correctif** :
  ```java
  // SecurityConfig, avant anyRequest()
  .requestMatchers("/register").hasRole("ADMIN")
  // + @EnableMethodSecurity et @PreAuthorize("hasRole('ADMIN')") sur register()
  ```
  (Inscription publique un jour : ne jamais lire `idRole` dans la requête, attribuer d'office le rôle le plus faible.)
- **Vérification** : `registerInterditAuxNonAdmins` — `post("/register").with(user("b").roles("BENEVOLE")).with(csrf())` → `isForbidden()`.

### VULN-02 — Mass assignment sur `/register` : écrasement de n'importe quel compte
- **Sévérité** : **Critique** (impact : prise de contrôle ou verrouillage du compte admin / exploitation : ajouter `id=` au formulaire)
- **Catégorie** : OWASP A01/A04 — CWE-915, CWE-639
- **Localisation** : `UtilisateurController.java:92-93` (`@ModelAttribute Utilisateur` lie l'entité JPA entière, `id` compris) ; `service/UtilisateurDetailService.java:73-77` (`save()` sans `setId(null)` → JPA fait un UPDATE si l'id existe).
- **Statut** : **Confirmée (exploitée en local)**.
- **Scénario** : « J'envoie l'inscription avec `id=1` : le serveur ne crée pas de compte, il **remplace** le compte admin n°1. Le vrai admin ne peut plus se connecter, moi oui. »
- **Preuve** (déroulé réel) :
  ```
  Avant : id=1 -> identifiant=admin, email=admin@test.local
  [bene] POST /register  id=1 identifiant=pirate2 email=pirate2@x.local idRole=1  -> 302 /login?success=created
  Après : id=1 -> identifiant=pirate2, email=pirate2@x.local   (le compte admin a disparu)
  ```
- **Correctif** :
  ```java
  @InitBinder("utilisateur")
  void initBinder(WebDataBinder b) { b.setAllowedFields("identifiant","motDePasse","nom","prenom","email"); }
  // service
  public void creerUtilisateur(Utilisateur u) { u.setId(null); /* ... */ }
  ```
  Idéalement : DTO de formulaire distinct de l'entité. Même défaut (moins grave, réservé admin) sur `POST /festival/utilisateurs/edit` (`UtilisateurController.java:153`).
- **Vérification** : `registerNeModifiePasUnCompteExistant` — POST `id=<existant>` → le compte garde identifiant et hash.

### VULN-03 — Actions métier sans contrôle de rôle (éditions, programmation des groupes)
- **Sévérité** : **Élevée** (impact : intégrité de la programmation / exploitation : un POST avec jeton CSRF légitime)
- **Catégorie** : OWASP A01 — CWE-862
- **Localisation** : `SecurityConfig.java:55-62` ne protège que `/*/delete/**`, `/*/ajouter`, `POST /*/edit`. Les URL à deux segments échappent à la liste noire : `EditionController.java:103` (`/{id}/activer`), `:109` (`/{id}/supprimer`), `GroupeController.java:144` (`/{id}/concerts`), `:187` (`/{id}/artistes`). Aucun contrôle dans les contrôleurs ni les services.
- **Statut** : **Confirmée (exploitée en local)**.
- **Scénario** : « Bénévole, je récupère un jeton CSRF sur `/planning`, puis `POST /editions/4/activer` : l'édition de mon choix devient l'édition active de tout le festival. »
- **Preuve** (déroulé réel, avec bascule d'état) :
  ```
  Avant : edition 2026(id1)=actif ; edition 2025(id4)=inactif
  [bene] POST /editions/4/activer (_csrf valide)  -> 302 /parametres/liste?tab=editions
  Après : edition 2026(id1)=INACTIF ; edition 2025(id4)=ACTIF   (bascule effectuée par un bénévole)

  [bene] POST /groupes/1/concerts (_csrf valide)  -> 302 /groupes/ajouter?id=1&tab=concerts  (pas de 403)
  [bene] POST /editions/1/activer SANS _csrf       -> 403    (CSRF bien appliqué)
  ```
- **Correctif** : remplacer la liste noire de motifs par une protection explicite par contrôleur.
  ```java
  .requestMatchers(HttpMethod.POST, "/editions/**","/groupes/**","/concerts/**","/artistes/**","/scenes/**")
       .hasAnyRole("ADMIN","ORGANISATEUR")
  .requestMatchers(HttpMethod.POST, "/editions/*/supprimer").hasRole("ADMIN")
  ```
  et/ou `@PreAuthorize("hasAnyRole('ADMIN','ORGANISATEUR')")` au niveau des classes du back-office.
- **Vérification** : tests paramétrés `SecuriteTest` : chaque route ci-dessus en `BENEVOLE` + `csrf()` → 403.

### VULN-04 — XSS stockée via le Content-Type des photos (bénévole → admin)
- **Sévérité** : **Élevée** (impact : exécution de JS dans la session admin → escalade vers ADMIN, cf. VULN-01 / `/interne/roles` / `/register` avec le jeton CSRF de l'admin / exploitation : un upload + un lien à faire ouvrir à l'admin)
- **Catégorie** : OWASP A03 — CWE-79, CWE-434
- **Localisation** : `service/UtilisateurDetailService.java:116-136` (`photoContentType = file.getContentType()`, valeur du client ; extension libre ; aucun contrôle d'image), appelée par `/profil` pour **tout** utilisateur ; `UtilisateurController.java:244-260` renvoie ces octets avec ce Content-Type et `Content-Disposition: inline`. Même schéma pour `ArtisteController` (`/artistes/photo/{id}`, `/artistes/uploads/{nom}`) et `GroupeController` (`/groupes/logo/{id}`, `/groupes/uploads/{nom}`). La méthode sûre `FileStorageServiceImpl.storeUtilisateurImage` (liste blanche + `ImageIO.read`) **n'est appelée nulle part**.
- **Statut** : **Confirmée (exploitée en local)**.
- **Preuve** (déroulé réel) :
  ```
  [bene] POST /profil  photoFile=(x.html, Content-Type: text/html, "<script>alert(document.domain)</script>")  -> 302 /profil
  DB : utilisateur(3).photo_content_type = "text/html" ; contenu = <script>...</script>
  [admin] GET /festival/utilisateurs/photo/3  -> 200
          Content-Type: text/html
          Content-Disposition: inline; filename="user_3b955526.html"
          X-Content-Type-Options: nosniff
          corps: <script>alert(document.domain)</script>
  ```
  **Note importante** : `X-Content-Type-Options: nosniff` **est présent mais ne protège pas** : il
  n'empêche le navigateur de deviner un type que lorsque celui déclaré diffère ; ici le serveur
  déclare explicitement `text/html`, donc le navigateur **rend bien la page en HTML** et le script
  s'exécute. L'absence de `Content-Security-Policy` (cf. VULN-14) laisse le script s'exécuter librement.
- **Correctif** : valider à l'upload (réutiliser `storeUtilisateurImage` : liste blanche MIME + extension + `ImageIO.read`) et ne jamais renvoyer un type fourni par le client.
  ```java
  private static final Set<String> TYPES = Set.of("image/jpeg","image/png","image/webp");
  if (type == null || !TYPES.contains(type.toLowerCase()) || ImageIO.read(file.getInputStream()) == null)
      throw new IllegalArgumentException("Format d'image non autorisé.");
  // lecture : forcer un type sûr, ContentDisposition.inline().filename(...)
  ```
- **Vérification** : `photoProfilRefuseHtml` — multipart `photoFile` en `text/html` → erreur, aucun octet enregistré.

### VULN-05 — SVG actif servi **sans authentification** comme logo
- **Sévérité** : **Élevée** (impact : XSS stockée sur une URL publique / exploitation : compte ORGANISATEUR, puis n'importe qui ouvre l'URL)
- **Catégorie** : OWASP A03/A05 — CWE-434, CWE-79
- **Localisation** : `service/ParametreService.java:31-34` (`image/svg+xml` et `.svg` dans les listes blanches) ; `controller/ParametreController.java:105-117` sert le logo avec `Content-Disposition: inline` ; `SecurityConfig.java:52` rend `/parametres/logo` et `/parametres/uploads/**` **publics**.
- **Statut** : **Confirmée (exploitée en local)**.
- **Preuve** (déroulé réel) :
  ```
  [orga] POST /parametres  logoFile=(logo.svg, image/svg+xml, "<svg onload=alert(...)><script>alert(1)</script></svg>")  -> 302 /parametres/liste
  [anonyme, non connecté] GET /parametres/logo          -> 200  Content-Type: image/svg+xml  inline
  [anonyme, non connecté] GET /parametres/uploads/logo.svg -> 200  Content-Type: image/svg+xml  inline
          corps: <?xml ...><svg ... onload="alert(document.domain)">...
  ```
  Un SVG ouvert en navigation directe exécute son script/`onload` dans l'origine de l'application,
  sans aucune authentification.
- **Correctif** : retirer `.svg` / `image/svg+xml` des listes blanches du logo (ou servir en `Content-Disposition: attachment` et/ou `Content-Security-Policy: sandbox`) ; en général, valider contenu réel (signature) et fixer un Content-Type sûr côté serveur.
- **Vérification** : upload `.svg` du logo → refusé ; test de non-régression sur `/parametres/logo`.

### VULN-06 — `/uploads/**` contourne la restriction des plans techniques
- **Sévérité** : Moyenne (impact : confidentialité de documents réservés / exploitation : connaître/deviner un nom de fichier)
- **Catégorie** : OWASP A01 — CWE-284
- **Localisation** : `SecurityConfig.java:46` réserve `/scenes/uploads/**` à ADMIN/ORGA, mais `SecurityConfig.java:69` + `config/WebMvcConfig.java:197-199` exposent **tout** `uploads/` (dont `uploads/scenes_plans/`) à tout utilisateur connecté.
- **Statut** : **Confirmée (exploitée en local)**.
- **Preuve** (déroulé réel) :
  ```
  [bene] GET /scenes/uploads/mainstage2.pdf        -> 403
  [bene] GET /uploads/scenes_plans/mainstage2.pdf  -> 200   (même fichier, règle contournée)
  ```
  Le nom des plans est le nom d'origine (`mainstage2.pdf`, déjà versionné dans le dépôt), donc trivial à deviner.
- **Correctif** : supprimer le `ResourceHandler` `/uploads/**` et servir chaque catégorie par son contrôleur ; au minimum, `.requestMatchers("/uploads/scenes_plans/**").hasAnyRole("ADMIN","ORGANISATEUR")` **avant** la règle `/uploads/**`.
- **Vérification** : `get("/uploads/scenes_plans/x.pdf").with(user("b").roles("BENEVOLE"))` → 403.

### VULN-07 — Suppressions déclenchées par une simple requête GET (CSRF)
- **Sévérité** : Moyenne (impact : suppression de données au nom de l'admin / exploitation : l'admin clique sur un lien)
- **Catégorie** : OWASP A01 — CWE-352, CWE-650
- **Localisation** : `ArtisteController.java:182`, `GroupeController.java:310`, `SceneController.java:155`, `ConcertController.java:139`, `UtilisateurController.java:217` — `@GetMapping(".../delete/{id}")`. Spring Security ne vérifie le jeton CSRF que pour POST/PUT/PATCH/DELETE.
- **Statut** : **Confirmée (exploitée en local)**.
- **Preuve** (déroulé réel) :
  ```
  [admin] GET /scenes/delete/999999   -> 302 (requête traitée : ni 405 méthode, ni 403 CSRF)
  [bene]  GET /artistes/delete/999999 -> 403 (le rôle ADMIN est bien exigé)
  ```
  Le contrôle de rôle fonctionne, mais la méthode GET rend l'action **déclenchable par un simple lien**
  (cookie `SameSite=Lax` non défini explicitement → envoyé en navigation de premier niveau).
- **Correctif** : passer en `@PostMapping`/`@DeleteMapping` + formulaire avec jeton CSRF dans les templates (comme déjà fait pour `/editions/{id}/supprimer` et les alertes).
- **Vérification** : `get("/scenes/delete/1").with(user("a").roles("ADMIN"))` → 405 ; `post(...)` sans `csrf()` → 403.

### VULN-08 — Écrasement des plans de scène par nom de fichier
- **Sévérité** : Moyenne (impact : remplacement du document d'une autre scène / exploitation : ORGANISATEUR)
- **Catégorie** : OWASP A04 — CWE-73
- **Localisation** : `SceneController.java:96-113` — nom d'origine réutilisé tel quel avec `StandardCopyOption.REPLACE_EXISTING`.
- **Statut** : Confirmée (code). Non rejouée dynamiquement (nécessite deux scènes avec plans ; impact identique au constat statique).
- **Correctif** : nom généré côté serveur (`UUID + ".pdf"`), nom d'origine stocké à part pour l'affichage.

### VULN-12 — Fuite du détail SQL (schéma + énumération) dans le message d'erreur
- **Sévérité** : Faible → **Moyenne** (rehaussée : exploitable par tout utilisateur connecté via `/register`)
- **Catégorie** : OWASP A05 — CWE-209
- **Localisation** : `UtilisateurController.java:113` — `"Erreur : " + e.getMessage()` affiché à l'utilisateur.
- **Statut** : **Confirmée (exploitée en local)** — pire que supposé en revue de code.
- **Preuve** (déroulé réel, doublon d'e-mail) :
  ```
  Erreur : could not execute statement [ERROR: duplicate key value violates unique constraint
  "utilisateur_email_key"  Detail: Key (email)=(bene@test.local) already exists.]
  [insert into hellmetz.utilisateur (actif,contenu_photo,date_creation,derniere...
  ```
  Fuite : nom de contrainte, **nom du schéma/table/colonnes**, et confirmation d'existence d'un
  e-mail/identifiant (énumération). `/register` étant accessible à tout connecté (VULN-01), un
  bénévole peut énumérer tous les e-mails et cartographier le schéma.
- **Correctif** : message générique (`"Cet identifiant ou cet e-mail est déjà utilisé."`), détail en logs serveur uniquement ; traiter `DataIntegrityViolationException` à part.

### VULN-10 — Changement de mot de passe sans l'ancien, politique faible
- **Sévérité** : Faible — OWASP A07 — CWE-620, CWE-521
- **Localisation** : `ProfilService.java:142-159` (8 caractères min, ancien mot de passe non demandé) ; aucune règle à la création (`UtilisateurDetailService.java:73`).
- **Statut** : Confirmée (code).
- **Correctif** : champ « mot de passe actuel » vérifié avec `passwordEncoder.matches` ; règle de complexité commune création/modification.

### VULN-11 — Aucune limitation des tentatives de connexion
- **Sévérité** : Faible — OWASP A07 — CWE-307
- **Localisation** : `SecurityConfig.java:74-78` (form login par défaut) ; `UtilisateurDetails.isAccountNonLocked()` renvoie toujours `true`.
- **Statut** : Confirmée (code). *Non brute-forcée en local* (règle d'engagement : ≤ 20 essais).
- **Correctif** : compteur d'échecs par identifiant/IP (`AuthenticationFailureBadCredentialsEvent`) + verrouillage temporaire.

### VULN-13 — Composants anciens
- **Sévérité** : Faible (à confirmer avec un scanner) — OWASP A06 — CWE-1104
- **Localisation** : `static/js/jquery.min.js` = jQuery 2.2.3 (CVE-2015-9251, CVE-2019-11358, CVE-2020-11022/11023) ; `pom.xml` Spring Boot 3.2.5 (branche 3.2, support open source terminé) ; `org.mindrot:jbcrypt 0.4` non maintenu et inutile (Spring `BCryptPasswordEncoder` déjà utilisé).
- **Correctif** : jQuery 3.7.x (ou suppression), Spring Boot à la dernière version supportée, retrait de jbcrypt, ajout de `org.owasp:dependency-check-maven` à la CI.

### VULN-14 — Absence de Content-Security-Policy (facteur aggravant des XSS)
- **Sévérité** : Faible (durcissement) — OWASP A05 — CWE-693
- **Localisation** : `SecurityConfig.java:34-35` (en-têtes : seul `frameOptions sameOrigin` est configuré).
- **Statut** : **Confirmée (observée en direct)**.
- **Preuve** (en-têtes réels de `/dashboard`) :
  ```
  Content-Security-Policy      : (absent)
  Strict-Transport-Security    : max-age=31536000 ; includeSubDomains   (présent, OK)
  X-Content-Type-Options       : nosniff                                (présent, OK)
  X-Frame-Options              : SAMEORIGIN                             (présent, OK)
  Set-Cookie (login)           : JSESSIONID=...; Path=/; Secure; HttpOnly  (SameSite non défini)
  ```
  Sans CSP, le JavaScript injecté par VULN-04/05 s'exécute sans entrave. Avec une CSP stricte
  (`default-src 'self'; script-src 'self'; object-src 'none'`), l'impact des XSS serait fortement réduit.
- **Correctif** : ajouter une CSP ; fixer explicitement `SameSite=Strict` (ou `Lax`) sur le cookie de session (`server.servlet.session.cookie.same-site=strict`).

### INFO-01 — `sessionRegistry()` renvoie `null` dans `SecurityConfig`
- `SecurityConfig.java:84-86`. Sans effet fonctionnel (Spring retombe sur le bean `SessionRegistry` de `UtilisateurDetailService.java:151-154`), mais code trompeur et fragile : injecter le bean plutôt que renvoyer `null`.

## 4. Bonnes pratiques constatées (dont plusieurs vérifiées en direct)

- **CSRF réellement appliqué** : `POST /editions/{id}/activer` **sans** jeton → **403** (observé).
- **Pas d'énumération via `/login`** : identifiant inexistant et mot de passe faux renvoient le même
  `/login?error`, avec un temps de réponse identique (~0,07 s observé) — pas d'oracle exploitable.
- **En-têtes de sécurité présents** : HSTS, `X-Content-Type-Options: nosniff`, `X-Frame-Options: SAMEORIGIN` (observés).
- **Cookie de session** `Secure` + `HttpOnly` (observé) — le JS injecté ne lit pas directement le cookie
  (il agit néanmoins via requêtes same-origin et jeton CSRF lu dans le DOM).
- Mots de passe hachés **BCrypt** ; connexions des 4 rôles vérifiées.
- `/festival/**` correctement réservé à ADMIN (403 pour bene/rh/orga, observé).
- Aucun contournement de motif par casse, double slash, `;matrix` ou slash final (404/400 observés).
- Aucune requête SQL concaténée ; protection path traversal correcte en lecture des plans.
- `POST /interne/dashboard/disposition` : JSON strictement validé.
- Alertes : droits vérifiés **dans le service** (`AlerteService.java:155-185`).
- Protection du dernier admin actif et du propre compte ; `VerificationCompteActifFilter` déconnecte
  immédiatement un compte désactivé ou dont le rôle a changé (effet observé pendant les tests).

## 5. Plan de remédiation priorisé

1. **Immédiat (Critique)** — VULN-01 (`/register` réservé ADMIN + `@PreAuthorize`) et VULN-02
   (`@InitBinder`/DTO + `setId(null)`). Ajouter les tests MockMvc correspondants.
2. **Immédiat (Élevée)** — VULN-03 (règles POST par préfixe de contrôleur + `@EnableMethodSecurity`) ;
   VULN-04 / VULN-05 (validation d'upload : type + extension + contenu réel, pas de SVG, Content-Type
   fixé par le serveur, `inline` seulement pour des types sûrs).
3. **Court terme (Moyenne)** — VULN-06 (supprimer le `ResourceHandler` `/uploads/**`), VULN-07
   (suppressions en POST + CSRF), VULN-08 (noms générés), VULN-12 (messages d'erreur génériques).
4. **Durcissement (Faible/Info)** — VULN-10 (ancien mot de passe + politique), VULN-11 (anti
   brute-force), VULN-13 (mises à jour jQuery / Spring Boot, retrait jbcrypt, Dependency-Check en CI),
   VULN-14 (CSP + `SameSite`), INFO-01 (`sessionRegistry`).

## 6. Limites de l'audit

- **Jeu de données de test reconstitué** : les scripts du dépôt ne fournissent ni rôles ni comptes ;
  j'ai créé 4 comptes et les 4 rôles. Les scénarios restent valides (ils dépendent du code, pas des
  données), mais une instance avec vos vraies données pourrait révéler d'autres cas (ex. comptes RH).
- **Non brute-forcé** (VULN-11) et **VULN-08 non rejouée** dynamiquement (règles d'engagement / mise en place).
- **Affiches d'édition servies par le `ResourceHandler` statique** (`/uploads/edition_affiche/*.html` en
  `text/html`) : chemin d'XSS plausible identique à VULN-05 mais non rejoué (upload d'affiche non testé).
- **CVE des dépendances** : versions relevées mais non confrontées en ligne à une base CVE (pas de scanner lancé).
- **Templates / JS** : revue ciblée des sinks (`th:utext`, inlining, `innerHTML`), pas une lecture exhaustive.
- **`ressources/FestavaLive-1.0.0.zip`** (gabarit HTML) : non analysé.
- Instance locale **détruite** après l'audit ; **aucun fichier du dépôt modifié**.
