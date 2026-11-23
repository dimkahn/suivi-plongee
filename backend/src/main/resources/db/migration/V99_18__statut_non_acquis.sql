-- ============================================================
--  Quatrième état d'une note, comme dans le classeur du club
--  (2026-11-23) : NA « non acquis », travaillé mais « ça ne va pas du
--  tout ». NT « non travaillé » (NON_ABORDE) reste l'absence de note.
--  statut_exercice (V56) n'a pas de contrainte : rien à changer.
-- ============================================================

ALTER TABLE evaluation DROP CONSTRAINT ck_statut_acquisition;
ALTER TABLE evaluation ADD CONSTRAINT ck_statut_acquisition
    CHECK (statut IN ('NON_ABORDE', 'NON_ACQUIS', 'EN_COURS', 'ACQUIS'));
