package fr.club.plongee.formation.repository;

import fr.club.plongee.formation.domain.PalanqueeSeance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PalanqueeSeanceRepository extends JpaRepository<PalanqueeSeance, Long> {

    /** Les palanquées de tous les groupes de la séance, groupe par groupe, dans l'ordre des numéros. */
    @Query("""
           select p from PalanqueeSeance p
             join fetch p.groupe g
            where p.seance.id = :seanceId
            order by g.ordre, g.id, p.numero
           """)
    List<PalanqueeSeance> deLaSeance(@Param("seanceId") Long seanceId);
}
