package fr.club.plongee.evaluation.repository;

import fr.club.plongee.evaluation.domain.Evaluation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface EvaluationRepository extends JpaRepository<Evaluation, Long> {

    /**
     * Sous-requête : un NT « non travaillé » pris après la note {@code e}, sur
     * le même critère, la même séance et le même suivi, l'annule.
     */
    String PAS_ANNULEE = """
            select nt.id from Evaluation nt
             where nt.nonTravaille = true and nt.id > e.id
               and nt.cursus = e.cursus and nt.critere = e.critere
               and nt.seance = e.seance and nt.entrainement = e.entrainement)""";

    java.util.Optional<Evaluation> findByReferenceClient(String referenceClient);

    boolean existsByMoniteurId(Long moniteurId);
    boolean existsByCursusId(Long cursusId);
    boolean existsBySeanceId(Long seanceId);

    /** Feuille de présence : [cursusId, nombre de notes] des élèves notés sur cette séance. */
    @Query("""
           select e.cursus.id, count(e) from Evaluation e
            where e.seance.id = :seanceId
            group by e.cursus.id
           """)
    List<Object[]> compterParCursusPourSeance(@Param("seanceId") Long seanceId);

    /** Synthèse d'une séance : toutes les notes prises sur cette séance, dans l'ordre de saisie. */
    @Query("""
           select e from Evaluation e
             join fetch e.cursus cu
             join fetch cu.referentiel r
             join fetch e.critere c
             join fetch c.bloc b
             join fetch e.moniteur m
             left join fetch e.exercice x
             left join fetch e.saisiPar sp
            where e.seance.id = :seanceId
            order by e.id
           """)
    List<Evaluation> deLaSeance(@Param("seanceId") Long seanceId);
    boolean existsByCritereId(Long critereId);
    boolean existsByCritere_BlocId(Long blocId);
    boolean existsByExerciceId(Long exerciceId);

    /** Dernière note d'un critère dans un suivi (milieu naturel ou entraînement). */
    java.util.Optional<Evaluation> findFirstByCursusIdAndCritereIdAndEntrainementOrderByIdDesc(
            Long cursusId, Long critereId, boolean entrainement);

    /**
     * Etat courant de la grille : la derniere evaluation saisie pour chaque critere.
     * La table etant en ajout seul, le plus grand id est le plus recent.
     * Les notes d'entrainement (N2/N3 en piscine ou fosse) n'en font pas partie.
     */
    default List<Evaluation> etatCourant(Long cursusId) {
        return derniereParCritere(cursusId, false);
    }

    /** Etat courant du suivi d'entrainement en piscine et fosse (N2/N3). */
    default List<Evaluation> etatEntrainement(Long cursusId) {
        return derniereParCritere(cursusId, true);
    }

    @Query("""
           select e from Evaluation e
             join fetch e.critere c
             join fetch e.moniteur m
             left join fetch e.exercice x
            where e.id in (
                  select max(e2.id) from Evaluation e2
                   where e2.cursus.id = :cursusId and e2.entrainement = :entrainement
                   group by e2.critere.id)
           """)
    List<Evaluation> derniereParCritere(@Param("cursusId") Long cursusId,
                                        @Param("entrainement") boolean entrainement);

    /** Notes d'un critère prises hors d'une séance, de la plus récente à la plus ancienne. */
    @Query("""
           select e from Evaluation e
            where e.cursus.id = :cursusId and e.critere.id = :critereId
              and e.entrainement = :entrainement
              and (e.seance is null or e.seance.id <> :seanceId)
            order by e.id desc
           """)
    List<Evaluation> horsSeance(@Param("cursusId") Long cursusId, @Param("critereId") Long critereId,
                                @Param("entrainement") boolean entrainement, @Param("seanceId") Long seanceId);

    /** Historique complet d'un critere, du plus ancien au plus recent. */
    @Query("""
           select e from Evaluation e
             join fetch e.moniteur m
             left join fetch e.exercice x
             left join fetch e.saisiPar sp
            where e.cursus.id = :cursusId and e.critere.id = :critereId
            order by e.saisiLe
           """)
    List<Evaluation> historique(@Param("cursusId") Long cursusId,
                                @Param("critereId") Long critereId);

    /**
     * Historique complet de tous les criteres d'un cursus, pour la vue
     * globale d'un eleve (une colonne par seance, comme l'onglet individuel
     * du tableur qu'elle remplace).
     */
    @Query("""
           select e from Evaluation e
             join fetch e.moniteur m
             left join fetch e.seance s
             left join fetch e.exercice x
            where e.cursus.id = :cursusId
            order by e.critere.id, e.saisiLe
           """)
    List<Evaluation> historiqueCursus(@Param("cursusId") Long cursusId);

    @Query("""
           select count(e) from Evaluation e
            where e.cursus.id = :cursusId
              and e.critere.bloc.id = :blocId
              and e.statut = fr.club.plongee.evaluation.domain.StatutAcquisition.ACQUIS
              and e.id in (select max(e2.id) from Evaluation e2
                            where e2.cursus.id = :cursusId and e2.entrainement = false
                            group by e2.critere.id)
           """)
    long compterAcquisDuBloc(@Param("cursusId") Long cursusId, @Param("blocId") Long blocId);

    /**
     * Au moins un exercice de maîtrise (de la base ou libre) noté acquis sur
     * un critère du bloc, hors entraînement (choix du club, 2026).
     */
    @Query("""
           select count(e) > 0 from Evaluation e
             left join e.exercice x
            where e.cursus.id = :cursusId
              and e.critere.bloc.id = :blocId
              and e.entrainement = false
              and e.statutExercice = fr.club.plongee.evaluation.domain.StatutAcquisition.ACQUIS
              and (x.phase = fr.club.plongee.referentiel.domain.PhaseExercice.MAITRISE
                   or e.phaseExercice = fr.club.plongee.referentiel.domain.PhaseExercice.MAITRISE)
              and not exists (""" + PAS_ANNULEE + """
           """)
    boolean maitriseAcquiseDansLeBloc(@Param("cursusId") Long cursusId, @Param("blocId") Long blocId);

    /** Exercices de maîtrise de la base, tous différents, notés acquis dans le bloc, hors entraînement. */
    @Query("""
           select distinct x.id from Evaluation e join e.exercice x
            where e.cursus.id = :cursusId
              and e.critere.bloc.id = :blocId
              and e.entrainement = false
              and e.statutExercice = fr.club.plongee.evaluation.domain.StatutAcquisition.ACQUIS
              and x.phase = fr.club.plongee.referentiel.domain.PhaseExercice.MAITRISE
              and not exists (""" + PAS_ANNULEE + """
           """)
    List<Long> exercicesDeMaitriseAcquis(@Param("cursusId") Long cursusId, @Param("blocId") Long blocId);

    /** Exercices libres de maîtrise (par intitulé) notés acquis dans le bloc, hors entraînement. */
    @Query("""
           select count(distinct e.exerciceLibre) from Evaluation e
            where e.cursus.id = :cursusId
              and e.critere.bloc.id = :blocId
              and e.entrainement = false
              and e.exercice is null
              and e.statutExercice = fr.club.plongee.evaluation.domain.StatutAcquisition.ACQUIS
              and e.phaseExercice = fr.club.plongee.referentiel.domain.PhaseExercice.MAITRISE
              and not exists (""" + PAS_ANNULEE + """
           """)
    long compterExercicesLibresDeMaitriseAcquis(@Param("cursusId") Long cursusId, @Param("blocId") Long blocId);
}
