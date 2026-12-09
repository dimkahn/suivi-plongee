package fr.club.plongee.formation.domain;

/** Rôle d'un moniteur dans une palanquée de séance au bassin. */
public enum RolePalanqueeSeance {
    RESPONSABLE("Encadrant responsable"),
    SECOND("Second encadrant"),
    STAGIAIRE("Moniteur stagiaire");

    private final String libelle;

    RolePalanqueeSeance(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
