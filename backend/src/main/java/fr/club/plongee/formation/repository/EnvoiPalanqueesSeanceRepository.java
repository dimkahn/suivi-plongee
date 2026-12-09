package fr.club.plongee.formation.repository;

import fr.club.plongee.formation.domain.EnvoiPalanqueesSeance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EnvoiPalanqueesSeanceRepository extends JpaRepository<EnvoiPalanqueesSeance, Long> {

    List<EnvoiPalanqueesSeance> findBySeanceId(Long seanceId);

    Optional<EnvoiPalanqueesSeance> findBySeanceIdAndGroupeId(Long seanceId, Long groupeId);
}
