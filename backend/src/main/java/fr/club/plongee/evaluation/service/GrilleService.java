package fr.club.plongee.evaluation.service;

import fr.club.plongee.evaluation.domain.ValidationCompetence;
import fr.club.plongee.evaluation.domain.StatutAcquisition;

import fr.club.plongee.commun.Calendrier;
import fr.club.plongee.commun.RessourceIntrouvableException;
import fr.club.plongee.evaluation.domain.Evaluation;
import fr.club.plongee.evaluation.domain.ValidationCritere;
import fr.club.plongee.evaluation.repository.AccordValidationCritereRepository;
import fr.club.plongee.evaluation.repository.AccordValidationRepository;
import fr.club.plongee.evaluation.repository.ValidationCritereRepository;
import fr.club.plongee.evaluation.repository.ValidationCompetenceRepository;
import fr.club.plongee.formation.domain.Cursus;
import fr.club.plongee.formation.domain.ExerciceSeance;
import fr.club.plongee.formation.repository.ExerciceSeanceRepository;
import fr.club.plongee.planning.repository.GroupeEntrainementRepository;
import fr.club.plongee.formation.repository.CursusRepository;
import fr.club.plongee.formation.domain.Participation;
import fr.club.plongee.formation.repository.ParticipationRepository;
import fr.club.plongee.formation.repository.PhotoEleveRepository;
import fr.club.plongee.formation.domain.Seance;
import fr.club.plongee.formation.repository.SeanceRepository;
import fr.club.plongee.progression.domain.ProgressionType;
import fr.club.plongee.progression.repository.ProgressionTypeRepository;
import fr.club.plongee.progression.service.EcheancesProgression;
import fr.club.plongee.referentiel.domain.BlocCompetence;
import fr.club.plongee.referentiel.ExerciceCompetenceController;
import fr.club.plongee.referentiel.SchemaExerciceService;
import fr.club.plongee.referentiel.domain.Critere;
import fr.club.plongee.referentiel.domain.ExerciceCompetence;
import fr.club.plongee.referentiel.repository.ExerciceCompetenceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Assemble la grille de suivi d'un eleve : referentiel + etat courant + validations. */
@Service
public class GrilleService {

    public record CritereVue(Long id, int ordre, String savoirFaire, String critereRealisation,
                             String statut, String parQui, LocalDate le, String commentaire,
                             /** N2/N3 : derniere note prise en piscine ou fosse ; null sinon. */
                             SuiviEntrainementVue entrainement,
                             /** Exercice de la derniere note ; null sans exercice. */
                             ExerciceNoteVue exercice,
                             /** Etat de cet exercice (statut : celui du critere qui en decoule). */
                             String statutExercice,
                             /**
                              * Derniere note de chaque exercice sur ce critere (milieu naturel et
                              * entrainement a part) : la notation sous un exercice de la seance
                              * montre l'etat de l'exercice, pas celui du critere.
                              */
                             List<EtatExerciceVue> etatsExercices,
                             /** Critère validé seul (choix du club, 2026) ; null sinon. */
                             ValidationCritereVue validation,
                             /** Accords des encadrants du groupe pour valider ce critère seul. */
                             List<AccordVue> accords,
                             /** Exercices de maîtrise obligatoires de ce critère pas encore acquis. */
                             List<String> maitriseAttendue,
                             /** La dernière note est un NT « non travaillé » sur sa séance (statut : l'état d'avant). */
                             boolean nonTravaille) {}

    public record ValidationCritereVue(LocalDate le, String par) {}

    /**
     * Derniere note d'un exercice pour un critere : {@code exerciceId} pour un exercice
     * de la base, sinon {@code exerciceLibre} (intitule copie). {@code statut} : l'etat
     * saisi pour l'exercice ; {@code phase} : celle de l'exercice noté (copiée pour un libre).
     */
    public record EtatExerciceVue(Long exerciceId, String exerciceLibre, boolean entrainement,
                                  String statut, String parQui, LocalDate le, String commentaire,
                                  String phase) {}

    /** Suivi d'entrainement d'un critere (N2/N3) : ne compte pas pour l'acquisition. */
    public record SuiviEntrainementVue(String statut, String parQui, LocalDate le, String commentaire,
                                       ExerciceNoteVue exercice, String statutExercice) {}

    /** L'exercice sur lequel une note a ete prise : de quoi afficher « M 1.7 » sans autre requete. */
    /** {@code critereIds} : critères travaillés, renseignés seulement pour le programme d'une séance. */
    public record ExerciceNoteVue(Long id, String numero, String intitule, String phase, Long blocId,
                                  List<Long> critereIds) {

        public static ExerciceNoteVue de(ExerciceCompetence e) {
            return e == null ? null : new ExerciceNoteVue(e.getId(), e.getNumero(), e.getIntitule(),
                    e.getPhase().name(), e.getBloc().getId(), null);
        }

        /** Exercice d'une note : de la base, ou libre (sans id ni numéro, l'intitulé et la phase copiés). */
        public static ExerciceNoteVue de(Evaluation note) {
            if (note.getExercice() != null) return de(note.getExercice());
            if (note.getExerciceLibre() == null || note.getPhaseExercice() == null) return null;
            return new ExerciceNoteVue(null, null, note.getExerciceLibre(), note.getPhaseExercice().name(), null, null);
        }

        /** À appeler dans une transaction : lit les critères de l'exercice. */
        public static ExerciceNoteVue avecCriteres(ExerciceCompetence e) {
            return e == null ? null : new ExerciceNoteVue(e.getId(), e.getNumero(), e.getIntitule(),
                    e.getPhase().name(), e.getBloc().getId(), e.getCriteres().stream().map(Critere::getId).toList());
        }
    }

    public record BlocVue(Long id, String intitule,
                          boolean evaluationTransverse, boolean validerEnDernier,
                          int acquis, int total, boolean valide,
                          /** NT / ECA / A, lu par les synthèses (groupe, fiche de l'eleve). */
                          EtatCompetence etat,
                          /** Criteres acquis a l'entrainement en piscine ou fosse (N2/N3). */
                          int acquisEntrainement,
                          LocalDate dateValidation, String valideePar,
                          /** Etiquette "Commun"/"PA20"/"PE40"... pour les niveaux qui se scindent en qualifications. */
                          String regroupement,
                          /** Revisions post-PE20 uniquement : null sur les blocs plus anciens. */
                          String competenceAttendue, String comportement,
                          String theorie, String modalitesEvaluation,
                          /** Fin de la derniere periode de la progression suivie qui contient le bloc ; null sinon. */
                          LocalDate echeance, boolean enRetard,
                          /**
                           * Progression decoupee par plongees : derniere plongee de la derniere
                           * etape qui contient le bloc ({@code echeance} reste null) ; null sinon.
                           */
                          Integer echeancePlongee,
                          List<CritereVue> criteres,
                          /** Base d'exercices de la competence (actifs), proposes a la notation. */
                          List<ExerciceCompetenceController.ExerciceVue> exercices,
                          /**
                           * Critères tous acquis mais exercices de maîtrise manquants : numéros des
                           * obligatoires pas encore acquis ({@code maitriseObligatoire}), ou, sans
                           * exercice obligatoire, de ceux dont un seul suffit (choix du club, 2026).
                           */
                          List<String> maitriseAttendue, boolean maitriseObligatoire,
                          /** Accords des encadrants du groupe pour valider la compétence, dans l'ordre. */
                          List<AccordVue> accords) {}

    public record AccordVue(Long moniteurId, String nom, LocalDate le) {}

    /** Une periode de la progression suivie par le cursus : le front en tire les blocs « au programme ». */
    public record PeriodeGrilleVue(String intitule, Integer moisDebut, Integer moisFin,
                                   Integer plongeeDebut, Integer plongeeFin, String milieu, String note,
                                   List<Long> blocIds) {}

    public record GrilleVue(Long cursusId, Long eleveId, String eleve, boolean aPhoto,
                            String email, String telephone, String contactUrgenceNom,
                            String contactUrgenceTelephone,
                            LocalDate dateNaissance, LocalDate certificatValideJusquAu,
                            String tailleGilet, String tailleCombinaison,
                            String niveau, String versionMft,
                            String saison, String statut, boolean milieuNaturelExclusif,
                            String niveauEncadrantValidation, int prerogativeProfondeur,
                            int seancesNage, int seancesBloc, int seancesPlongee,
                            int criteresAcquis, int criteresTotal,
                            List<BlocVue> blocs,
                            /** Progression suivie par la saison pour ce referentiel ; null et liste vide sinon. */
                            String progression, List<PeriodeGrilleVue> periodes,
                            /** MOIS ou PLONGEES (decoupage de la progression) ; null sans progression. */
                            String decoupage,
                            /**
                             * Numero de plongee en milieu naturel de l'eleve pour chaque seance ou il
                             * est present en milieu naturel (1 = sa premiere), a venir comprises :
                             * l'etape « au programme » d'une progression decoupee par plongees.
                             */
                            Map<Long, Integer> numerosPlongee,
                            /** Plongees en milieu naturel deja faites (seance passee ou du jour). */
                            int plongeesFaites,
                            /** Seances ou l'eleve est note present : les seules proposees pour le noter. */
                            List<Long> seancesPresent,
                            /** Programme d'exercices des seances de la saison : sa formation et les exercices communs. */
                            List<ProgrammeGrilleVue> programmes,
                            /**
                             * Referents du groupe d'entrainement de l'eleve : ils notent au nom d'un autre
                             * encadrant et valident une competence seuls.
                             */
                            List<Long> referentIds,
                            Long referentielId,
                            /**
                             * Encadrants du groupe habilites au niveau : la validation d'une competence
                             * attend l'accord de la moitie d'entre eux ({@code accordsRequis}) ; liste
                             * vide et 0 sans groupe, la competence se valide alors par un seul encadrant.
                             */
                            List<Long> votantIds, int accordsRequis) {}

    /** Un exercice du programme d'une seance, vu depuis la fiche d'un eleve. */
    public record ExerciceGrilleVue(String intitule, String consignes, Integer dureeMinutes,
                                    /** Groupe d'entrainement qui l'a prepare ; null : programme commun. */
                                    String groupe, List<Long> critereIds,
                                    /** Exercice de la base dont il est tire ; null sinon. */
                                    ExerciceNoteVue exerciceBase,
                                    /** Phase (celle de la base, ou choisie pour un exercice libre) ; null sinon. */
                                    String phase,
                                    /** Celui de la base, ou saisi pour un exercice libre ; null sinon. */
                                    String critereReussite,
                                    /** Schéma de la base, ou {@code schemaId} pour un exercice libre. */
                                    boolean aSchema, Long schemaId) {}

    /** Seulement les seances qui ont au moins un exercice. */
    public record ProgrammeGrilleVue(Long seanceId, List<ExerciceGrilleVue> exercices) {}

    /** Vue globale d'un élève : une colonne par séance, comme l'onglet individuel du tableur. */
    public record SeanceEnTeteVue(Long id, LocalDate date, String lieu, String milieu) {}

    /**
     * {@code entrainement} : N2/N3 noté en piscine ou fosse, sans effet sur l'acquisition ;
     * {@code exerciceId} : exercice de la base noté, détaillé dans {@link MatriceVue#exercices}.
     */
    public record CelluleVue(Long seanceId, LocalDate date, String statut, String parQui,
                             boolean entrainement, Long exerciceId, String commentaire,
                             /** Etat de l'exercice noté ; statut est celui du critère qui en découle. */
                             String statutExercice,
                             /** Exercice libre du programme noté (intitulé et phase copiés) ; null sinon. */
                             String exerciceLibre, String phaseExercice) {}

    public record LigneMatriceVue(Long critereId, String blocIntitule, String regroupement,
                                  String savoirFaire, List<CelluleVue> historique) {}

    /**
     * {@code milieuNaturelExclusif} : N2/N3, la vue sépare entraînement et milieu naturel ;
     * {@code exercices} : les exercices de la base notés pour cet élève, avec leur détail.
     */
    public record MatriceVue(String eleve, String niveau, boolean milieuNaturelExclusif,
                             List<SeanceEnTeteVue> seances, List<LigneMatriceVue> lignes,
                             List<ExerciceCompetenceController.ExerciceVue> exercices,
                             /** Programme d'exercices de chaque séance : le commun et celui du groupe de l'élève. */
                             List<ProgrammeGrilleVue> programmes,
                             /** Séances où l'élève est noté présent, même sans note : leur programme reste visible. */
                             List<Long> seancesPresent) {}

    private final CursusRepository cursusRepository;
    private final EvaluationService evaluationService;
    private final ValidationCompetenceRepository validations;
    private final ParticipationRepository participations;
    private final SeanceRepository seances;
    private final PhotoEleveRepository photos;
    private final ProgressionTypeRepository progressions;
    private final ExerciceSeanceRepository exercices;
    private final GroupeEntrainementRepository groupes;
    private final ExerciceCompetenceRepository exercicesBase;
    private final SchemaExerciceService schemas;
    private final AccordValidationRepository accords;
    private final ValidationParAccordService validationParAccord;
    private final ValidationCritereRepository validationsCritere;
    private final AccordValidationCritereRepository accordsCritere;

    public GrilleService(CursusRepository cursusRepository, EvaluationService evaluationService,
                         ValidationCompetenceRepository validations,
                         AccordValidationRepository accords,
                         ValidationParAccordService validationParAccord,
                         ValidationCritereRepository validationsCritere,
                         AccordValidationCritereRepository accordsCritere,
                         ParticipationRepository participations,
                         SeanceRepository seances,
                         PhotoEleveRepository photos,
                         ProgressionTypeRepository progressions,
                         ExerciceSeanceRepository exercices,
                         GroupeEntrainementRepository groupes,
                         ExerciceCompetenceRepository exercicesBase,
                         SchemaExerciceService schemas) {
        this.exercicesBase = exercicesBase;
        this.schemas = schemas;
        this.accords = accords;
        this.validationParAccord = validationParAccord;
        this.validationsCritere = validationsCritere;
        this.accordsCritere = accordsCritere;
        this.cursusRepository = cursusRepository;
        this.evaluationService = evaluationService;
        this.validations = validations;
        this.participations = participations;
        this.seances = seances;
        this.photos = photos;
        this.progressions = progressions;
        this.exercices = exercices;
        this.groupes = groupes;
    }

    @Transactional(readOnly = true)
    public GrilleVue grille(Long cursusId) {
        Cursus cursus = cursusRepository.chargerComplet(cursusId)
                .orElseThrow(() -> new RessourceIntrouvableException("Cursus introuvable"));

        Map<Long, Evaluation> etat = evaluationService.etatCourant(cursusId);
        Map<Long, Evaluation> entrainement = evaluationService.etatEntrainement(cursusId);
        Map<Long, List<EtatExerciceVue>> etatsExercices = etatsExercices(cursusId);
        Map<Long, ValidationCompetence> valide = validations.findByCursusId(cursusId).stream()
                .collect(Collectors.toMap(v -> v.getBloc().getId(), v -> v));
        Map<Long, List<AccordVue>> accordsParBloc = accords.duCursus(cursusId).stream()
                .collect(Collectors.groupingBy(a -> a.getBloc().getId(), Collectors.mapping(
                        a -> new AccordVue(a.getMoniteur().getId(), a.getMoniteur().nomComplet(), a.getDateAccord()),
                        Collectors.toList())));
        Map<Long, ValidationCritere> validationsCritere = this.validationsCritere.duCursus(cursusId).stream()
                .collect(Collectors.toMap(v -> v.getCritere().getId(), v -> v));
        Map<Long, List<AccordVue>> accordsParCritere = accordsCritere.duCursus(cursusId).stream()
                .collect(Collectors.groupingBy(a -> a.getCritere().getId(), Collectors.mapping(
                        a -> new AccordVue(a.getMoniteur().getId(), a.getMoniteur().nomComplet(), a.getDateAccord()),
                        Collectors.toList())));

        // Progression suivie par la saison pour ce referentiel : echeance de chaque bloc.
        // Le retard n'a de sens que pour une formation en cours.
        ProgressionType progression = progressions
                .suivie(cursus.getSaison().getId(), cursus.getReferentiel().getId()).orElse(null);
        Map<Long, LocalDate> echeances = progression == null ? Map.of()
                : EcheancesProgression.parBloc(progression, cursus.getSaison().getDateDebut());
        Map<Long, Integer> echeancesPlongee = progression == null ? Map.of()
                : EcheancesProgression.parBlocEnPlongees(progression);
        boolean enCours = cursus.getStatut() == Cursus.Statut.EN_COURS;
        LocalDate aujourdhui = Calendrier.aujourdhui();

        // Numero de chaque plongee en milieu naturel de l'eleve : etape d'une progression par plongees.
        List<Seance> plongees = participations.plongeesEnMilieuNaturel(cursusId);
        Map<Long, Integer> numerosPlongee = new java.util.LinkedHashMap<>();
        for (Seance s : plongees) numerosPlongee.put(s.getId(), numerosPlongee.size() + 1);
        int plongeesFaites = (int) plongees.stream().filter(s -> !s.estAVenir()).count();
        int plongeesFaitesAvantAujourdhui = (int) plongees.stream()
                .filter(s -> s.getDateSeance().isBefore(aujourdhui)).count();

        java.util.Set<Long> avecSchema = schemas.exercicesAvecSchema(cursus.getReferentiel().getId());
        Map<Long, List<ExerciceCompetenceController.ExerciceVue>> exercicesParBloc = exercicesBase
                .parReferentiel(cursus.getReferentiel().getId()).stream()
                .filter(ExerciceCompetence::isActif)
                .map(e -> ExerciceCompetenceController.ExerciceVue.de(e, avecSchema))
                .collect(Collectors.groupingBy(ExerciceCompetenceController.ExerciceVue::blocId));

        int acquisTotal = 0;
        int total = 0;
        List<BlocVue> blocs = new java.util.ArrayList<>();

        for (BlocCompetence bloc : blocsGroupesParRegroupement(cursus.getReferentiel().getBlocs())) {
            boolean blocValide = valide.containsKey(bloc.getId());
            List<CritereVue> criteres = bloc.getCriteres().stream()
                    .map(c -> critereVue(c, etat.get(c.getId()), entrainement.get(c.getId()),
                            etatsExercices.getOrDefault(c.getId(), List.of()),
                            validationsCritere.get(c.getId()),
                            accordsParCritere.getOrDefault(c.getId(), List.of()),
                            // Seulement là où la validation du critère se propose : acquis, ni lui ni le bloc validés.
                            !blocValide && !validationsCritere.containsKey(c.getId()) && etat.get(c.getId()) != null
                                    && etat.get(c.getId()).getStatut() == StatutAcquisition.ACQUIS
                                    ? evaluationService.obligatoiresManquants(cursusId, c).stream()
                                            .map(ExerciceCompetence::getNumero).toList()
                                    : List.of()))
                    .toList();
            int acquis = (int) criteres.stream()
                    .filter(c -> StatutAcquisition.ACQUIS.name().equals(c.statut())).count();
            acquisTotal += acquis;
            total += criteres.size();

            ValidationCompetence v = valide.get(bloc.getId());
            EvaluationService.ExigenceMaitrise exigence = evaluationService.exigenceMaitrise(cursusId, bloc);
            blocs.add(new BlocVue(bloc.getId(), bloc.getIntitule(),
                    bloc.isEvaluationTransverse(), bloc.isValiderEnDernier(),
                    acquis, criteres.size(), v != null,
                    EtatCompetence.de(v != null, criteres),
                    (int) criteres.stream().filter(c -> c.entrainement() != null
                            && StatutAcquisition.ACQUIS.name().equals(c.entrainement().statut())).count(),
                    v == null ? null : v.getDateValidation(),
                    v == null ? null : v.getMoniteur().nomComplet(),
                    bloc.getRegroupement(),
                    bloc.getCompetenceAttendue(), bloc.getComportement(),
                    bloc.getTheorie(), bloc.getModalitesEvaluation(),
                    echeances.get(bloc.getId()),
                    enCours && (EcheancesProgression.enRetard(echeances.get(bloc.getId()), aujourdhui,
                            v != null, acquis, criteres.size())
                            || EcheancesProgression.enRetardEnPlongees(echeancesPlongee.get(bloc.getId()),
                            plongeesFaitesAvantAujourdhui, v != null, acquis, criteres.size())),
                    echeancesPlongee.get(bloc.getId()),
                    criteres,
                    exercicesParBloc.getOrDefault(bloc.getId(), List.of()),
                    v == null && acquis == criteres.size()
                            ? exigence.restants().stream().map(ExerciceCompetence::getNumero).toList()
                            : List.of(),
                    exigence.parObligatoires(),
                    accordsParBloc.getOrDefault(bloc.getId(), List.of())));
        }

        Long eleveId = cursus.getEleve().getId();
        List<Long> votantIds = validationParAccord.votants(cursus).stream()
                .map(fr.club.plongee.securite.domain.Utilisateur::getId).toList();
        return new GrilleVue(cursus.getId(), eleveId, cursus.getEleve().nomComplet(),
                cursus.getEleve().isAutorisationImage() && photos.existsById(eleveId),
                cursus.getEleve().getEmail(), cursus.getEleve().getTelephone(),
                cursus.getEleve().getContactUrgenceNom(), cursus.getEleve().getContactUrgenceTelephone(),
                cursus.getEleve().getDateNaissance(), cursus.getEleve().getCertificatValideJusquAu(),
                cursus.getEleve().getTailleGilet(), cursus.getEleve().getTailleCombinaison(),
                cursus.getReferentiel().getNiveau().name(),
                cursus.getReferentiel().getVersionMft(),
                cursus.getSaison().getLibelle(),
                cursus.getStatut().name(),
                cursus.getReferentiel().isMilieuNaturelExclusif(),
                cursus.getReferentiel().getNiveauEncadrantValidation().name(),
                cursus.getReferentiel().getPrerogativeProfondeur(),
                (int) participations.compterAtelier(cursusId, Participation.Atelier.NAGE),
                (int) participations.compterAtelier(cursusId, Participation.Atelier.BLOC),
                (int) participations.compterAtelier(cursusId, Participation.Atelier.PLONGEE),
                acquisTotal, total, blocs,
                progression == null ? null : progression.getNom(),
                progression == null ? List.of() : periodesVue(progression),
                progression == null ? null : progression.getDecoupage().name(),
                numerosPlongee, plongeesFaites,
                participations.seancesOuPresent(cursusId),
                programmes(cursus, avecSchema),
                groupes.referentsDeLEleve(cursus.getSaison().getId(), eleveId),
                cursus.getReferentiel().getId(),
                votantIds, ValidationParAccordService.accordsRequis(votantIds.size()));
    }

    /**
     * Programme commun de chaque séance, puis celui du groupe d'entraînement de l'élève.
     * {@code avecSchema} : exercices de la base de la formation du cursus qui ont un schéma.
     */
    private List<ProgrammeGrilleVue> programmes(Cursus cursus, java.util.Set<Long> avecSchema) {
        Long saisonId = cursus.getSaison().getId();
        Long groupeId = groupes.groupeDeLEleve(saisonId, cursus.getEleve().getId()).stream().findFirst().orElse(null);
        Map<Long, List<ExerciceGrilleVue>> parSeance = new java.util.LinkedHashMap<>();
        exercices.pourLaFiche(saisonId, cursus.getReferentiel().getId(), groupeId).stream()
                .sorted(java.util.Comparator.comparing((ExerciceSeance e) -> e.getGroupe() != null))
                .forEach(e -> parSeance.computeIfAbsent(e.getSeance().getId(), k -> new ArrayList<>())
                        .add(new ExerciceGrilleVue(e.getIntitule(), e.getConsignes(), e.getDureeMinutes(),
                                e.getGroupe() == null ? null : e.getGroupe().getNom(),
                                e.getCriteres().stream().map(Critere::getId).toList(),
                                ExerciceNoteVue.avecCriteres(e.getExerciceCompetence()),
                                e.phaseEffective() == null ? null : e.phaseEffective().name(),
                                e.critereReussiteEffectif(),
                                fr.club.plongee.formation.service.ProgrammeSeanceService.aSchema(e, avecSchema),
                                e.getExerciceCompetence() == null ? e.getSchemaId() : null)));
        return parSeance.entrySet().stream()
                .map(en -> new ProgrammeGrilleVue(en.getKey(), en.getValue()))
                .toList();
    }

    private static List<PeriodeGrilleVue> periodesVue(ProgressionType p) {
        return p.getPeriodes().stream()
                .sorted(java.util.Comparator.comparingInt(fr.club.plongee.progression.domain.PeriodeProgression::getRang))
                .map(pp -> new PeriodeGrilleVue(pp.getIntitule(), pp.getMoisDebut(), pp.getMoisFin(),
                        pp.getPlongeeDebut(), pp.getPlongeeFin(),
                        pp.getMilieu() == null ? null : pp.getMilieu().name(), pp.getNote(),
                        pp.getBlocs().stream().map(BlocCompetence::getId).toList()))
                .toList();
    }

    /**
     * Reordonne les blocs pour que ceux qui partagent le meme regroupement
     * (etiquette "Commun"/"PA20"/"PE40"...) soient contigus, meme si le MFT
     * les intercale (ex. un bloc theorique PA20 place apres les blocs PE40).
     * Ordre stable : chaque regroupement apparait a la position de son premier
     * bloc rencontre, l'ordre interne au groupe restant celui du referentiel.
     */
    private List<BlocCompetence> blocsGroupesParRegroupement(List<BlocCompetence> blocs) {
        Map<String, List<BlocCompetence>> parRegroupement = new java.util.LinkedHashMap<>();
        for (BlocCompetence bloc : blocs) {
            parRegroupement.computeIfAbsent(bloc.getRegroupement(), k -> new ArrayList<>()).add(bloc);
        }
        return parRegroupement.values().stream().flatMap(List::stream).toList();
    }

    /**
     * Par critère, la dernière note (plus grand id, table en ajout seul) de chaque
     * exercice, de la base ou libre, à part pour l'entraînement en piscine ou fosse.
     * Une note sans exercice n'y figure pas.
     */
    private Map<Long, List<EtatExerciceVue>> etatsExercices(Long cursusId) {
        Map<Long, Map<String, Evaluation>> dernieres = new java.util.HashMap<>();
        List<Evaluation> historique = evaluationService.historiqueCursus(cursusId);
        java.util.Set<Long> annulees = EvaluationService.annuleesParNonTravaille(historique);
        historique.stream()
                .filter(e -> e.getExercice() != null || e.getExerciceLibre() != null)
                // Un exercice passé en NT reprend sa note d'avant (ou rien) : ni la note annulée, ni le NT.
                .filter(e -> !e.isNonTravaille() && !annulees.contains(e.getId()))
                .sorted(java.util.Comparator.comparing(Evaluation::getId))
                .forEach(e -> dernieres.computeIfAbsent(e.getCritere().getId(), k -> new java.util.LinkedHashMap<>())
                        .put((e.isEntrainement() ? "e" : "n")
                                + (e.getExercice() != null ? "#" + e.getExercice().getId() : "L" + e.getExerciceLibre()), e));
        Map<Long, List<EtatExerciceVue>> parCritere = new java.util.HashMap<>();
        dernieres.forEach((critereId, parExercice) -> parCritere.put(critereId, parExercice.values().stream()
                .map(e -> new EtatExerciceVue(
                        e.getExercice() == null ? null : e.getExercice().getId(),
                        e.getExercice() == null ? e.getExerciceLibre() : null,
                        e.isEntrainement(),
                        (e.getStatutExercice() != null ? e.getStatutExercice() : e.getStatut()).name(),
                        e.getMoniteur().nomComplet(), e.getDateEvaluation(), e.getCommentaire(),
                        e.phaseDeLExercice() == null ? null : e.phaseDeLExercice().name()))
                .toList()));
        return parCritere;
    }

    private CritereVue critereVue(Critere c, Evaluation e, Evaluation entrainement, List<EtatExerciceVue> etatsExercices,
                                  ValidationCritere validation, List<AccordVue> accords, List<String> maitriseAttendue) {
        return new CritereVue(c.getId(), c.getOrdre(), c.getSavoirFaire(), c.getCritereRealisation(),
                e == null ? StatutAcquisition.NON_ABORDE.name() : e.getStatut().name(),
                e == null ? null : e.getMoniteur().nomComplet(),
                e == null ? null : e.getDateEvaluation(),
                e == null ? null : e.getCommentaire(),
                entrainement == null ? null : new SuiviEntrainementVue(entrainement.getStatut().name(),
                        entrainement.getMoniteur().nomComplet(), entrainement.getDateEvaluation(),
                        entrainement.getCommentaire(), ExerciceNoteVue.de(entrainement),
                        nom(entrainement.getStatutExercice())),
                e == null ? null : ExerciceNoteVue.de(e),
                e == null ? null : nom(e.getStatutExercice()),
                etatsExercices,
                validation == null ? null
                        : new ValidationCritereVue(validation.getDateValidation(), validation.getMoniteur().nomComplet()),
                accords, maitriseAttendue, e != null && e.isNonTravaille() && ExerciceNoteVue.de(e) == null);
    }

    private static String nom(StatutAcquisition statut) {
        return statut == null ? null : statut.name();
    }

    /**
     * Une ligne par critère du référentiel, une cellule par saisie passée
     * (la table étant en ajout seul, un critère revu en séance peut porter
     * plusieurs cellules) : la table de suivi complète d'un élève.
     */
    @Transactional(readOnly = true)
    public MatriceVue matrice(Long cursusId) {
        Cursus cursus = cursusRepository.chargerComplet(cursusId)
                .orElseThrow(() -> new RessourceIntrouvableException("Cursus introuvable"));

        // Une séance passée en NT n'a plus de note : ni les notes annulées, ni la ligne NT
        // elle-même. Le NT d'un exercice reste visible : il porte l'état recalculé du critère.
        List<Evaluation> toutes = evaluationService.historiqueCursus(cursusId);
        java.util.Set<Long> annulees = EvaluationService.annuleesParNonTravaille(toutes);
        Map<Long, List<Evaluation>> parCritere = toutes.stream()
                .filter(e -> !annulees.contains(e.getId()))
                .filter(e -> !e.isNonTravaille() || e.getExercice() != null || e.getExerciceLibre() != null)
                .collect(Collectors.groupingBy(e -> e.getCritere().getId()));

        List<LigneMatriceVue> lignes = new ArrayList<>();
        for (BlocCompetence bloc : blocsGroupesParRegroupement(cursus.getReferentiel().getBlocs())) {
            for (Critere c : bloc.getCriteres()) {
                List<CelluleVue> historique = parCritere.getOrDefault(c.getId(), List.of()).stream()
                        .map(e -> new CelluleVue(e.getSeance() == null ? null : e.getSeance().getId(),
                                e.getDateEvaluation(), e.getStatut().name(), e.getMoniteur().nomComplet(),
                                e.isEntrainement(), e.getExercice() == null ? null : e.getExercice().getId(),
                                e.getCommentaire(), nom(e.getStatutExercice()),
                                e.getExerciceLibre(),
                                e.getPhaseExercice() == null ? null : e.getPhaseExercice().name()))
                        .toList();
                lignes.add(new LigneMatriceVue(c.getId(), bloc.getIntitule(), bloc.getRegroupement(),
                        c.getSavoirFaire(), historique));
            }
        }

        List<Seance> seancesSaison = seances.findBySaisonIdOrderByDateSeanceAscOrdreAsc(cursus.getSaison().getId());
        List<SeanceEnTeteVue> entetes = seancesSaison.stream()
                .map(s -> new SeanceEnTeteVue(s.getId(), s.getDateSeance(), s.getLieu(), s.getMilieu().name()))
                .toList();

        java.util.Set<Long> avecSchema = schemas.exercicesAvecSchema(cursus.getReferentiel().getId());
        return new MatriceVue(cursus.getEleve().nomComplet(), cursus.getReferentiel().getNiveau().name(),
                cursus.getReferentiel().isMilieuNaturelExclusif(), entetes, lignes,
                exercicesBase.parReferentiel(cursus.getReferentiel().getId()).stream()
                        .map(e -> ExerciceCompetenceController.ExerciceVue.de(e, avecSchema))
                        .toList(),
                programmes(cursus, avecSchema),
                participations.seancesOuPresent(cursusId));
    }
}
