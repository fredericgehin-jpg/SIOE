# Checklist OWASP Top 10 (2021) appliquée à Spring Boot / Thymeleaf

Pour chaque ligne : chercher, confirmer dans le code (`fichier:ligne`), tester si possible.

## A01 — Contrôle d'accès défaillant (CWE-284, 639, 862, 22)
- [ ] Chaque route du tableau de reconnaissance a une règle explicite (pas seulement `anyRequest().authenticated()`).
- [ ] Ordre des `requestMatchers` : une règle large placée avant une règle stricte l'annule.
- [ ] Motifs `/*/edit`, `/*/delete/**`, `/*/ajouter` : un seul segment `*` → `/a/b/edit` non couvert ? Règles limitées à `HttpMethod.POST` → la même action en GET passe-t-elle ?
- [ ] Contrôle côté service/contrôleur en plus de l'URL (`@PreAuthorize`, `@EnableMethodSecurity`).
- [ ] IDOR : `@PathVariable Long id` / `@RequestParam id` utilisés sans vérifier que l'objet appartient à l'utilisateur connecté (profil, préférences dashboard, alertes).
- [ ] Élévation de privilèges : un non-admin peut-il changer son rôle, celui d'un autre, créer un rôle/permission, réactiver un compte désactivé ?
- [ ] Mass assignment : `@ModelAttribute Utilisateur` (entité JPA) lié directement → champs `role`, `actif`, `motDePasse`, `id` injectables. Vérifier `@InitBinder setAllowedFields` ou usage de DTO.
- [ ] Path traversal sur le service de fichiers : `Paths.get(base, nomUtilisateur)` sans `normalize()` + `startsWith(base)`.
- [ ] CSRF : non désactivé (`csrf().disable()`), formulaires Thymeleaf incluent le jeton, appels AJAX (`fetch`) envoient `X-CSRF-TOKEN`.
- [ ] CORS : pas de `allowedOrigins("*")` avec credentials.

## A02 — Défaillances cryptographiques (CWE-259, 321, 798, 319)
- [ ] Mots de passe : BCrypt (coût ≥ 10), jamais MD5/SHA1/clair ; cohérence jbcrypt ↔ `BCryptPasswordEncoder`.
- [ ] Secrets en dur : keystore `.p12` versionné + mot de passe trivial dans `application.properties.example`, identifiants BDD dans scripts SQL, comptes par défaut dans les migrations (`INSERT INTO utilisateur … mot de passe`).
- [ ] `sslmode=disable` vers PostgreSQL, HSTS absent, cookies sans `Secure`/`HttpOnly`/`SameSite`.
- [ ] Historique Git : `git log -p -S 'password'`, `-S 'secret'`.

## A03 — Injection (CWE-89, 79, 917, 1336)
- [ ] SQL/JPQL : `@Query(nativeQuery=true)` avec concaténation, `createQuery("..." + x)`, `createNativeQuery`, `JdbcTemplate` avec `+`.
- [ ] Tri dynamique : `Sort.by(paramUtilisateur)` / `ORDER BY` construit → liste blanche obligatoire.
- [ ] XSS : `th:utext`, `[(${...})]` (inlining non échappé), `th:onclick="..."` avec données, `innerHTML`, `$(...).html(...)`, `insertAdjacentHTML`, `document.write` dans `static/js`.
- [ ] XSS via fichiers : SVG/HTML uploadés servis en `inline` avec le bon Content-Type.
- [ ] SSTI / injection d'expression : nom de vue construit à partir d'une entrée (`return "page/" + x`), `__${...}__` (pré-traitement Thymeleaf), `SpelExpressionParser` sur données utilisateur.
- [ ] Injection dans les logs (CRLF) : entrée utilisateur journalisée telle quelle.

## A04 — Conception non sécurisée
- [ ] Pas de limitation de tentatives de connexion / d'inscription (brute-force, création de comptes en masse).
- [ ] Inscription publique (`/register`) : le rôle attribué par défaut est-il le plus faible ? Le compte est-il actif sans validation ?
- [ ] Logique métier : chevauchement de concerts, suppression en cascade, dernier admin supprimable / rétrogradable.

## A05 — Mauvaise configuration de sécurité (CWE-16, 209, 1021)
- [ ] `spring.jpa.hibernate.ddl-auto=update` en prod, `logging.level=DEBUG`, `thymeleaf.cache=false`, profil `develop` actif par défaut.
- [ ] `server.error.include-stacktrace`, `include-message`, pages d'erreur personnalisées qui affichent `${exception}` / `${trace}`.
- [ ] En-têtes : CSP, X-Content-Type-Options, Referrer-Policy, Permissions-Policy ; `frameOptions.sameOrigin()` justifié ?
- [ ] Actuator / H2 console / Swagger exposés.
- [ ] Ressources publiques (`/parametres/uploads/**` en `permitAll`) qui exposent plus que le logo.
- [ ] `sessionRegistry()` renvoyant `null` → gestion de sessions concurrentes / expiration réellement fonctionnelle ?

## A06 — Composants vulnérables (CWE-1104)
- [ ] Version de Spring Boot (3.2.x : fin de support ?), Spring Security, Thymeleaf, PostgreSQL driver, Flyway, jbcrypt 0.4 (non maintenu).
- [ ] jQuery / Bootstrap embarqués dans `static/js` (lire l'en-tête de version).
- [ ] Si le réseau le permet : `mvn -q dependency:tree` puis recherche CVE ; sinon marquer « à vérifier avec OWASP Dependency-Check ».

## A07 — Identification et authentification (CWE-287, 384, 307, 521)
- [ ] Fixation de session (Spring la gère par défaut — vérifier qu'elle n'est pas désactivée).
- [ ] Déconnexion invalide bien la session ; logout possible en GET (CSRF logout).
- [ ] Changement de mot de passe sans demander l'ancien ; politique de complexité.
- [ ] Messages d'erreur distincts « utilisateur inconnu » / « mot de passe faux » → énumération.
- [ ] Compte désactivé : `VerificationCompteActifFilter` couvre-t-il toutes les requêtes, y compris AJAX `/interne/**` ?

## A08 — Intégrité des données et du logiciel (CWE-502, 494)
- [ ] Désérialisation (`ObjectInputStream`, Jackson `enableDefaultTyping`, `@JsonTypeInfo` sur types ouverts).
- [ ] Scripts/CDN chargés sans SRI dans `layout.html`.
- [ ] Migrations Flyway non versionnées (`parametre.sql`, `Role.sql`… sans préfixe `V__`) → exécutées ? par qui ?

## A09 — Journalisation et surveillance (CWE-778, 532)
- [ ] Fichiers `logs/*.log` versionnés dans Git (fuite d'informations).
- [ ] Données sensibles dans les logs (mot de passe, JSESSIONID, e-mails).
- [ ] Événements de sécurité tracés : connexion échouée, changement de rôle, suppression (`sioe-audit.log`).

## A10 — SSRF (CWE-918)
- [ ] Téléchargement d'image/affiche depuis une URL fournie par l'utilisateur (`new URL(x).openStream()`, `RestTemplate.getForObject(x)`).
