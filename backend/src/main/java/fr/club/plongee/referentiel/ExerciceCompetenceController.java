package fr.club.plongee.referentiel;

import fr.club.plongee.commun.RegleMetierException;
import fr.club.plongee.commun.RessourceIntrouvableException;
import fr.club.plongee.evaluation.repository.EvaluationRepository;
import fr.club.plongee.referentiel.domain.BlocCompetence;
import fr.club.plongee.referentiel.domain.Critere;
import fr.club.plongee.referentiel.domain.ExerciceCompetence;
import fr.club.plongee.referentiel.domain.LieuExercice;
import fr.club.plongee.referentiel.domain.PhaseExercice;
import fr.club.plongee.referentiel.repository.BlocCompetenceRepository;
import fr.club.plongee.referentiel.repository.ExerciceCompetenceRepository;
import fr.club.plongee.referentiel.repository.ReferentielRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Base d'exercices d'une version du MFT, compétence par compétence. Lue par
 * les encadrants (programme de séance, notation), modifiée par un ADMIN
 * depuis /admin/exercices. Un exercice déjà noté ne se supprime pas : on le
 * désactive, il reste lisible sur les notes passées.
 */
@RestController
@RequestMapping("/api/referentiels/{referentielId}")
public class ExerciceCompetenceController {

    /**
     * Un exercice de la base ; {@code blocId} : la compétence qu'il travaille ;
     * {@code aSchema} : un schéma se lit sur /api/exercices/{id}/schema ;
     * photos et vidéos se lisent sur la fiche complète, /api/exercices/{id}.
     */
    public record ExerciceVue(Long id, Long blocId, String numero, int ordre, String phase,
                              String intitule, String deroulement, String critereReussite, boolean actif,
                              boolean aSchema,
                              /** Critères de la compétence que l'exercice fait travailler. */
                              List<Long> critereIds,
                              /** Points de vigilance, erreurs fréquentes et remédiation. */
                              String conseils,
                              int nombrePhotos, int nombreVideos,
                              /** Exercice de maîtrise à acquérir pour valider la compétence. */
                              boolean obligatoire,
                              /** Lieu le plus simple où il se fait ; null : non précisé. */
                              String lieu,
                              /** Profondeur d'eau qu'il demande, en mètres ; null : sans exigence. */
                              Integer profondeurMin,
                              /** Matériel à prévoir pour la séance. */
                              String materiel) {

        public static ExerciceVue de(ExerciceCompetence e, Set<Long> avecSchema) {
            return de(e, avecSchema, Map.of());
        }

        public static ExerciceVue de(ExerciceCompetence e, Set<Long> avecSchema,
                                     Map<Long, MediaExerciceService.Compte> medias) {
            MediaExerciceService.Compte compte = medias.getOrDefault(e.getId(), MediaExerciceService.Compte.AUCUN);
            return new ExerciceVue(e.getId(), e.getBloc().getId(), e.getNumero(), e.getOrdre(),
                    e.getPhase().name(), e.getIntitule(), e.getDeroulement(), e.getCritereReussite(), e.isActif(),
                    avecSchema.contains(e.getId()),
                    e.getCriteres().stream()
                            .sorted(java.util.Comparator.comparingInt(Critere::getOrdre))
                            .map(Critere::getId).toList(),
                    e.getConseils(), compte.photos(), compte.videos(), e.isObligatoire(),
                    e.getLieu() == null ? null : e.getLieu().name(), e.getProfondeurMin(), e.getMateriel());
        }
    }

    /**
     * {@code conseils} null : inchangés (écran d'une version précédente) ; vide : effacés.
     * {@code obligatoire} null : inchangé ; vrai pour un exercice de maîtrise seulement.
     * {@code lieu} (nom d'un {@link LieuExercice}), {@code profondeurMin}, {@code materiel} : null,
     * inchangés (écran d'une version précédente) ; vide ou profondeur 0, retirés.
     */
    public record DemandeExercice(String numero, int ordre, @NotNull PhaseExercice phase,
                                  String intitule, String deroulement, String critereReussite,
                                  boolean actif, List<Long> critereIds, String conseils, Boolean obligatoire,
                                  String lieu, Integer profondeurMin, String materiel) {}

    /** Borne de saisie : la profondeur maximale d'un N3. */
    static final int PROFONDEUR_MAX = 60;

    private final ReferentielRepository referentiels;
    private final BlocCompetenceRepository blocs;
    private final ExerciceCompetenceRepository exercices;
    private final EvaluationRepository evaluations;
    private final SchemaExerciceService schemas;
    private final MediaExerciceService medias;

    public ExerciceCompetenceController(ReferentielRepository referentiels, BlocCompetenceRepository blocs,
                                        ExerciceCompetenceRepository exercices, EvaluationRepository evaluations,
                                        SchemaExerciceService schemas, MediaExerciceService medias) {
        this.schemas = schemas;
        this.medias = medias;
        this.referentiels = referentiels;
        this.blocs = blocs;
        this.exercices = exercices;
        this.evaluations = evaluations;
    }

    /** Tous les exercices, désactivés compris (l'écran les distingue). */
    @GetMapping("/exercices")
    @PreAuthorize("hasAnyRole('MONITEUR','ADMIN')")
    @Transactional(readOnly = true)
    public List<ExerciceVue> lister(@PathVariable Long referentielId) {
        if (!referentiels.existsById(referentielId)) {
            throw new RessourceIntrouvableException("Referentiel introuvable");
        }
        Set<Long> avecSchema = schemas.exercicesAvecSchema(referentielId);
        Map<Long, MediaExerciceService.Compte> comptes = medias.comptes(referentielId);
        return exercices.parReferentiel(referentielId).stream().map(e -> ExerciceVue.de(e, avecSchema, comptes)).toList();
    }

    @PostMapping("/blocs/{blocId}/exercices")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ExerciceVue creer(@PathVariable Long referentielId, @PathVariable Long blocId,
                             @Valid @RequestBody DemandeExercice demande) {
        BlocCompetence bloc = blocs.findById(blocId)
                .filter(b -> b.getReferentiel().getId().equals(referentielId))
                .orElseThrow(() -> new RessourceIntrouvableException("Bloc introuvable"));
        ExerciceCompetence e = new ExerciceCompetence();
        e.setBloc(bloc);
        appliquer(e, demande);
        return ExerciceVue.de(exercices.save(e), Set.of());
    }

    @PutMapping("/exercices/{exerciceId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ExerciceVue modifier(@PathVariable Long referentielId, @PathVariable Long exerciceId,
                                @Valid @RequestBody DemandeExercice demande) {
        ExerciceCompetence e = exercice(referentielId, exerciceId);
        appliquer(e, demande);
        return ExerciceVue.de(exercices.save(e), schemas.exercicesAvecSchema(referentielId), medias.comptes(referentielId));
    }

    /** Bloqué si l'exercice porte déjà une note : la table evaluation est en ajout seul. */
    @DeleteMapping("/exercices/{exerciceId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void supprimer(@PathVariable Long referentielId, @PathVariable Long exerciceId) {
        ExerciceCompetence e = exercice(referentielId, exerciceId);
        if (evaluations.existsByExerciceId(exerciceId)) {
            throw new RegleMetierException("L'exercice « " + e.libelle()
                    + " » a déjà servi à noter des élèves : désactivez-le plutôt que de le supprimer.");
        }
        exercices.delete(e);
    }

    private ExerciceCompetence exercice(Long referentielId, Long exerciceId) {
        return exercices.findById(exerciceId)
                .filter(e -> e.getBloc().getReferentiel().getId().equals(referentielId))
                .orElseThrow(() -> new RessourceIntrouvableException("Exercice introuvable"));
    }

    private void appliquer(ExerciceCompetence e, DemandeExercice d) {
        String numero = d.numero() == null ? "" : d.numero().trim();
        String intitule = d.intitule() == null ? "" : d.intitule().trim();
        if (numero.isEmpty()) throw new RegleMetierException("Indiquez le numéro de l'exercice (par exemple « 1.7 »).");
        if (numero.length() > 10) throw new RegleMetierException("Le numéro de l'exercice fait au plus 10 caractères.");
        if (intitule.isEmpty()) throw new RegleMetierException("Indiquez l'intitulé de l'exercice.");
        if (intitule.length() > 200) {
            throw new RegleMetierException("L'intitulé fait au plus 200 caractères : mettez le détail dans le déroulement.");
        }
        boolean dejaPris = !numero.equals(e.getNumero())
                && exercices.existsByBlocIdAndNumero(e.getBloc().getId(), numero);
        if (dejaPris) {
            throw new RegleMetierException("Le numéro « " + numero + " » est déjà pris dans la compétence « "
                    + e.getBloc().getIntitule() + " ».");
        }
        List<Long> ids = d.critereIds() == null ? List.of() : d.critereIds();
        if (ids.isEmpty()) {
            throw new RegleMetierException("Cochez au moins un critère que l'exercice fait travailler.");
        }
        List<Critere> criteres = e.getBloc().getCriteres().stream().filter(c -> ids.contains(c.getId())).toList();
        if (criteres.size() != new java.util.HashSet<>(ids).size()) {
            throw new RegleMetierException("Les critères d'un exercice appartiennent à sa compétence « "
                    + e.getBloc().getIntitule() + " ».");
        }
        e.getCriteres().clear();
        e.getCriteres().addAll(criteres);
        e.setNumero(numero);
        e.setOrdre(d.ordre());
        e.setPhase(d.phase());
        e.setIntitule(intitule);
        e.setDeroulement(vide(d.deroulement()));
        e.setCritereReussite(vide(d.critereReussite()));
        if (d.conseils() != null) e.setConseils(vide(d.conseils()));
        if (d.lieu() != null) e.setLieu(lieu(d.lieu()));
        if (d.profondeurMin() != null) {
            if (d.profondeurMin() < 0 || d.profondeurMin() > PROFONDEUR_MAX) {
                throw new RegleMetierException("La profondeur demandée par l'exercice va de 1 à " + PROFONDEUR_MAX
                        + " m ; laissez-la vide s'il n'en exige pas.");
            }
            e.setProfondeurMin(d.profondeurMin() == 0 ? null : d.profondeurMin());
        }
        if (d.materiel() != null) e.setMateriel(vide(d.materiel()));
        e.setActif(d.actif());
        // Choix du club (2026) : seul un exercice de maîtrise peut être exigé pour valider la compétence.
        if (d.obligatoire() != null) e.setObligatoire(d.obligatoire());
        if (e.isObligatoire() && d.phase() != PhaseExercice.MAITRISE) {
            throw new RegleMetierException("Seul un exercice de maîtrise peut être obligatoire pour valider la compétence.");
        }
    }

    /** Vide : lieu retiré. */
    private static LieuExercice lieu(String nom) {
        if (nom.isBlank()) return null;
        try {
            return LieuExercice.valueOf(nom.trim());
        } catch (IllegalArgumentException inconnu) {
            throw new RegleMetierException("Choisissez le lieu de l'exercice : au sec, piscine, fosse ou milieu naturel.");
        }
    }

    private static String vide(String texte) {
        return texte == null || texte.isBlank() ? null : texte.trim();
    }
}
