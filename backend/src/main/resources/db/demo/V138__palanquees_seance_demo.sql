-- ============================================================
--  Demo : de quoi composer les palanquees de la piscine du lundi
--  14 septembre 2026 (video M27). Anis, Lea, Yanis et Hugo, du
--  groupe Debutants, y sont deja notes presents (V107) ; Tiago (e1),
--  Flora (e2) et Gwendoline (e3) repondent presents a la soiree, et
--  les Debutants ont trois exercices au programme. Aucune palanquee :
--  la video les compose. Noms fictifs, profil dev seulement.
-- ============================================================

INSERT INTO disponibilite_encadrant (saison_id, date_soiree, utilisateur_id, reponse, saisi_par_id)
SELECT s.id, DATE '2026-09-14', u.id, 'PRESENT', u.id
  FROM saison s
  JOIN utilisateur u ON u.email IN ('e1@club.fr', 'e2@club.fr', 'e3@club.fr')
 WHERE s.libelle = '2026-2027';

INSERT INTO exercice_seance (seance_id, groupe_id, ordre, intitule, consignes, duree_minutes)
SELECT se.id, g.id, x.ordre, x.intitule, x.consignes, x.duree
  FROM saison s
  JOIN seance se ON se.saison_id = s.id AND se.date_seance = DATE '2026-09-14' AND se.lieu = 'Piscine'
  JOIN groupe_entrainement g ON g.saison_id = s.id AND g.nom = 'Débutants'
  JOIN (VALUES (1, 'Échauffement : 200 m de palmes', 'Palmage ventral, masque et tuba.', 10),
               (2, 'Vidage de masque', 'Par deux, à 2 m : un vidage partiel puis un complet.', 15),
               (3, 'Remontée en expiration', 'Depuis 3 m, en soufflant doucement, regard vers la surface.', 15)
       ) AS x(ordre, intitule, consignes, duree) ON TRUE
 WHERE s.libelle = '2026-2027';
