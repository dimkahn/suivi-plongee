package fr.club.plongee.formation.domain;

import fr.club.plongee.planning.domain.GroupeEntrainement;
import fr.club.plongee.securite.domain.Utilisateur;
import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Une palanquée d'une séance au bassin, composée par les encadrants d'un
 * groupe d'entraînement avec les présents : ses encadrants (chacun avec son
 * rôle), ses élèves, et les exercices du programme qu'elle ne fera pas.
 * Sans rapport avec {@link Palanquee} (fiche de sécurité). Pas d'historique :
 * les palanquées d'un groupe se remplacent d'un bloc.
 */
@Entity
public class PalanqueeSeance {

    /** Un encadrant et son rôle dans la palanquée. */
    @Embeddable
    public static class Encadrant {

        @ManyToOne(optional = false, fetch = FetchType.LAZY)
        @JoinColumn(name = "utilisateur_id")
        private Utilisateur utilisateur;

        @Enumerated(EnumType.STRING)
        @Column(nullable = false, length = 20)
        private RolePalanqueeSeance role;

        protected Encadrant() {
        }

        public Encadrant(Utilisateur utilisateur, RolePalanqueeSeance role) {
            this.utilisateur = utilisateur;
            this.role = role;
        }

        public Utilisateur getUtilisateur() {
            return utilisateur;
        }

        public RolePalanqueeSeance getRole() {
            return role;
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "seance_id")
    private Seance seance;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "groupe_id")
    private GroupeEntrainement groupe;

    @Column(nullable = false)
    private int numero;

    @ElementCollection
    @CollectionTable(name = "palanquee_seance_encadrant", joinColumns = @JoinColumn(name = "palanquee_id"))
    @OrderColumn(name = "ordre")
    private List<Encadrant> encadrants = new ArrayList<>();

    @ManyToMany
    @JoinTable(name = "palanquee_seance_eleve",
            joinColumns = @JoinColumn(name = "palanquee_id"),
            inverseJoinColumns = @JoinColumn(name = "eleve_id"))
    @OrderColumn(name = "ordre")
    private List<Eleve> eleves = new ArrayList<>();

    /** Exercices du programme (du groupe ou commun) que cette palanquée ne fera pas. */
    @ElementCollection
    @CollectionTable(name = "palanquee_seance_exercice_exclu", joinColumns = @JoinColumn(name = "palanquee_id"))
    @Column(name = "exercice_id")
    private Set<Long> exercicesExclus = new LinkedHashSet<>();

    public Long getId() {
        return id;
    }

    public Seance getSeance() {
        return seance;
    }

    public void setSeance(Seance seance) {
        this.seance = seance;
    }

    public GroupeEntrainement getGroupe() {
        return groupe;
    }

    public void setGroupe(GroupeEntrainement groupe) {
        this.groupe = groupe;
    }

    public int getNumero() {
        return numero;
    }

    public void setNumero(int numero) {
        this.numero = numero;
    }

    public List<Encadrant> getEncadrants() {
        return encadrants;
    }

    public List<Eleve> getEleves() {
        return eleves;
    }

    public Set<Long> getExercicesExclus() {
        return exercicesExclus;
    }
}
