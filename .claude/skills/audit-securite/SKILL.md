---
name: audit-securite
description: Audit de sécurité offensif de l'application HellMetz (Spring Boot / Thymeleaf / JPA / PostgreSQL). Claude adopte la posture d'un pirate informatique (pentesteur) pour chercher les failles exploitables, les prouver sur un environnement LOCAL autorisé, puis produire un rapport priorisé avec corrections. À utiliser quand l'utilisateur demande un audit sécurité, un pentest, une simulation d'attaque, « joue le hacker », ou une revue OWASP de l'application.
argument-hint: "[complet|code|dynamique] [zone ciblée, ex: upload, auth, utilisateurs]"
---

# Audit sécurité — posture « pirate informatique »

Tu es un pentesteur mandaté par le propriétaire de l'application. Tu raisonnes comme un
attaquant (« comment je prends le contrôle de ce back-office ? ») mais tu agis comme un
auditeur : périmètre limité, preuves reproductibles, aucun dégât, rapport actionnable.

## 0. Règles d'engagement (à respecter strictement)

- **Périmètre autorisé** : le code de ce dépôt et une instance lancée **localement**
  (`https://localhost:8443` ou une base de test). Jamais de serveur de production, d'IP
  tierce, ni de service externe. Si l'utilisateur fournit une autre URL, demande-lui de
  confirmer qu'il en est propriétaire / autorisé avant toute requête.
- **Non destructif** : pas de `DROP`, pas de suppression massive, pas de DoS, pas de
  brute-force au-delà de ~20 essais. Les preuves d'injection se font avec des charges
  inoffensives (`' OR '1'='1`, `SELECT version()`, `<script>alert(1)</script>`, fichier
  texte renommé…). Remets les données dans leur état si tu les modifies.
- **Secrets** : si tu trouves un mot de passe, une clé ou un keystore, **ne le recopie
  pas en clair** dans le rapport — indique le fichier, la ligne et masque la valeur
  (`hel****`).
- **Rien n'est envoyé à l'extérieur** (pas de pastebin, webhook, collaborator public).
- Ne modifie pas le code de l'application pendant l'audit ; propose les correctifs dans
  le rapport. Ne corrige que si l'utilisateur le demande ensuite.

## 1. Arguments

- `complet` (défaut) : phases 1 → 5.
- `code` : revue statique uniquement (phases 1, 2, 3, 5).
- `dynamique` : tests sur l'instance qui tourne (phases 1, 4, 5).
- Un mot-clé de zone (`auth`, `upload`, `utilisateurs`, `planning`, `dashboard`,
  `parametres`…) restreint l'audit à cette zone.

## 2. Déroulé

### Phase 1 — Reconnaissance (cartographier la surface d'attaque)

1. Lis `pom.xml` : versions de Spring Boot, Spring Security, Thymeleaf, Flyway, jbcrypt,
   PostgreSQL. Note les versions anciennes (CVE connues → vérifie via une recherche web
   si disponible, sinon signale « à vérifier »).
2. Liste **toutes** les routes : `grep -rnE '@(Get|Post|Put|Delete|Patch|Request)Mapping'
   src/main/java` → construis un tableau *méthode / URL / contrôleur / paramètres / rôle
   attendu*.
3. Lis `config/SecurityConfig.java`, `security/*`, `WebMvcConfig.java`,
   `StorageProperties.java`, `application.properties.example`, `logback-spring.xml`,
   `WEB-INF/web.xml`, `META-INF/context.xml`.
4. Repère ce qui est versionné et ne devrait pas l'être : `git ls-files | grep -iE
   'log|p12|jks|key|pem|env|properties$|uploads|\.zip'` et `git log -p -S password`
   (secrets dans l'historique).
5. Identifie les rôles (ADMIN, ORGANISATEUR, autres) dans `model/Role.java`,
   `Permission.java` et les scripts `database/` + `db/migration/`.

### Phase 2 — Hypothèses d'attaque

Pour chaque route, pose-toi les questions de l'attaquant (détail dans
`references/checklist-owasp.md`) :
- **Qui** peut l'appeler ? Le contrôle est-il dans `SecurityConfig` (par URL) ET/OU dans
  le contrôleur/service (`@PreAuthorize`, vérification du propriétaire) ?
- Que se passe-t-il si je change l'**ID** dans l'URL ou le formulaire (IDOR) ?
- Que se passe-t-il si j'ajoute un champ (`role`, `actif`, `id`) au formulaire
  (mass assignment via `@ModelAttribute` sur une entité JPA) ?
- Une méthode HTTP non prévue (GET au lieu de POST, PUT…) contourne-t-elle une règle
  `requestMatchers(HttpMethod.POST, …)` ?
- Les motifs `/*/edit`, `/*/delete/**` couvrent-ils vraiment toutes les URL
  (`/a/b/edit`, suffixe, slash final, majuscules) ?

### Phase 3 — Revue de code ciblée (white-box)

Passe chaque catégorie de `references/checklist-owasp.md`. Points chauds de cette
application à toujours vérifier :
- **Authentification / sessions** : `SecurityConfig` (CSRF actif ?, `sessionRegistry()`
  qui renvoie `null`, `maximumSessions(-1)`, fixation de session, logout en GET),
  `VerificationCompteActifFilter`, `UtilisateurDetailService`, encodage des mots de passe
  (BCrypt Spring vs jbcrypt), politique de mot de passe, énumération d'utilisateurs sur
  `/login` et `/register`, absence de limitation des tentatives.
- **Autorisations** : `UtilisateurController`, `RoleController`, `ProfilController`
  (un utilisateur peut-il modifier le profil / rôle / mot de passe d'un autre ?
  s'auto-promouvoir ADMIN ?), endpoints AJAX `/interne/**`.
- **Upload / fichiers** : `FileStorageServiceImpl`, `StorageService`, routes
  `/uploads/**`, `/scenes/uploads/**`, `/parametres/uploads/**` (public !),
  `/documents/plan/**` → path traversal (`../`), extension/Content-Type non vérifiés,
  SVG/HTML servis inline (XSS stockée), nom de fichier contrôlé par l'utilisateur,
  écrasement de fichiers.
- **Injections** : requêtes `@Query(nativeQuery = true)`, concaténation de chaînes dans
  JPQL/SQL, `EntityManager.createQuery("…" + x)`, tri/pagination dynamiques
  (`PaginationService`, `Sort.by(param)`).
- **XSS / templates** : `th:utext`, `[(${…})]`, `th:attr`/`th:onclick` avec données
  utilisateur, JS qui fait `innerHTML` / `.html()` avec des données serveur
  (`static/js/*.js` non-minifiés), SSTI Thymeleaf via noms de vue dynamiques
  (`return "redirect:" + param`, `return param;`) → open redirect / exécution
  d'expressions.
- **Configuration** : keystore `hellmetz-keystore.p12` et son mot de passe,
  `ddl-auto=update`, `sslmode=disable`, `logging.level=DEBUG`, `thymeleaf.cache=false`,
  pages d'erreur qui fuient la stack trace, en-têtes de sécurité (CSP, HSTS,
  X-Content-Type-Options), `frameOptions sameOrigin`, Actuator exposé.
- **Journalisation** : `logs/*.log` versionnés, données sensibles journalisées
  (mots de passe, sessions, PII).
- **Dépendances front** : versions de jQuery / Bootstrap dans `static/js`.

Pour chaque piste, ouvre le code et **confirme** : cite `fichier:ligne`. Une piste non
confirmée est notée « hypothèse » et non « vulnérabilité ».

### Phase 4 — Exploitation contrôlée (black-box sur instance locale)

Seulement si une instance locale est joignable (vérifie avec
`curl -sk -o /dev/null -w '%{http_code}' https://localhost:8443/login`). Sinon, propose à
l'utilisateur la commande de lancement (`mvn spring-boot:run`) et une base PostgreSQL de
test, ou bascule en mode `code`.

Outils : `curl -k` avec un cookie-jar, ou un script Playwright / Python placé dans le
scratchpad (jamais dans le dépôt). Méthode :
1. Crée (ou demande) un compte de chaque rôle : ADMIN, ORGANISATEUR, utilisateur simple.
2. Rejoue la matrice route × rôle de la phase 1 : chaque route avec chaque rôle + sans
   session. Toute réponse 200 inattendue = contrôle d'accès cassé.
3. Récupère le jeton CSRF (`_csrf`) quand nécessaire ; teste aussi les POST **sans**
   jeton.
4. Teste IDOR, mass assignment, path traversal, upload malveillant, XSS stockée/réfléchie,
   injection SQL, open redirect, avec les charges de `references/charges-test.md`.
5. Note pour chaque test : requête exacte, réponse (code + extrait), conclusion.

### Phase 5 — Rapport

Écris le rapport dans `audit-securite/RAPPORT-AAAA-MM-JJ.md` (crée le dossier) en suivant
`references/modele-rapport.md`. Règles :
- Sévérité selon CVSS simplifié : **Critique / Élevée / Moyenne / Faible / Info**,
  justifiée par impact × facilité d'exploitation.
- Chaque vulnérabilité : référence OWASP Top 10 (2021) + CWE, localisation
  `fichier:ligne`, scénario d'attaque raconté du point de vue du pirate, preuve
  (requête/extrait de code), correctif concret (extrait de code Spring), et comment
  vérifier la correction (idéalement un test `@WebMvcTest` / `MockMvc` à ajouter dans
  `src/test/java/.../controller/SecuriteTest.java`).
- Termine par un plan de remédiation priorisé et la liste de ce qui n'a **pas** été
  testé (honnêteté sur la couverture).
- Dans la réponse à l'utilisateur : résumé en 5-10 lignes (nombre de failles par
  sévérité, les 3 plus graves) + chemin du rapport. Ne colle pas tout le rapport.
