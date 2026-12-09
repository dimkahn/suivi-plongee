-- ============================================================
--  N1 PE20 relu pour la piscine et la fosse (demande du club,
--  décembre 2026). Le N1 se valide au bassin, dans les 6 m (MFT) :
--
--  1. Exercices réécrits pour se faire en piscine ou en fosse, la
--     version en milieu naturel restant décrite : 3.9, 4.9 et 7.7
--     (obligatoires), 6.9, 7.4, 7.8 ; consignes de mer adaptées au
--     bassin (9.2, 9.8, 9.9, 8.8) ; profondeurs données pour le grand
--     bain ou la fosse (6.3, 6.4, 6.5, 9.5). Chaque réécriture ne
--     touche que l'exercice resté tel que V51 l'avait installé
--     (même intitulé) : une modification faite depuis /admin/exercices
--     est gardée.
--  2. « Ventilation sur tuba et vidage du tuba » reçoit son exercice
--     de maîtrise : 5.8 y ajoute un parcours en PMT, et devient
--     obligatoire.
--  3. Sécurité : ne pas enchaîner apnées et remontée en expiration
--     dans la même séance (conseils de 5.6, 10.4, 10.7).
--  4. Lieu (le plus simple où l'exercice se fait), profondeur
--     demandée et matériel des 90 exercices (colonnes de V99_21),
--     écrits seulement là où l'écran d'admin n'a rien mis.
--  5. Progression type : la panne d'air et les procédures de sécurité
--     dès novembre, le tour d'horizon dès septembre, ce qui demande de
--     la profondeur regroupé dans la période de fosse, et les
--     exercices devenus faisables au bassin avant mai. Seuls les
--     exercices déplacés changent de période.
--
--  Les notes déjà prises gardent leur exercice, leur phase et leur
--  état.
-- ============================================================

-- Exercices du N1 PE20, désignés par leur numéro.
CREATE TABLE exercice_n1_v99_22 (id BIGINT PRIMARY KEY, numero VARCHAR(10) NOT NULL);
INSERT INTO exercice_n1_v99_22 (id, numero)
SELECT e.id, e.numero
  FROM exercice_competence e
  JOIN bloc_competence b ON b.id = e.bloc_id
  JOIN referentiel r ON r.id = b.referentiel_id
 WHERE r.niveau = 'N1' AND r.version_mft = 'PE20 (2025-12)';

-- ---------- 1. Exercices réécrits pour le bassin ----------

CREATE TABLE reecriture_n1 (
    numero          VARCHAR(10) PRIMARY KEY,
    ancien_intitule VARCHAR(200) NOT NULL,
    intitule        VARCHAR(200) NOT NULL,
    deroulement     TEXT NOT NULL,
    critere_reussite TEXT NOT NULL,
    conseils        TEXT
);

INSERT INTO reecriture_n1 (numero, ancien_intitule, intitule, deroulement, critere_reussite, conseils) VALUES
('3.9', 'Descente en milieu naturel', 'Descente derrière le GP jusqu''à 6 m',
 'Fosse : le long du bout de descente, derrière le GP, jusqu''à 6 m, équilibrage à chaque mètre et arrêt au signe du GP. En milieu naturel : le long du mouillage ou en pleine eau, jusqu''à la profondeur de la plongée.',
 'Descente maîtrisée, oreilles équilibrées, proche du GP.',
 'Descendre lentement, élèves à portée de main du GP, le long du bout la première fois. Arrêter la descente au moindre signe de gêne aux oreilles. En mer, la descente est aussi le moment où la palanquée se sépare : regrouper avant de partir.'),
('4.9', 'Exploration derrière le GP', 'Évolution derrière le GP',
 'Grand bain ou fosse : parcours derrière le GP entre plots et cerceaux, le long de la paroi, en changeant de profondeur quand le fond le permet. L''élève tient la profondeur et la distance indiquées au briefing, palmage sans contact avec le fond ni la paroi. En milieu naturel : même évolution sur toute la plongée.',
 'Proximité du GP et profondeur tenues tout le parcours, aucun contact.',
 'Annoncer au briefing la distance à tenir (à portée de main) et se retourner souvent. L''élève se laisse distancer quand il regarde le fond ou les plots : rappeler la règle. Un contact avec le fond indique un mauvais lestage ou une assiette à reprendre (4.6, 6.4).'),
('6.9', 'Exploration avec variations de profondeur', 'Évolution avec variations de profondeur',
 'Fosse : parcours derrière le GP qui monte et descend entre 2 et 6 m (paliers, paroi). L''élève ajuste son gilet seul, sans palmer pour compenser. En milieu naturel : même travail au fil du relief.',
 'Ni contact ni palmage pour compenser un mauvais réglage.',
 'Rappeler que le volume du gilet varie avec la profondeur : purger en remontant, injecter en descendant, avant d''arriver. Un élève qui palme vers le bas pour rester à sa profondeur a trop d''air : le faire purger.'),
('7.4', 'Stabilisation au-dessus d''un fond de sable', 'Stabilisation au-dessus du fond',
 'Fond du grand bain ou de la fosse, objets figurant un fond fragile posés au fond. Stabilisation à 50 cm au-dessus, puis déplacement lent et demi-tour. En milieu naturel : au-dessus d''un fond de sable, vers 6 m.',
 'Aucun contact ni appui ; en milieu naturel, aucun nuage de sédiment.',
 'Stabiliser l''élève avant le déplacement ; s''il touche, remonter d''un mètre et repartir. En mer, le sable révèle le moindre coup de palme vers le bas : regarder derrière l''élève.'),
('7.7', 'Plongée d''exploration évaluée', 'Parcours sans contact évalué',
 'Grand bain ou fosse : parcours complet derrière le GP au-dessus d''objets figurant un fond fragile (plots, cerceaux, éléments lestés), le long de la paroi et à mi-profondeur. Le GP observe sans corriger : appuis, contacts, palmage, distance aux objets. En milieu naturel : sur toute une plongée d''exploration.',
 'Aucun appui, contact ou dérangement.',
 'Le GP observe sans corriger pendant le parcours : les remarques se font au débriefing. Être exigeant sur les appuis « pour se reposer » : on se stabilise au gilet. Changer la disposition des objets d''une séance à l''autre.'),
('7.8', 'Évolution près d''un tombant ou d''un herbier', 'Évolution le long d''une paroi',
 'Fosse : déplacement le long de la paroi à un mètre au moins, en montant et en descendant, demi-tour sans toucher. En milieu naturel : le long d''un tombant ou d''un herbier.',
 'Distance tenue sans toucher la paroi.',
 'Attention aux palmes quand l''élève se retourne : c''est là que la paroi est touchée. Faire le demi-tour en pivotant au poumon ballast, palmes loin de la paroi.'),
('9.9', 'Perte de palanquée', 'Perte de palanquée',
 'Procédure briefée avant. Grand bain ou fosse : à un signal, l''élève ferme les yeux ou se retourne 10 secondes pendant que le moniteur s''éloigne hors de sa vue (derrière un équipier, une paroi, à l''autre bout du bassin). L''élève cherche du regard une minute au plus, sans descendre, remonte seul à vitesse contrôlée et se signale en surface.',
 'Procédure appliquée calmement, sans recherche en profondeur.',
 'Sécurité assurée par un second encadrant qui garde l''élève en vue. Recherche courte, sans descendre, puis remontée à vitesse contrôlée, tour d''horizon et signalement en surface. Rappeler qu''en mer la palanquée se retrouve en surface.'),
('9.2', 'Remontée contrôlée avec repère', 'Remontée contrôlée avec repère',
 'Le long d''un bout, depuis le fond du grand bain puis depuis 6 m en fosse, moniteur en face. Signe « monter », regard vers la surface, main sur la purge, palmage doux, purges courtes et régulières.',
 'Vitesse régulière, aucune accélération près de la surface.',
 NULL),
('9.8', 'Remontée complète en palanquée', 'Remontée complète en palanquée',
 'Signe du GP, remontée groupée, palier simulé, tour d''horizon, gilet gonflé, OK au DP (au bord du bassin, au bateau en mer).',
 'Cohésion de la palanquée et sécurité en surface.',
 NULL),
('8.8', 'Évaluation de la réalisation', 'Évaluation de la réalisation',
 'Au cours d''une plongée, l''élève annonce spontanément mi-pression, réserve ou froid au bon moment. Au bassin, où la pression baisse peu, la pression d''annonce est fixée au briefing ou donnée par une carte-consigne.',
 'Annonce exacte et prompte, sans questionnement du GP.',
 NULL),
('6.3', 'Gilet le long d''un repère', 'Gilet le long d''un repère',
 'Bout vertical gradué, repère à mi-profondeur : 2 m au grand bain, 4 m en fosse. Petites injections, attendre 3 à 5 s avant de corriger, affiner au poumon ballast.',
 '1 min à ± 1 m sans tenir le bout.',
 NULL),
('6.4', 'Gilet en pleine eau', 'Gilet en pleine eau',
 'Même exercice que 6.3, sans repère visuel, profondeur lue sur l''instrument : à mi-profondeur d''un grand bain de 4 m, ou à 4 m en fosse.',
 '1 min à ± 1 m.',
 NULL),
('6.5', '± 1 m au poumon ballast seul', '± 1 m au poumon ballast seul',
 'Stabilisé au gilet à mi-profondeur (2 m au grand bain, 4 m en fosse). Au signe « monter », poumons plus pleins ; au signe « descendre », poumons plus vides, sans toucher au gilet.',
 'Écart contrôlé d''1 m dans les deux sens, sans apnée.',
 NULL),
('9.5', 'Palier en pleine eau', 'Palier en pleine eau',
 'Palier simulé à 3 m, sans bout, en fosse ou au grand bain s''il fait 4 m au moins ; profondeur lue régulièrement sur l''instrument. Lien avec la table fédérale et l''ordinateur.',
 '± 1 m pendant toute la durée annoncée.',
 NULL),
('2.5', 'Départ plage', 'Départ plage',
 'Plage ou mise à l''eau en pente ; au bassin, escalier ou plan incliné du petit bain. Entrer jusqu''à mi-cuisse, chausser les palmes en s''appuyant sur le binôme, reculer ou se coucher sur le dos vers le large.',
 'Aucune chute, entraide spontanée.',
 NULL),
('5.8', 'Ventilation sous effort modéré', 'Ventilation sous effort, en surface et en immersion',
 'En PMT : 50 m de palmage soutenu sur tuba, avec un canard et un vidage du tuba à chaque longueur. Puis en scaphandre : palmage contre une résistance (moniteur qui retient l''élève par le gilet), comme face à un léger courant, puis récupération.',
 'Tuba vidé sans reprise d''eau, rythme retrouvé rapidement, aucun essoufflement.',
 'Doser la résistance : on cherche un effort modéré, pas un essoufflement. Lâcher au moindre signe d''essoufflement et faire récupérer : arrêt, expiration longue. En PMT, vidage du tuba par une expiration franche en sortant du canard, puis première inspiration prudente.');

UPDATE exercice_competence
   SET intitule = (SELECT w.intitule FROM reecriture_n1 w JOIN exercice_n1_v99_22 x ON x.numero = w.numero
                    WHERE x.id = exercice_competence.id),
       deroulement = (SELECT w.deroulement FROM reecriture_n1 w JOIN exercice_n1_v99_22 x ON x.numero = w.numero
                       WHERE x.id = exercice_competence.id),
       critere_reussite = (SELECT w.critere_reussite FROM reecriture_n1 w JOIN exercice_n1_v99_22 x ON x.numero = w.numero
                            WHERE x.id = exercice_competence.id),
       conseils = COALESCE((SELECT w.conseils FROM reecriture_n1 w JOIN exercice_n1_v99_22 x ON x.numero = w.numero
                             WHERE x.id = exercice_competence.id), conseils)
 WHERE EXISTS (SELECT 1 FROM reecriture_n1 w JOIN exercice_n1_v99_22 x ON x.numero = w.numero
                WHERE x.id = exercice_competence.id AND w.ancien_intitule = exercice_competence.intitule);

DROP TABLE reecriture_n1;

-- ---------- 2. Maîtrise de la ventilation sur tuba ----------

INSERT INTO exercice_competence_critere (exercice_id, critere_id)
SELECT x.id, c.id
  FROM exercice_n1_v99_22 x
  JOIN exercice_competence e ON e.id = x.id
  JOIN critere c ON c.bloc_id = e.bloc_id
 WHERE x.numero = '5.8' AND c.savoir_faire = 'Ventilation sur tuba et vidage du tuba'
   AND NOT EXISTS (SELECT 1 FROM exercice_competence_critere ec WHERE ec.exercice_id = x.id AND ec.critere_id = c.id);

UPDATE exercice_competence SET obligatoire = TRUE
 WHERE phase = 'MAITRISE' AND id IN (SELECT id FROM exercice_n1_v99_22 WHERE numero = '5.8');

-- ---------- 3. Apnées et remontée en expiration ----------

UPDATE exercice_competence
   SET conseils = conseils || ' Ne pas enchaîner dans la même séance ces apnées et une remontée en expiration (9.6, 9.7).'
 WHERE conseils IS NOT NULL AND conseils NOT LIKE '%remontée en expiration%'
   AND id IN (SELECT id FROM exercice_n1_v99_22 WHERE numero IN ('5.6', '10.4', '10.7'));

-- ---------- 4. Lieu, profondeur et matériel ----------

CREATE TABLE lieu_n1 (
    numero     VARCHAR(10) PRIMARY KEY,
    lieu       VARCHAR(20) NOT NULL,
    profondeur INTEGER,
    materiel   TEXT
);

INSERT INTO lieu_n1 (numero, lieu, profondeur, materiel) VALUES
-- Compétence 1 : S'équiper et se déséquiper
('1.1', 'AU_SEC', NULL, 'Un bloc, un gilet et un détendeur par élève.'),
('1.2', 'AU_SEC', NULL, 'Équipement complet par élève.'),
('1.3', 'AU_SEC', NULL, 'Bloc, bac d''eau douce, produit désinfectant pour les embouts.'),
('1.4', 'PISCINE', 2, 'Plombs de 1 kg en réserve, carnets de plongée.'),
('1.5', 'PISCINE', 2, NULL),
('1.6', 'AU_SEC', NULL, 'Équipement complet, espace délimité au bord, chronomètre.'),
('1.7', 'AU_SEC', NULL, 'Équipements préparés avec une anomalie (inflateur débranché, robinet fermé, joint retiré).'),
('1.8', 'PISCINE', 2, NULL),
('1.9', 'AU_SEC', NULL, 'Matériel personnel de l''élève, plombs de 1 kg.'),
-- Compétence 2 : Se mettre à l'eau et sortir de l'eau
('2.1', 'PISCINE', 2, 'Palmes, masque et tuba.'),
('2.2', 'PISCINE', 3, NULL),
('2.3', 'PISCINE', 2, NULL),
('2.4', 'PISCINE', 3, 'Plot de départ, boudin ou plongeoir bas.'),
('2.5', 'PISCINE', NULL, NULL),
('2.6', 'PISCINE', 2, 'Échelle du bassin, ceinture de lest.'),
('2.7', 'PISCINE', 3, NULL),
('2.8', 'PISCINE', 3, 'Bouée ou bout tendu en surface.'),
('2.9', 'PISCINE', 2, 'Échelle du bassin.'),
-- Compétence 3 : S'immerger
('3.1', 'PISCINE', 2, 'Bout lesté.'),
('3.2', 'PISCINE', 3, 'Bout lesté.'),
('3.3', 'PISCINE', 2, NULL),
('3.4', 'PISCINE', 3, NULL),
('3.5', 'FOSSE', 5, 'Profondimètre ou ordinateur.'),
('3.6', 'PISCINE', 3, NULL),
('3.7', 'PISCINE', 4, NULL),
('3.8', 'PISCINE', 3, NULL),
('3.9', 'FOSSE', 6, 'Bout de descente.'),
-- Compétence 4 : Se propulser
('4.1', 'PISCINE', NULL, 'Palmes.'),
('4.2', 'PISCINE', NULL, 'Palmes, masque et tuba.'),
('4.3', 'PISCINE', 2, NULL),
('4.4', 'PISCINE', NULL, 'Palmes, masque et tuba.'),
('4.5', 'PISCINE', NULL, NULL),
('4.6', 'PISCINE', 3, 'Cerceaux lestés, plots.'),
('4.7', 'PISCINE', 2, 'Palmes, masque et tuba.'),
('4.8', 'PISCINE', NULL, 'Plot ou bouée marquant l''arrivée.'),
('4.9', 'PISCINE', 3, 'Plots, cerceaux lestés.'),
-- Compétence 5 : Se ventiler
('5.1', 'PISCINE', NULL, 'Masque et tuba.'),
('5.2', 'PISCINE', 2, NULL),
('5.3', 'PISCINE', 2, NULL),
('5.4', 'PISCINE', 2, NULL),
('5.5', 'PISCINE', 2, NULL),
('5.6', 'PISCINE', 3, NULL),
('5.7', 'PISCINE', 3, NULL),
('5.8', 'PISCINE', 2, 'Palmes, masque et tuba, puis équipement complet.'),
('5.9', 'PISCINE', 3, NULL),
-- Compétence 6 : S'équilibrer
('6.1', 'PISCINE', 2, NULL),
('6.2', 'PISCINE', 3, NULL),
('6.3', 'PISCINE', 3, 'Bout vertical gradué et lesté.'),
('6.4', 'PISCINE', 4, 'Profondimètre ou ordinateur.'),
('6.5', 'PISCINE', 4, NULL),
('6.6', 'FOSSE', 6, 'Profondimètre ou ordinateur.'),
('6.7', 'FOSSE', 6, 'Profondimètre ou ordinateur.'),
('6.8', 'FOSSE', 5, NULL),
('6.9', 'FOSSE', 6, NULL),
-- Compétence 7 : Respecter le milieu et l'environnement
('7.1', 'AU_SEC', NULL, 'Charte internationale du plongeur responsable, photos d''espèces locales.'),
('7.2', 'PISCINE', 3, 'Objets lestés figurant un fond fragile.'),
('7.3', 'PISCINE', 2, NULL),
('7.4', 'PISCINE', 3, 'Objets lestés figurant un fond fragile.'),
('7.5', 'MILIEU_NATUREL', NULL, NULL),
('7.6', 'MILIEU_NATUREL', NULL, 'Guide d''identification des espèces, carnets de plongée.'),
('7.7', 'PISCINE', 3, 'Objets lestés figurant un fond fragile, plots, cerceaux.'),
('7.8', 'FOSSE', 5, NULL),
('7.9', 'MILIEU_NATUREL', NULL, NULL),
-- Compétence 8 : Communiquer
('8.1', 'AU_SEC', NULL, NULL),
('8.2', 'PISCINE', NULL, NULL),
('8.3', 'PISCINE', 3, NULL),
('8.4', 'PISCINE', 3, NULL),
('8.5', 'PISCINE', 3, NULL),
('8.6', 'PISCINE', 3, 'Cartes-consignes plastifiées, plots.'),
('8.7', 'PISCINE', 3, NULL),
('8.8', 'PISCINE', 3, 'Cartes-consignes de pression.'),
('8.9', 'PISCINE', 3, NULL),
-- « 9 » du document : Retourner en surface
('9.1', 'AU_SEC', NULL, 'Ballon ou bouteille en plastique.'),
('9.2', 'PISCINE', 4, 'Bout lesté.'),
('9.3', 'PISCINE', NULL, NULL),
('9.4', 'FOSSE', 5, 'Ordinateur ou profondimètre.'),
('9.5', 'PISCINE', 4, 'Ordinateur ou profondimètre.'),
('9.6', 'PISCINE', 4, NULL),
('9.7', 'FOSSE', 6, NULL),
('9.8', 'PISCINE', 4, NULL),
('9.9', 'PISCINE', 3, NULL),
-- « 10 » du document : Évoluer en sécurité
('10.1', 'AU_SEC', NULL, 'Un détendeur avec octopus.'),
('10.2', 'PISCINE', 3, NULL),
('10.3', 'PISCINE', 3, NULL),
('10.4', 'PISCINE', 3, NULL),
('10.5', 'PISCINE', 3, NULL),
('10.6', 'PISCINE', 3, 'Cartes-consignes de pression.'),
('10.7', 'PISCINE', 3, NULL),
('10.8', 'PISCINE', 3, 'Cartes des incidents à tirer au sort.'),
('10.9', 'PISCINE', 3, NULL);

UPDATE exercice_competence
   SET lieu = (SELECT l.lieu FROM lieu_n1 l JOIN exercice_n1_v99_22 x ON x.numero = l.numero
                WHERE x.id = exercice_competence.id),
       profondeur_min = (SELECT l.profondeur FROM lieu_n1 l JOIN exercice_n1_v99_22 x ON x.numero = l.numero
                          WHERE x.id = exercice_competence.id),
       materiel = COALESCE(materiel, (SELECT l.materiel FROM lieu_n1 l JOIN exercice_n1_v99_22 x ON x.numero = l.numero
                                       WHERE x.id = exercice_competence.id))
 WHERE lieu IS NULL
   AND id IN (SELECT x.id FROM exercice_n1_v99_22 x JOIN lieu_n1 l ON l.numero = x.numero);

DROP TABLE lieu_n1;

-- ---------- 5. Progression type : exercices déplacés ----------

CREATE TABLE deplacement_n1 (numero VARCHAR(10) PRIMARY KEY, rang INT NOT NULL);
INSERT INTO deplacement_n1 (numero, rang) VALUES
-- Septembre - octobre : le tour d'horizon, rituel de chaque fin d'exercice.
('9.3', 1),
-- Novembre - décembre : flottabilité avec le phoque, charte, physique de la remontée,
-- et les procédures de sécurité (panne d'air) dès les premières immersions.
('6.1', 2), ('6.2', 2), ('7.1', 2), ('9.1', 2), ('10.1', 2), ('10.2', 2), ('10.3', 2),
-- Janvier - février, fosse : ce qui demande de la profondeur.
('3.5', 3), ('3.9', 3), ('7.4', 3), ('9.7', 3), ('2.4', 3), ('2.6', 3), ('10.4', 3), ('10.5', 3), ('10.6', 3),
-- Mars - avril : maîtrises devenues faisables au bassin.
('2.8', 4), ('2.9', 4), ('4.9', 4), ('6.9', 4), ('7.7', 4), ('7.8', 4);

DELETE FROM periode_progression_exercice
 WHERE exercice_id IN (SELECT x.id FROM exercice_n1_v99_22 x JOIN deplacement_n1 d ON d.numero = x.numero)
   AND periode_id IN (SELECT pp.id FROM periode_progression pp
                        JOIN progression_type p ON p.id = pp.progression_id
                       WHERE p.nom = 'N1 – progression type du club'
                         AND p.referentiel_id IN (SELECT id FROM referentiel
                                                   WHERE niveau = 'N1' AND version_mft = 'PE20 (2025-12)'));

INSERT INTO periode_progression_exercice (periode_id, exercice_id)
SELECT pp.id, x.id
  FROM deplacement_n1 d
  JOIN exercice_n1_v99_22 x ON x.numero = d.numero
  JOIN periode_progression pp ON pp.rang = d.rang
  JOIN progression_type p ON p.id = pp.progression_id
  JOIN referentiel r ON r.id = p.referentiel_id
 WHERE r.niveau = 'N1' AND r.version_mft = 'PE20 (2025-12)'
   AND p.nom = 'N1 – progression type du club';

DROP TABLE deplacement_n1;

UPDATE periode_progression
   SET note = 'Piscine puis premières fosses : techniques d''immersion, vidage de masque, lâcher-reprise d''embout, flottabilité, et dès maintenant les procédures de sécurité (panne d''air, essoufflement). Théorie : matériel, pressions, signes.'
 WHERE rang = 2
   AND note = 'Piscine puis premières fosses : techniques d''immersion, vidage de masque, lâcher-reprise d''embout. Théorie : matériel, pressions, signes.'
   AND progression_id IN (SELECT p.id FROM progression_type p JOIN referentiel r ON r.id = p.referentiel_id
                           WHERE r.niveau = 'N1' AND r.version_mft = 'PE20 (2025-12)'
                             AND p.nom = 'N1 – progression type du club');

UPDATE periode_progression
   SET note = 'Plongées en mer ou en lac : départ plage, observation et respect du milieu. Toutes les compétences se valident avant, en piscine ou en fosse.'
 WHERE rang = 5
   AND note = 'Plongées en mer ou en lac : mise à l''eau depuis le bateau, découverte et respect du milieu. Les autres compétences, validables en piscine ou en fosse, sont attendues avant.'
   AND progression_id IN (SELECT p.id FROM progression_type p JOIN referentiel r ON r.id = p.referentiel_id
                           WHERE r.niveau = 'N1' AND r.version_mft = 'PE20 (2025-12)'
                             AND p.nom = 'N1 – progression type du club');

DROP TABLE exercice_n1_v99_22;
