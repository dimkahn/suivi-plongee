package fr.club.plongee.referentiel.domain;

/**
 * Lieu le plus simple où un exercice de la base se fait, du plus simple au
 * plus exigeant : un exercice faisable en piscine l'est aussi en fosse et en
 * milieu naturel (choix du club, 2026). La profondeur qu'il demande est à
 * part ({@code ExerciceCompetence.profondeurMin}).
 */
public enum LieuExercice {
    /** Au bord du bassin, en salle, au bateau. */
    AU_SEC,
    PISCINE,
    FOSSE,
    /** Mer, lac, carrière. */
    MILIEU_NATUREL
}
