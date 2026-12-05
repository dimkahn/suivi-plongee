-- ============================================================
--  NT « non travaillé » sur une séance (choix du club, 2026-12-05) :
--  annule les notes du critère sur cette séance, ou dit seulement que
--  le thème n'y a pas été travaillé. La ligne porte l'état d'avant la
--  séance (statut) et non_travaille = true. Les notes d'avant restent
--  de simples états (false).
-- ============================================================

ALTER TABLE evaluation ADD COLUMN non_travaille BOOLEAN DEFAULT FALSE NOT NULL;
