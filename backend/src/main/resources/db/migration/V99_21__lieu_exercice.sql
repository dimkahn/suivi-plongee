-- ============================================================
--  Lieu, profondeur et matériel d'un exercice de la base (choix du
--  club, 2026, relecture du N1 pour la piscine et la fosse).
--
--  lieu : le plus simple où l'exercice se fait (AU_SEC, PISCINE,
--  FOSSE, MILIEU_NATUREL) ; un exercice de piscine se fait aussi en
--  fosse et en milieu naturel. profondeur_min : la profondeur d'eau
--  qu'il demande, en mètres, comparée à celle de la séance pour
--  prévenir le moniteur qui prépare son programme. materiel : à
--  prévoir pour la séance. Tous facultatifs : remplis pour le N1 par
--  V99_22, à compléter depuis /admin/exercices.
-- ============================================================

ALTER TABLE exercice_competence ADD COLUMN lieu VARCHAR(20);
ALTER TABLE exercice_competence ADD COLUMN profondeur_min INTEGER;
ALTER TABLE exercice_competence ADD COLUMN materiel TEXT;
