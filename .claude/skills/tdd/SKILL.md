---
name: tdd
description: Écrire le test d'abord dans suivi-plongee (rouge, vert, refactoriser) pour toute modification de comportement - règle métier, endpoint, droit, bogue à corriger. Où et comment tester (MockMvc par l'API, test unitaire, Vitest), nommer, isoler les données, tester les refus. À utiliser avant d'écrire du code de production qui change ce que fait l'appli.
argument-hint: "[la règle ou le bogue, ex. un E1 ne peut pas noter un élève de N2]"
---

# TDD

Toute modification de comportement (règle métier, endpoint, droit, bogue) se
fait test d'abord. Changer la forme sans changer le comportement : skill
`refactoriser`.

## 1. Rouge

- **Un seul test**, lancé seul, qui échoue **pour la bonne raison** : une
  assertion sur le comportement attendu, pas une erreur de compilation ni une
  donnée de démo absente.
  - Backend : `cd backend && mvn -q test -Dtest=LaClasseTest#laMethode`
  - Frontend : `cd frontend && npm test -- --watch=false <fichier>.spec.ts`
- **Un bogue** = d'abord un test qui le reproduit ; il reste dans la suite.
- Lire l'échec : si le message ne dit pas ce qu'on attendait, le test est faux,
  pas encore le code.

## 2. Vert

- Le code **le plus simple** qui fait passer ce test. Pas de code de
  production sans un test qui l'exige, sauf affichage pur (vérifié dans le
  navigateur, skill `lancer-appli`).

## 3. Refactoriser

- Au vert seulement, par petits pas (skill `refactoriser`), puis relancer la
  **classe entière**.

## Où et comment tester

- **Le comportement visible**, pas l'implémentation.
- Backend : par l'API, `@SpringBootTest` + `MockMvc`, profil `dev`, compte de
  démo (modèle : `AdhesionTest`, `SortieTest`). Règle pure : test unitaire sans
  Spring.
- Frontend : Vitest pour la logique de `core/` et des services, pas la mise en
  page.
- **Droits testés aussi en négatif** : 403 pour le mauvais rôle, refus
  d'habilitation, 422 avec son `detail` lisible, vérifié en entier.
- **Nommer le test par la règle, en français** :
  `@DisplayName("Un E1 ne peut pas noter un élève de N2")`.
- **Tests indépendants** : chacun crée ses données (dates à lui) ; ne jamais
  modifier `V100__donnees_demo.sql` pour un test ; une source externe est
  remplacée par une fausse (modèle : `GenerationSaisonTest`).
- Migration Flyway : skill `nouvelle-migration` (test qui échoue sans elle).

## Avant de commiter

- `cd backend && mvn test` et `cd frontend && npm test -- --watch=false`, verts.
- **Ne jamais désactiver ni affaiblir un test** pour passer au vert. Un test
  qui semble faux : le dire à l'utilisateur, ne pas le « corriger » en silence.
- Dans le résumé : le test rouge écrit (et pourquoi il échouait), ce qui l'a
  fait passer, les suites lancées.
