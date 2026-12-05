# Exercices : historique des décisions

Historique des choix. Les règles en vigueur sont dans `.claude/rules/exercices.md`.

## Programme d'exercices d'une séance

- **Date :** 2026, V39 puis V40 (`exercice_seance.groupe_id`).
- **Décision :** chaque groupe d'entraînement prépare sa séance exercice par exercice. Le programme se remplace d'un bloc, sans historique, et ne note personne.
- **Conséquences :** une note ne peut pas pointer vers un exercice du programme (voir « Exercice libre noté »). Les schémas des exercices libres sont rattachés à la séance (V58).

## Notation sur l'exercice dans la fiche de suivi

- **Date :** 2026. Choix du club.
- **Décision :** sous chaque exercice du programme, on note l'exercice (non abordé / en cours d'acquisition / acquis ; depuis le 2026-11-23 : non acquis / en cours d'acquisition / acquis, voir plus bas), même une compétence validée. Plusieurs exercices se notent sur un même critère.
- **Conséquences :** `CritereVue.etatsExercices`, rappel « Exercices déjà notés », pastille de compétence recalculée à l'écran.

## Quatre états, comme le classeur du club : NT, NA, ECA, A

- **Date :** 2026-11-23. Demande du club (corrige un premier essai du 2026-11-22, qui avait seulement renommé « non abordé » en NT).
- **Contexte :** les boutons de note affichaient NA / ECA / A, NA voulant dire « non abordé ». Le classeur du club a quatre états : **NT** non travaillé (le thème n'a pas été abordé), **NA** non acquis (« ça ne va pas du tout »), **ECA** en cours d'acquisition, **A** acquis. On n'enregistre rien pour un thème non travaillé.
- **Décision :**
  - nouvel état `NON_ACQUIS` (V99_18 élargit la contrainte `ck_statut_acquisition`) ; boutons de note **NA / ECA / A** ;
  - **NT n'est pas un bouton** : c'est l'absence de note (`NON_ABORDE` à l'écran « NT, non travaillé »). Les anciennes notes « non abordé » s'affichent NT ; l'API accepte encore `NON_ABORDE`, pour les notes en attente sur les téléphones ;
  - un critère NA compte comme travaillé : sa compétence est ECA ;
  - règle des phases inchangée : un exercice de maîtrise noté NA rend le critère non acquis ; un exercice d'initiation ou de perfectionnement noté NA le met en cours (jamais de recul d'un acquis) ;
  - notation groupée : un critère NA **reste NA** (seul le commentaire s'ajoute), pour ne pas effacer le jugement d'un encadrant par une note de groupe ;
  - synthèse des notes : compteur « non acquis » à part (`CritereSyntheseVue.nonAcquis`) ; fiche PDF : « Non acquis ».
- **Écarté :** un bouton NT qui enregistrerait une note « non travaillé ».
- **Conséquences :** le chantier « import du classeur » n'a plus à créer le statut NA. Le bouton NT est revenu le 2026-12-05 (section suivante).

## NT sur une séance : annuler la note, ou dire « pas travaillé » (choix révisé)

- **Date :** 2026-12-05. Précision du club : NT sert soit à annuler une note donnée sur une séance, soit à indiquer que le thème n'y a pas été travaillé.
- **Décision :**
  - boutons **NT / NA / ECA / A**, sur la séance choisie. **Sous un exercice, NT annule les notes de cet exercice** sur la séance (précision du club, même jour : « cliquer sur NT sur une mauvaise notation d'un exercice annule la précédente notation de l'exercice ») ; **sans exercice choisi, celles de tout le critère** ;
  - la table restant en ajout seul, NT ajoute une ligne `non_travaille = true` (V99_19), avec l'exercice visé, `statut_exercice = NON_ABORDE` et, dans `statut`, l'**état du critère recalculé** : ses notes du même suivi rejouées dans l'ordre, sans les notes annulées ni les NT, avec la règle des phases (`EvaluationService.rejouer`). L'état courant (dernière ligne) reste donc juste sans changer ses requêtes ;
  - les notes **annulées** (même critère, séance et suivi, prises avant le NT, et du même exercice si le NT en vise un : `annuleesParNonTravaille`) sont exclues de l'état des exercices (`etatsExercices` ; un exercice reprend sa note d'une autre séance, NT sinon), des exercices de maîtrise acquis (validation, obligatoires : `EvaluationRepository.PAS_ANNULEE`) et de la vue globale. Une note prise après le NT compte de nouveau ;
  - vue globale : un NT sans exercice laisse la case de la séance vide ; un NT d'exercice y reste visible (il porte l'état recalculé du critère) ;
  - l'historique garde tout et montre le NT tel que saisi (« Non travaillé ») ; la synthèse de la séance montre la dernière note restée valable, NT s'il n'en reste aucune ; la grille allume NT (exercice : son état ; critère : `CritereVue.nonTravaille`, NT sans exercice) ;
  - grille : rien de noté, NT ne fait rien ; NT exige une séance.
- **Conséquences :** une ancienne note « non abordé » (avant V99_19) reste un simple état (`non_travaille = false`). Une note NT en attente sur un téléphone laisse le critère tel quel jusqu'à l'envoi (le serveur seul rejoue la séance). Reste à reporter, dans les fichiers protégés (non modifiables par l'IA) : `.claude/rules/exercices.md` : « Boutons de note en sigles NT / NA / ECA / A ; NT annule les notes du critère sur la séance (`non_travaille`, état d'avant la séance) » ; `.claude/rules/evaluation.md`, notation groupée : « non acquis reste non acquis », compteur « non acquis » de la synthèse, NT compté en NT ; `CLAUDE.md`, chantier 1 : le statut NA existe.

## Base d'exercices par compétence

- **Date :** 2026, V50 (structure), V51 (N1), V59 (N2), V61 (N3).
- **Contexte :** le document du club numérote « 9 » Retourner en surface et « 10 » Évoluer en sécurité, rangés dans l'ordre inverse par V7.
- **Décision :** rattachement sur l'ordre du bloc, numéros du document conservés. N2 et N3 : chaque critère a au moins un exercice de maîtrise décrit en milieu naturel.
- **Conséquences :** rappel du club (2026) : une note en piscine/fosse, même sur un exercice de maîtrise, reste un entraînement. Après l'installation, la base se modifie depuis `/admin/exercices`.

## Exercice relié à ses critères

- **Date :** 2026, V54. Choix du club.
- **Décision :** un exercice est relié aux critères qu'il travaille (« 1.7 » → « Gréage et dégréage », pas toute la compétence « S'équiper »).
- **Conséquences :** le bloc ne sert plus qu'à ranger et numéroter.

## La note porte sur l'exercice

- **Date :** 2026, V56. Choix du club.
- **Décision :** `evaluation.statut_exercice` garde l'état saisi pour l'exercice ; `evaluation.statut` reste l'état du critère qui en découle.
- **Conséquences :** un exercice d'initiation peut être acquis sans rendre le critère acquis. Les notes anciennes et la notation groupée peuvent être sans exercice ; la vue globale les marque « sans exercice ».

## Exercice exigé dans la grille

- **Date :** 2026. Choix du club : on doit lire la phase de chaque note.
- **Contexte :** le serveur ne refuse « acquis » sans exercice que pour un critère qui a un exercice de maîtrise actif (`verifierExerciceDeMaitrise`).
- **Décision :** la grille va plus loin et exige un exercice pour toute note d'un critère qui en a, sauf critère déjà acquis (`refusSansExercice`).

## Validation d'une compétence conditionnée à une maîtrise

- **Date :** 2026. Choix du club.
- **Décision :** un bloc qui a des exercices de maîtrise actifs ne se valide que si l'élève en a acquis au moins un, hors entraînement.

## Programme construit d'abord avec la base

- **Date :** 2026. Choix du club.
- **Décision :** « + Ajouter des exercices des compétences » ; un exercice venu de la base garde son intitulé et reçoit ses critères, seuls durée et consignes se retouchent.
- **Conséquences :** l'« exercice libre » (échauffement, nage) reste la saisie d'avant, avec une phase facultative depuis V55 (choix du club, 2026).

## Exercice libre noté (choix révisé)

- **Date :** 2026, V57. Choix révisé.
- **Contexte :** un exercice libre ne servait qu'à étiqueter le programme.
- **Décision :** un exercice libre qui a une phase et des critères sert aussi à noter ces critères.
- **Conséquences :** le programme se remplaçant d'un bloc, la note copie intitulé et phase (`evaluation.exercice_libre`, `evaluation.phase_exercice`) au lieu d'un lien. Un exercice libre sans phase ne fait toujours qu'étiqueter le programme.

## Exercice hors liste noté dans la grille

- **Date :** 2026-10-19. Demande d'un moniteur : noter un exercice non prévu, ni dans la base de la formation ni au programme de la séance.
- **Décision :** le choix de l'exercice propose « Autre exercice (hors liste) » : intitulé et phase saisis sur place, copiés dans la note comme un exercice libre (`exercice_libre`, `phase_exercice`, pas de migration).
- **Conséquences :** même règle des phases ; ne remplace pas les exercices de maîtrise obligatoires. Un exercice libre retiré du programme après une note prise hors ligne n'est plus refusé : la note garde la phase saisie.

## Critère de réussite et schéma des exercices libres

- **Date :** 2026, V58.
- **Décision :** un exercice libre reçoit son critère de réussite et son schéma, dans `schema_programme`, rattachée à la séance.
- **Conséquences :** l'image est copiée si l'exercice est repris d'une autre séance et effacée un jour après n'être plus citée.

## Ligne « Programme d'exercices » retirée de la vue globale

- **Date :** 2026.
- **Contexte :** une ligne « Programme d'exercices » figurait en tête du tableau de la vue globale.
- **Décision :** retirée, jugée inutile par le club. Le programme est signalé sous chaque date (« programme : 3 »).

## Parcours de formation

- **Date :** 2026, V64 à V70. Choix du club : « un vrai cursus de niveau ».
- **Décision :** conseils, photos et vidéos (liens) par exercice ; exercices rattachés aux périodes des progressions types.
- **Écarté :** un découpage séance par séance. Le découpage reste par mois (choix de 2026 maintenu).
- **Conséquences :** V65/V67/V69 remplissent conseils et périodes de V22 sans changer les blocs des périodes. V66/V68/V70 complètent les schémas pour que chaque exercice ait le sien. Photos et vidéos restent à fournir par le club.

## Schémas de la base

- **Date :** 2026, V52 (table), V53 (N1), V60 (N2), V62 (N3).
- **Décision :** N1 découpé dans le document du club (compétences 1 à 8 seulement) ; N2 et N3 dessinés en Java2D par des outils hors de `mvn test`.
- **Conséquences :** ces outils et migrations ne se relancent pas pour corriger un schéma déjà en base : l'écran d'admin sert à ça.
