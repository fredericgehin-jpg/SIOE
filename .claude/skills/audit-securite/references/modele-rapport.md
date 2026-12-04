# Rapport d'audit de sécurité — HellMetz Festival

- **Date** : AAAA-MM-JJ
- **Version / commit audité** : `git rev-parse --short HEAD`
- **Mode** : complet | code | dynamique — zone : …
- **Auditeur** : Claude (simulation d'attaquant, périmètre local autorisé)

## 1. Synthèse

| Sévérité | Nombre |
|---|---|
| Critique | |
| Élevée | |
| Moyenne | |
| Faible | |
| Info | |

Les 3 risques majeurs en une phrase chacun, du point de vue « ce que le pirate obtient ».

## 2. Surface d'attaque

Tableau des routes : méthode, URL, contrôleur, rôle attendu, rôle constaté, statut (OK / KO / non testé).

## 3. Vulnérabilités

### VULN-01 — Titre court
- **Sévérité** : Élevée (impact : … / exploitation : …)
- **Catégorie** : OWASP A01 — CWE-639
- **Localisation** : `src/main/java/.../XController.java:42`
- **Statut** : Confirmée (exploitée en local) | Confirmée (code) | Hypothèse
- **Scénario d'attaque** : « En tant qu'utilisateur simple, j'intercepte… puis… et j'obtiens… »
- **Preuve** :
  ```http
  POST /profil/edit HTTP/1.1
  ...
  ```
  Réponse / extrait de code.
- **Correctif** :
  ```java
  // code proposé
  ```
- **Vérification** : test MockMvc à ajouter (nom et assertion).

(répéter)

## 4. Bonnes pratiques constatées
Ce qui est déjà bien fait (BCrypt, CSRF actif, etc.).

## 5. Plan de remédiation priorisé
1. Immédiat (Critique/Élevée) …
2. Court terme …
3. Durcissement …

## 6. Limites de l'audit
Ce qui n'a pas été testé et pourquoi (pas d'instance, pas de compte X, pas d'accès réseau pour les CVE…).
