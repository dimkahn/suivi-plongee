package fr.club.plongee.formation.domain;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Dernier envoi par e-mail des palanquées d'un groupe pour une séance, et
 * si elles ont changé depuis : l'écran rappelle alors de renvoyer.
 */
@Entity
public class EnvoiPalanqueesSeance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "seance_id", nullable = false)
    private Long seanceId;

    @Column(name = "groupe_id", nullable = false)
    private Long groupeId;

    private LocalDateTime envoyeesLe;

    @Column(nullable = false)
    private boolean modifieesDepuisEnvoi;

    protected EnvoiPalanqueesSeance() {
    }

    public EnvoiPalanqueesSeance(Long seanceId, Long groupeId) {
        this.seanceId = seanceId;
        this.groupeId = groupeId;
    }

    public Long getGroupeId() {
        return groupeId;
    }

    public LocalDateTime getEnvoyeesLe() {
        return envoyeesLe;
    }

    public boolean isModifieesDepuisEnvoi() {
        return modifieesDepuisEnvoi;
    }

    /** Les palanquées viennent d'être enregistrées : changées depuis l'envoi, s'il y en a eu un. */
    public void modifiees() {
        modifieesDepuisEnvoi = envoyeesLe != null;
    }

    public void envoyees(LocalDateTime le) {
        envoyeesLe = le;
        modifieesDepuisEnvoi = false;
    }
}
