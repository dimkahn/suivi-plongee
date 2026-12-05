package fr.club.plongee.evaluation.service;

import fr.club.plongee.commun.Calendrier;
import fr.club.plongee.commun.RegleMetierException;
import fr.club.plongee.commun.RessourceIntrouvableException;
import fr.club.plongee.evaluation.domain.Evaluation;
import fr.club.plongee.evaluation.domain.StatutAcquisition;
import fr.club.plongee.evaluation.domain.ValidationCompetence;
import fr.club.plongee.evaluation.repository.EvaluationRepository;
import fr.club.plongee.evaluation.repository.ValidationCompetenceRepository;
import fr.club.plongee.evaluation.repository.ValidationCritereRepository;
import fr.club.plongee.evaluation.domain.ValidationCritere;
import fr.club.plongee.formation.*;
import fr.club.plongee.formation.domain.*;
import fr.club.plongee.formation.repository.*;
import fr.club.plongee.referentiel.domain.BlocCompetence;
import fr.club.plongee.referentiel.domain.Critere;
import fr.club.plongee.referentiel.domain.ExerciceCompetence;
import fr.club.plongee.referentiel.domain.PhaseExercice;
import fr.club.plongee.referentiel.repository.CritereRepository;
import fr.club.plongee.referentiel.repository.ExerciceCompetenceRepository;
import fr.club.plongee.referentiel.domain.Referentiel;
import fr.club.plongee.planning.repository.GroupeEntrainementRepository;
import fr.club.plongee.securite.domain.NiveauEncadrement;
import fr.club.plongee.securite.domain.Utilisateur;
import fr.club.plongee.securite.UtilisateurPrincipal;
import fr.club.plongee.securite.repository.UtilisateurRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class EvaluationService {

    /**
     * {@code exerciceId} : exercice de la base sur lequel le critère est noté, facultatif ;
     * {@code exerciceLibre} : à défaut, intitulé d'un exercice libre du programme de la séance,
     * ou d'un exercice hors programme saisi sur place ;
     * {@code pourMoniteurId} : encadrant au nom duquel un référent du groupe note, null sinon ;
     * {@code phaseLibre} : phase de l'exercice hors programme, null pour un exercice du programme.
     */
    public record Notation(Long critereId, Long seanceId, StatutAcquisition statut,
                           String commentaire, LocalDate dateEvaluation,
                           String referenceClient, Long exerciceId, String exerciceLibre,
                           Long pourMoniteurId, PhaseExercice phaseLibre) {

        public Notation(Long critereId, Long seanceId, StatutAcquisition statut,
                        String commentaire, LocalDate dateEvaluation, String referenceClient,
                        Long exerciceId, String exerciceLibre, Long pourMoniteurId) {
            this(critereId, seanceId, statut, commentaire, dateEvaluation, referenceClient,
                    exerciceId, exerciceLibre, pourMoniteurId, null);
        }

        public Notation(Long critereId, Long seanceId, StatutAcquisition statut,
                        String commentaire, LocalDate dateEvaluation, String referenceClient,
                        Long exerciceId, String exerciceLibre) {
            this(critereId, seanceId, statut, commentaire, dateEvaluation, referenceClient,
                    exerciceId, exerciceLibre, null);
        }

        public Notation(Long critereId, Long seanceId, StatutAcquisition statut,
                        String commentaire, LocalDate dateEvaluation, String referenceClient) {
            this(critereId, seanceId, statut, commentaire, dateEvaluation, referenceClient, null, null);
        }

        public Notation(Long critereId, Long seanceId, StatutAcquisition statut,
                        String commentaire, LocalDate dateEvaluation, String referenceClient, Long exerciceId) {
            this(critereId, seanceId, statut, commentaire, dateEvaluation, referenceClient, exerciceId, null);
        }
    }

    private final EvaluationRepository evaluations;
    private final ValidationCompetenceRepository validations;
    private final CursusRepository cursusRepository;
    private final SeanceRepository seances;
    private final CritereRepository criteres;
    private final UtilisateurRepository utilisateurs;
    private final HabilitationService habilitation;
    private final ParticipationRepository participations;
    private final ExerciceCompetenceRepository exercicesCompetence;
    private final ExerciceSeanceRepository exercicesSeance;
    private final GroupeEntrainementRepository groupes;
    private final ValidationCritereRepository validationsCritere;

    public EvaluationService(EvaluationRepository evaluations,
                             ValidationCompetenceRepository validations,
                             CursusRepository cursusRepository,
                             SeanceRepository seances,
                             CritereRepository criteres,
                             UtilisateurRepository utilisateurs,
                             HabilitationService habilitation,
                             ParticipationRepository participations,
                             ExerciceCompetenceRepository exercicesCompetence,
                             ExerciceSeanceRepository exercicesSeance,
                             GroupeEntrainementRepository groupes,
                             ValidationCritereRepository validationsCritere) {
        this.validationsCritere = validationsCritere;
        this.groupes = groupes;
        this.exercicesCompetence = exercicesCompetence;
        this.exercicesSeance = exercicesSeance;
        this.evaluations = evaluations;
        this.validations = validations;
        this.cursusRepository = cursusRepository;
        this.seances = seances;
        this.criteres = criteres;
        this.utilisateurs = utilisateurs;
        this.habilitation = habilitation;
        this.participations = participations;
    }

    // ----------------------------------------------------------------
    //  Saisie
    // ----------------------------------------------------------------

    @Transactional
    public Evaluation noter(Long cursusId, Notation notation, UtilisateurPrincipal auteur) {
        // Idempotence : une saisie hors ligne rejouee retrouve son enregistrement
        // d'origine au lieu d'en creer un second.
        if (notation.referenceClient() != null) {
            var existante = evaluations.findByReferenceClient(notation.referenceClient());
            if (existante.isPresent()) return existante.get();
        }

        Cursus cursus = cursus(cursusId);
        Critere critere = criteres.findById(notation.critereId())
                .orElseThrow(() -> new RessourceIntrouvableException("Critere introuvable"));

        verifierCoherenceReferentiel(cursus, critere);

        Seance seance = null;
        if (notation.seanceId() != null) {
            seance = seances.findById(notation.seanceId())
                    .orElseThrow(() -> new RessourceIntrouvableException("Seance introuvable"));
            verifierSeance(cursus, critere.getBloc(), seance);
        } else if (!critere.getBloc().isEvaluationTransverse()) {
            throw new RegleMetierException(
                    "Une seance doit etre indiquee pour la competence "
                            + critere.getBloc().getIntitule() + ".");
        }

        // Compétence transverse sans séance : c'est alors la date saisie qui ne doit pas être future.
        if (notation.dateEvaluation() != null && notation.dateEvaluation().isAfter(Calendrier.aujourdhui())) {
            throw new RegleMetierException("Une évaluation ne peut pas être datée dans le futur.");
        }

        boolean entrainement = estEntrainement(cursus.getReferentiel(), seance);
        // NT sur une séance : porte sur l'exercice choisi, ou sur tout le critère sans exercice.
        boolean nonTravaille = notation.statut() == StatutAcquisition.NON_ABORDE && seance != null;
        ExerciceCompetence exercice = exercice(notation.exerciceId(), critere);
        ExerciceLibre libre = exercice == null
                ? exerciceLibre(notation.exerciceLibre(), notation.phaseLibre(), seance, critere) : null;
        PhaseExercice phase = exercice != null ? exercice.getPhase() : libre != null ? libre.phase() : null;
        StatutAcquisition actuel = evaluations
                .findFirstByCursusIdAndCritereIdAndEntrainementOrderByIdDesc(cursus.getId(), critere.getId(), entrainement)
                .map(Evaluation::getStatut)
                .orElse(StatutAcquisition.NON_ABORDE);
        List<ExerciceCompetence> deMaitrise = exercicesCompetence.maitriseDuCritere(critere.getId());
        verifierExerciceDeMaitrise(critere, notation.statut(), actuel, phase, deMaitrise);

        Utilisateur saisiPar = utilisateurs.findById(auteur.id()).orElseThrow();
        Utilisateur moniteur = notation.pourMoniteurId() == null || notation.pourMoniteurId().equals(auteur.id())
                ? saisiPar
                : moniteurRemplace(cursus, notation.pourMoniteurId(), saisiPar);

        Evaluation e = new Evaluation();
        e.setCursus(cursus);
        e.setCritere(critere);
        e.setSeance(seance);
        e.setMoniteur(moniteur);          // l'auteur connecté, ou celui qu'un référent remplace
        if (moniteur != saisiPar) e.setSaisiPar(saisiPar);
        e.setStatutExercice(phase == null ? null : notation.statut());
        e.setNonTravaille(nonTravaille);
        if (libre != null) {
            e.setExerciceLibre(libre.intitule());
            e.setPhaseExercice(libre.phase());
        }
        e.setEntrainement(entrainement);
        e.setExercice(exercice);
        // Un exercice libre suit toujours la règle des phases : le moniteur
        // l'a relié au critère et lui a donné sa phase.
        e.setStatut(nonTravaille ? etatApresNonTravaille(e, !deMaitrise.isEmpty())
                : statutDuCritere(notation.statut(), actuel, phase, !deMaitrise.isEmpty() || libre != null));
        e.setCommentaire(notation.commentaire());
        e.setDateEvaluation(notation.dateEvaluation() != null
                ? notation.dateEvaluation()
                : (seance != null ? seance.getDateSeance() : LocalDate.now()));
        e.setReferenceClient(notation.referenceClient());
        return evaluations.save(e);
    }

    /**
     * NT « non travaillé » sur une séance (choix du club, 2026-12-05) : sur un
     * exercice, annule ses notes de la séance ; sans exercice, celles de tout le
     * critère, ou dit seulement que le thème n'y a pas été travaillé. L'état du
     * critère est recalculé en rejouant ses notes restantes dans l'ordre.
     */
    private StatutAcquisition etatApresNonTravaille(Evaluation nt, boolean critereAMaitrise) {
        List<Evaluation> notes = new java.util.ArrayList<>(evaluations
                .historique(nt.getCursus().getId(), nt.getCritere().getId()).stream()
                .filter(x -> x.isEntrainement() == nt.isEntrainement())
                .sorted(java.util.Comparator.comparing(Evaluation::getId))
                .toList());
        notes.add(nt);
        return rejouer(notes, annuleesParNonTravaille(notes), critereAMaitrise);
    }

    /**
     * État d'un critère d'après ses notes (un seul suivi, dans l'ordre de
     * saisie), sans les notes annulées ni les NT : même règle des phases qu'à la
     * saisie ({@link #statutDuCritere}).
     */
    static StatutAcquisition rejouer(List<Evaluation> notes, java.util.Set<Long> annulees, boolean critereAMaitrise) {
        StatutAcquisition etat = StatutAcquisition.NON_ABORDE;
        for (Evaluation x : notes) {
            if (x.isNonTravaille() || annulees.contains(x.getId())) continue;
            PhaseExercice phase = x.phaseDeLExercice();
            etat = phase != null && x.getStatutExercice() != null
                    ? statutDuCritere(x.getStatutExercice(), etat, phase, critereAMaitrise || x.getExerciceLibre() != null)
                    : x.getStatut();
        }
        return etat;
    }

    /**
     * Ids des notes annulées par un NT : du même critère, de la même séance et
     * du même suivi (milieu naturel ou entraînement), prises avant lui, et du
     * même exercice si le NT en porte un. Un NT pas encore enregistré (sans id)
     * vient après toutes les autres.
     */
    public static java.util.Set<Long> annuleesParNonTravaille(List<Evaluation> notes) {
        java.util.Set<Long> annulees = new java.util.HashSet<>();
        for (Evaluation nt : notes) {
            if (!nt.isNonTravaille()) continue;
            for (Evaluation e : notes) {
                if (e != nt && e.getId() != null && (nt.getId() == null || e.getId() < nt.getId())
                        && e.getSeance() != null
                        && e.getSeance().getId().equals(nt.getSeance().getId())
                        && e.getCritere().getId().equals(nt.getCritere().getId())
                        && e.isEntrainement() == nt.isEntrainement()
                        && memeExercice(e, nt)) {
                    annulees.add(e.getId());
                }
            }
        }
        return annulees;
    }

    /** {@code nt} sans exercice vise tout le critère ; sinon, seulement les notes de son exercice. */
    private static boolean memeExercice(Evaluation e, Evaluation nt) {
        if (nt.getExercice() != null) {
            return e.getExercice() != null && e.getExercice().getId().equals(nt.getExercice().getId());
        }
        if (nt.getExerciceLibre() != null) {
            return e.getExercice() == null && nt.getExerciceLibre().equals(e.getExerciceLibre());
        }
        return true;
    }

    /**
     * Noter au nom d'un autre encadrant (choix du club, 2026) : réservé aux
     * référents du groupe d'entraînement de l'élève, pour rattraper la note
     * d'un encadrant qui ne l'a pas saisie. La note porte le nom de cet
     * encadrant, qui doit lui-même avoir le niveau pour noter ce brevet ; le
     * référent reste tracé comme auteur de la saisie.
     */
    private Utilisateur moniteurRemplace(Cursus cursus, Long moniteurId, Utilisateur referent) {
        List<Long> referents = groupes.referentsDeLEleve(cursus.getSaison().getId(), cursus.getEleve().getId());
        if (!referents.contains(referent.getId())) {
            throw new RegleMetierException("Seuls les référents du groupe de " + cursus.getEleve().nomComplet()
                    + " peuvent noter au nom d'un autre encadrant.");
        }
        Utilisateur moniteur = utilisateurs.findById(moniteurId)
                .orElseThrow(() -> new RessourceIntrouvableException("Encadrant introuvable"));
        NiveauEncadrement requis = cursus.getReferentiel().getNiveauEncadrantValidation();
        if (!moniteur.isActif() || !moniteur.estMoniteur() || !moniteur.getNiveauEncadrement().auMoins(requis)) {
            throw new RegleMetierException(moniteur.nomComplet() + " ne peut pas noter le "
                    + cursus.getReferentiel().getNiveau() + " : réservé aux encadrants "
                    + requis + " et au-delà.");
        }
        return moniteur;
    }

    /** L'exercice noté doit travailler le critère. Un exercice désactivé depuis reste accepté (saisie hors ligne). */
    private ExerciceCompetence exercice(Long exerciceId, Critere critere) {
        if (exerciceId == null) return null;
        ExerciceCompetence exercice = exercicesCompetence.findById(exerciceId)
                .orElseThrow(() -> new RessourceIntrouvableException("Exercice introuvable"));
        if (!exercice.travaille(critere)) {
            throw new RegleMetierException("L'exercice « " + exercice.libelle()
                    + " » ne travaille pas le critère « " + critere.getSavoirFaire() + " ».");
        }
        return exercice;
    }

    /** Exercice sans lien avec la base, copié dans la note : intitulé et phase. */
    private record ExerciceLibre(String intitule, PhaseExercice phase) {}

    static final int LONGUEUR_MAX_EXERCICE_LIBRE = 200;

    /**
     * Exercice libre (choix du club, 2026) : d'abord celui du programme de la
     * séance qui travaille le critère, retrouvé par son intitulé (le programme
     * se remplace d'un bloc, et une note prise hors ligne doit survivre à ce
     * remplacement) ; il doit avoir une phase. À défaut, avec {@code phaseLibre},
     * un exercice hors base et hors programme que le moniteur a fait faire et
     * qualifie lui-même.
     */
    private ExerciceLibre exerciceLibre(String intitule, PhaseExercice phaseLibre, Seance seance, Critere critere) {
        if (intitule == null || intitule.isBlank()) return null;
        String nom = intitule.trim();
        if (nom.length() > LONGUEUR_MAX_EXERCICE_LIBRE) {
            throw new RegleMetierException("L'intitulé d'un exercice ne dépasse pas "
                    + LONGUEUR_MAX_EXERCICE_LIBRE + " caractères.");
        }
        if (phaseLibre != null) {
            ExerciceSeance prevu = seance == null ? null : exercicesSeance.deLaSeance(seance.getId()).stream()
                    .filter(x -> x.getExerciceCompetence() == null && x.getIntitule().equals(nom) && x.getPhase() != null)
                    .filter(x -> x.getCriteres().stream().anyMatch(c -> c.getId().equals(critere.getId())))
                    .findFirst().orElse(null);
            return prevu != null ? new ExerciceLibre(nom, prevu.getPhase()) : new ExerciceLibre(nom, phaseLibre);
        }
        if (seance == null) {
            throw new RegleMetierException("Un exercice libre se note sur la séance de son programme.");
        }
        List<ExerciceSeance> candidats = exercicesSeance.deLaSeance(seance.getId()).stream()
                .filter(x -> x.getExerciceCompetence() == null && x.getIntitule().equals(nom))
                .toList();
        if (candidats.isEmpty()) {
            throw new RegleMetierException("L'exercice « " + intitule.trim()
                    + " » n'est plus au programme de la séance.");
        }
        ExerciceSeance libre = candidats.stream().filter(x -> x.getCriteres().stream().anyMatch(c -> c.getId().equals(critere.getId()))).findFirst()
                .orElseThrow(() -> new RegleMetierException("L'exercice « " + intitule.trim()
                        + " » ne travaille pas le critère « " + critere.getSavoirFaire() + " »."));
        if (libre.getPhase() == null) {
            throw new RegleMetierException("Donnez une phase (initiation, perfectionnement ou maîtrise) à l'exercice « "
                    + libre.getIntitule() + " » dans le programme de la séance avant de noter dessus.");
        }
        return new ExerciceLibre(libre.getIntitule(), libre.getPhase());
    }

    /**
     * Base d'exercices (choix du club, 2026) : un critère relié à des
     * exercices de maîtrise ne passe pas à « acquis » sans exercice. Un
     * critère déjà acquis peut recevoir une note acquise sans exercice
     * (simple commentaire, notation groupée) : il ne change pas d'état.
     * Sur un exercice (de la base ou libre) d'initiation ou de
     * perfectionnement, « acquis » est accepté : c'est l'exercice qui est
     * acquis (voir {@link #statutDuCritere}).
     */
    private void verifierExerciceDeMaitrise(Critere critere, StatutAcquisition statut, StatutAcquisition actuel,
                                            PhaseExercice phase, List<ExerciceCompetence> deMaitrise) {
        if (statut != StatutAcquisition.ACQUIS || phase != null) return;
        if (deMaitrise.isEmpty() || actuel == StatutAcquisition.ACQUIS) return;
        String lesquels = " (" + deMaitrise.stream().map(ExerciceCompetence::getNumero)
                .collect(Collectors.joining(", ")) + ")";
        throw new RegleMetierException("« " + critere.getSavoirFaire()
                + " » ne passe à acquis que sur un exercice de maîtrise" + lesquels
                + " : indiquez l'exercice réalisé.");
    }

    /**
     * État du critère après une note sur un exercice (choix du club, 2026) :
     * la note dit où en est l'élève dans l'exercice, et seul un exercice de
     * maîtrise fait l'état du critère. Toute autre note sur un exercice
     * (initiation ou perfectionnement même acquis, exercice non abordé) met le
     * critère en cours, et ne fait jamais reculer un critère déjà acquis. Sans
     * exercice, ou pour un critère sans exercice de maîtrise noté sur la base,
     * la note est l'état du critère, comme avant.
     */
    static StatutAcquisition statutDuCritere(StatutAcquisition demande, StatutAcquisition actuel,
                                             PhaseExercice phase, boolean regleDesPhases) {
        if (phase == null || !regleDesPhases) return demande;
        if (phase == PhaseExercice.MAITRISE && demande != StatutAcquisition.NON_ABORDE) return demande;
        if (actuel == StatutAcquisition.ACQUIS) return StatutAcquisition.ACQUIS;
        return StatutAcquisition.EN_COURS;
    }

    /**
     * N2 et N3 : les competences s'obtiennent en milieu naturel ; une note prise
     * en piscine ou en fosse n'est qu'un suivi d'entrainement, a part.
     */
    public static boolean estEntrainement(Referentiel ref, Seance seance) {
        return ref.isMilieuNaturelExclusif() && seance != null && seance.getMilieu() != Milieu.NATUREL;
    }

    /** Empeche de noter un critere qui n'appartient pas au referentiel du cursus. */
    private void verifierCoherenceReferentiel(Cursus cursus, Critere critere) {
        Long attendu = cursus.getReferentiel().getId();
        Long reel = critere.getBloc().getReferentiel().getId();
        if (!attendu.equals(reel)) {
            throw new RegleMetierException(
                    "Ce critere n'appartient pas au referentiel " + cursus.getReferentiel().getNiveau()
                            + " suivi par l'eleve.");
        }
    }

    /**
     * Regles du MFT attachees a la seance :
     *  - la seance doit appartenir a la saison du cursus ;
     *  - l'eleve doit y etre note present (choix du club, 2026).
     * N2 et N3 en piscine ou en fosse : accepte, mais comme entrainement
     * (voir {@link #estEntrainement}), sans effet sur l'acquisition.
     */
    private void verifierSeance(Cursus cursus, BlocCompetence bloc, Seance seance) {
        seance.verifierQueLaSeanceAEuLieu("noter une compétence");

        if (!seance.getSaison().getId().equals(cursus.getSaison().getId())) {
            throw new RegleMetierException("Cette seance n'appartient pas a la saison du cursus.");
        }
        boolean present = participations.findByCursusIdAndSeanceId(cursus.getId(), seance.getId())
                .map(p -> p.getStatut() == Participation.Statut.PRESENT)
                .orElse(false);
        if (!present) {
            throw new RegleMetierException(cursus.getEleve().nomComplet()
                    + " n'est pas noté présent à la séance du "
                    + seance.getDateSeance().format(Calendrier.DATE_FR)
                    + " : renseignez d'abord sa présence dans la feuille de présence.");
        }
    }

    // ----------------------------------------------------------------
    //  Validation d'un bloc de competences
    // ----------------------------------------------------------------

    /** Compétence prête à être validée : toutes les règles du MFT et du club sont tenues. */
    public record Validable(Cursus cursus, BlocCompetence bloc) {}

    /**
     * Exercices de maîtrise attendus pour valider une compétence (choix du
     * club, 2026) : {@code parObligatoires} quand la compétence a des
     * exercices de maîtrise obligatoires (tous à acquérir), sinon un seul
     * exercice de maîtrise suffit ; {@code restants} : ceux qui manquent,
     * vide une fois l'exigence tenue (ou sans exercice de maîtrise).
     */
    public record ExigenceMaitrise(boolean parObligatoires, List<ExerciceCompetence> restants) {
        public boolean satisfaite() {
            return restants.isEmpty();
        }
    }

    @Transactional
    public ValidationCompetence validerBloc(Long cursusId, Long blocId,
                                            String commentaire, UtilisateurPrincipal auteur) {
        Validable validable = verifierValidable(cursusId, blocId, auteur);
        ValidationCompetence v = new ValidationCompetence();
        v.setCursus(validable.cursus());
        v.setBloc(validable.bloc());
        v.setMoniteur(utilisateurs.findById(auteur.id()).orElseThrow());
        v.setDateValidation(LocalDate.now());
        v.setCommentaire(commentaire);
        return validations.save(v);
    }

    /**
     * Règles de validation d'une compétence, sans rien enregistrer : aussi
     * vérifiées avant chaque accord d'un encadrant du groupe
     * ({@link ValidationParAccordService}).
     */
    @Transactional(readOnly = true)
    public Validable verifierValidable(Long cursusId, Long blocId, UtilisateurPrincipal auteur) {
        Cursus cursus = cursus(cursusId);
        BlocCompetence bloc = cursus.getReferentiel().getBlocs().stream()
                .filter(b -> b.getId().equals(blocId))
                .findFirst()
                .orElseThrow(() -> new RessourceIntrouvableException(
                        "Cette competence n'appartient pas au referentiel du cursus."));

        if (!habilitation.peutValiderBloc(auteur, bloc)) {
            throw new RegleMetierException("La validation des competences "
                    + cursus.getReferentiel().getNiveau() + " est reservee aux encadrants "
                    + cursus.getReferentiel().getNiveauEncadrantValidation() + " et au-dela.");
        }
        if (validations.existsByCursusIdAndBlocId(cursusId, blocId)) {
            throw new RegleMetierException("Cette competence est deja validee.");
        }

        long total = criteres.compterParBloc(blocId);
        long acquis = evaluations.compterAcquisDuBloc(cursusId, blocId);
        if (acquis < total) {
            throw new RegleMetierException("Il reste " + (total - acquis)
                    + " critere(s) non acquis dans " + bloc.getIntitule() + ".");
        }
        verifierMaitriseAcquise(cursusId, bloc);

        // Bloc marque valider_en_dernier : validee en fin de formation, apres tous les autres blocs,
        // sauf ceux aussi a valider en fin de formation (N2 : C7 et C11), sans quoi ils s'attendraient.
        if (bloc.isValiderEnDernier()) {
            List<Long> autres = cursus.getReferentiel().getBlocs().stream()
                    .filter(b -> !b.isValiderEnDernier())
                    .map(BlocCompetence::getId)
                    .filter(id -> !id.equals(blocId))
                    .toList();
            long dejaValides = validations.findByCursusId(cursusId).stream()
                    .filter(v -> autres.contains(v.getBloc().getId()))
                    .count();
            if (dejaValides < autres.size()) {
                throw new RegleMetierException(bloc.getIntitule()
                        + " doit etre validee en fin de formation, apres les autres competences.");
            }
        }
        return new Validable(cursus, bloc);
    }

    /** Critère technique prêt à être validé seul (choix du club, 2026). */
    public record CritereValidable(Cursus cursus, Critere critere) {}

    /**
     * Règles de validation d'un critère technique seul, sans rien
     * enregistrer : niveau d'encadrement, critère acquis (hors entraînement),
     * ses exercices de maîtrise obligatoires acquis, ni lui ni sa compétence
     * déjà validés.
     */
    @Transactional(readOnly = true)
    public CritereValidable verifierCritereValidable(Long cursusId, Long critereId, UtilisateurPrincipal auteur) {
        Cursus cursus = cursus(cursusId);
        Critere critere = cursus.getReferentiel().getBlocs().stream()
                .flatMap(b -> b.getCriteres().stream())
                .filter(c -> c.getId().equals(critereId))
                .findFirst()
                .orElseThrow(() -> new RessourceIntrouvableException(
                        "Ce critère n'appartient pas au référentiel du cursus."));
        BlocCompetence bloc = critere.getBloc();
        if (!habilitation.peutValiderBloc(auteur, bloc)) {
            throw new RegleMetierException("La validation des critères "
                    + cursus.getReferentiel().getNiveau() + " est réservée aux encadrants "
                    + cursus.getReferentiel().getNiveauEncadrantValidation() + " et au-delà.");
        }
        if (validations.existsByCursusIdAndBlocId(cursusId, bloc.getId())) {
            throw new RegleMetierException("La compétence « " + bloc.getIntitule()
                    + " » est déjà validée, avec tous ses critères.");
        }
        if (validationsCritere.existsByCursusIdAndCritereId(cursusId, critereId)) {
            throw new RegleMetierException("Le critère « " + critere.getSavoirFaire() + " » est déjà validé.");
        }
        Evaluation actuel = etatCourant(cursusId).get(critereId);
        if (actuel == null || actuel.getStatut() != StatutAcquisition.ACQUIS) {
            throw new RegleMetierException("Le critère « " + critere.getSavoirFaire()
                    + " » n'est pas encore acquis : notez-le acquis avant de proposer sa validation.");
        }
        List<ExerciceCompetence> manquants = obligatoiresManquants(cursusId, critere);
        if (!manquants.isEmpty()) {
            throw new RegleMetierException("Le critère « " + critere.getSavoirFaire()
                    + " » ne se valide qu'avec ses exercices de maîtrise obligatoires acquis (il manque "
                    + manquants.stream().map(ExerciceCompetence::getNumero).collect(Collectors.joining(", "))
                    + ").");
        }
        return new CritereValidable(cursus, critere);
    }

    /** Exercices de maîtrise obligatoires (actifs) qui travaillent le critère, pas encore acquis. */
    @Transactional(readOnly = true)
    public List<ExerciceCompetence> obligatoiresManquants(Long cursusId, Critere critere) {
        List<ExerciceCompetence> obligatoires = exercicesCompetence.maitriseDuBloc(critere.getBloc().getId()).stream()
                .filter(e -> e.isObligatoire() && e.travaille(critere)).toList();
        if (obligatoires.isEmpty()) return List.of();
        List<Long> acquis = evaluations.exercicesDeMaitriseAcquis(cursusId, critere.getBloc().getId());
        return obligatoires.stream().filter(e -> !acquis.contains(e.getId())).toList();
    }

    /** Enregistre la validation d'un critère, après {@link #verifierCritereValidable}. */
    @Transactional
    public ValidationCritere validerCritere(Long cursusId, Long critereId, UtilisateurPrincipal auteur) {
        CritereValidable validable = verifierCritereValidable(cursusId, critereId, auteur);
        ValidationCritere v = new ValidationCritere();
        v.setCursus(validable.cursus());
        v.setCritere(validable.critere());
        v.setMoniteur(utilisateurs.findById(auteur.id()).orElseThrow());
        v.setDateValidation(LocalDate.now());
        return validationsCritere.save(v);
    }

    /**
     * Choix du club (2026) : une compétence qui a des exercices de maîtrise
     * obligatoires ne se valide qu'une fois tous acquis, hors entraînement ;
     * sans exercice obligatoire, il en faut au moins un de maîtrise (de la
     * base ou exercice libre). Une compétence sans exercice de maîtrise (bloc
     * transverse, révision sans base d'exercices) se valide comme avant.
     */
    private void verifierMaitriseAcquise(Long cursusId, BlocCompetence bloc) {
        ExigenceMaitrise exigence = exigenceMaitrise(cursusId, bloc);
        if (exigence.satisfaite()) return;
        String lesquels = exigence.restants().stream().map(ExerciceCompetence::getNumero)
                .collect(Collectors.joining(", "));
        if (exigence.parObligatoires()) {
            throw new RegleMetierException(bloc.getIntitule()
                    + " ne se valide qu'avec tous ses exercices de maîtrise obligatoires acquis (il manque "
                    + lesquels + ") : notez-les acquis dans la grille avant de valider.");
        }
        throw new RegleMetierException(bloc.getIntitule()
                + " ne se valide qu'avec au moins un exercice de maîtrise acquis (" + lesquels
                + ") : notez-le acquis dans la grille avant de valider.");
    }

    /**
     * Exercices de maîtrise qui manquent à l'élève pour valider la
     * compétence. Un exercice obligatoire désactivé depuis n'est plus exigé :
     * il ne doit pas rendre la compétence impossible à valider.
     */
    @Transactional(readOnly = true)
    public ExigenceMaitrise exigenceMaitrise(Long cursusId, BlocCompetence bloc) {
        List<ExerciceCompetence> deMaitrise = exercicesCompetence.maitriseDuBloc(bloc.getId());
        if (deMaitrise.isEmpty()) return new ExigenceMaitrise(false, List.of());
        List<Long> acquis = evaluations.exercicesDeMaitriseAcquis(cursusId, bloc.getId());
        List<ExerciceCompetence> obligatoires = deMaitrise.stream().filter(ExerciceCompetence::isObligatoire).toList();
        if (!obligatoires.isEmpty()) {
            return new ExigenceMaitrise(true, obligatoires.stream().filter(e -> !acquis.contains(e.getId())).toList());
        }
        boolean uneAcquise = !acquis.isEmpty()
                || evaluations.compterExercicesLibresDeMaitriseAcquis(cursusId, bloc.getId()) > 0;
        return new ExigenceMaitrise(false, uneAcquise ? List.of() : deMaitrise);
    }

    // ----------------------------------------------------------------
    //  Lecture
    // ----------------------------------------------------------------

    @Transactional(readOnly = true)
    public Map<Long, Evaluation> etatCourant(Long cursusId) {
        return evaluations.etatCourant(cursusId).stream()
                .collect(Collectors.toMap(e -> e.getCritere().getId(), Function.identity()));
    }

    /** Suivi d'entrainement en piscine et fosse (N2/N3) : derniere note par critere. */
    @Transactional(readOnly = true)
    public Map<Long, Evaluation> etatEntrainement(Long cursusId) {
        return evaluations.etatEntrainement(cursusId).stream()
                .collect(Collectors.toMap(e -> e.getCritere().getId(), Function.identity()));
    }

    @Transactional(readOnly = true)
    public List<Evaluation> historique(Long cursusId, Long critereId) {
        return evaluations.historique(cursusId, critereId);
    }

    @Transactional(readOnly = true)
    public List<Evaluation> historiqueCursus(Long cursusId) {
        return evaluations.historiqueCursus(cursusId);
    }

    private Cursus cursus(Long id) {
        Cursus cursus = cursusRepository.chargerComplet(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Cursus introuvable"));
        if (!cursus.modifiable()) {
            throw new RegleMetierException(
                    "Ce cursus n'est plus modifiable (statut " + cursus.getStatut() + ").");
        }
        return cursus;
    }
}
