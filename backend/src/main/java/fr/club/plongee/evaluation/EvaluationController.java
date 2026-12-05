package fr.club.plongee.evaluation;

import fr.club.plongee.delivrance.service.RegleDelivranceService;
import fr.club.plongee.evaluation.domain.Evaluation;
import fr.club.plongee.evaluation.domain.StatutAcquisition;
import fr.club.plongee.evaluation.service.EvaluationService;
import fr.club.plongee.evaluation.service.FichePdfService;
import fr.club.plongee.evaluation.service.GrilleService;
import fr.club.plongee.evaluation.service.ValidationParAccordService;
import fr.club.plongee.referentiel.domain.PhaseExercice;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import fr.club.plongee.securite.UtilisateurPrincipal;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/cursus/{cursusId}")
public class EvaluationController {

    public record DemandeNotation(@NotNull Long critereId, Long seanceId,
                                  @NotNull StatutAcquisition statut,
                                  String commentaire, LocalDate dateEvaluation,
                                  String referenceClient,
                                  /** Exercice de la base sur lequel le critère est noté. */
                                  Long exerciceId,
                                  /** À défaut, intitulé d'un exercice libre du programme de la séance. */
                                  String exerciceLibre,
                                  /** Référent du groupe : encadrant au nom duquel il note ; null sinon. */
                                  Long pourMoniteurId,
                                  /** Phase d'un exercice libre hors programme, saisi sur place ; null sinon. */
                                  PhaseExercice phaseLibre) {}

    public record DemandeValidation(String commentaire) {}

    public record EvaluationVue(Long id, Long critereId, String statut, String commentaire,
                                LocalDate dateEvaluation, String parQui,
                                /** Référent qui a saisi la note au nom de parQui ; null s'il a noté lui-même. */
                                String saisiPar,
                                /** N2/N3 noté en piscine ou fosse : suivi d'entraînement. */
                                boolean entrainement,
                                /** Exercice noté ; null pour une note sans exercice. */
                                GrilleService.ExerciceNoteVue exercice,
                                /** État de l'exercice noté ; statut est celui du critère qui en découle. */
                                String statutExercice) {}

    private final EvaluationService evaluations;
    private final GrilleService grilles;
    private final RegleDelivranceService regles;
    private final FichePdfService fichePdfService;
    private final ValidationParAccordService validationParAccord;

    public EvaluationController(EvaluationService evaluations, GrilleService grilles,
                                RegleDelivranceService regles, FichePdfService fichePdfService,
                                ValidationParAccordService validationParAccord) {
        this.validationParAccord = validationParAccord;
        this.evaluations = evaluations;
        this.grilles = grilles;
        this.regles = regles;
        this.fichePdfService = fichePdfService;
    }

    /** Lecture : encadrants, administratifs, ou l'eleve pour son propre cursus. */
    @GetMapping("/grille")
    @PreAuthorize("@habilitation.peutConsulter(#cursusId, authentication)")
    public GrilleService.GrilleVue grille(@PathVariable Long cursusId) {
        return grilles.grille(cursusId);
    }

    /** Même contenu que la grille, mis en page pour l'impression ou l'archivage. */
    @GetMapping(value = "/fiche.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("@habilitation.peutConsulter(#cursusId, authentication)")
    public ResponseEntity<byte[]> fichePdf(@PathVariable Long cursusId) {
        FichePdfService.FichePdf fiche = fichePdfService.genererFiche(cursusId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fiche.nomFichier() + "\"")
                .body(fiche.contenu());
    }

    /** Saisie : role MONITEUR, actif, et niveau d'encadrement suffisant pour ce brevet. */
    @PostMapping("/evaluations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('MONITEUR') and @habilitation.peutEvaluer(#cursusId, authentication)")
    public EvaluationVue noter(@PathVariable Long cursusId,
                               @Valid @RequestBody DemandeNotation demande,
                               @AuthenticationPrincipal UtilisateurPrincipal auteur) {
        Evaluation e = evaluations.noter(cursusId,
                new EvaluationService.Notation(demande.critereId(), demande.seanceId(),
                        demande.statut(), demande.commentaire(), demande.dateEvaluation(),
                        demande.referenceClient(), demande.exerciceId(), demande.exerciceLibre(),
                        demande.pourMoniteurId(), demande.phaseLibre()),
                auteur);
        return vue(e);
    }

    @GetMapping("/criteres/{critereId}/historique")
    @PreAuthorize("@habilitation.peutConsulter(#cursusId, authentication)")
    public List<EvaluationVue> historique(@PathVariable Long cursusId, @PathVariable Long critereId) {
        return evaluations.historique(cursusId, critereId).stream().map(this::vue).toList();
    }

    /** Vue globale d'un élève : une colonne par séance, comme l'onglet individuel du tableur. */
    @GetMapping("/matrice")
    @PreAuthorize("@habilitation.peutConsulter(#cursusId, authentication)")
    public GrilleService.MatriceVue matrice(@PathVariable Long cursusId) {
        return grilles.matrice(cursusId);
    }

    /**
     * Propose ou accepte la validation d'une compétence : validée dès que la
     * moitié des encadrants du groupe de l'élève l'ont acceptée, tout de suite
     * par un référent du groupe ou pour un élève sans groupe.
     */
    @PostMapping("/competences/{blocId}/validation")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('MONITEUR') and @habilitation.peutEvaluer(#cursusId, authentication)")
    public ValidationParAccordService.EtatValidation validerCompetence(
            @PathVariable Long cursusId, @PathVariable Long blocId,
            @RequestBody(required = false) DemandeValidation demande,
            @AuthenticationPrincipal UtilisateurPrincipal auteur) {
        return validationParAccord.accepter(cursusId, blocId,
                demande == null ? null : demande.commentaire(), auteur);
    }

    /** Même vote pour un critère technique seul (choix du club, 2026). */
    @PostMapping("/criteres/{critereId}/validation")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('MONITEUR') and @habilitation.peutEvaluer(#cursusId, authentication)")
    public ValidationParAccordService.EtatValidation validerCritere(
            @PathVariable Long cursusId, @PathVariable Long critereId,
            @AuthenticationPrincipal UtilisateurPrincipal auteur) {
        return validationParAccord.accepterCritere(cursusId, critereId, auteur);
    }

    @GetMapping("/eligibilite")
    @PreAuthorize("@habilitation.peutConsulter(#cursusId, authentication)")
    public RegleDelivranceService.Eligibilite eligibilite(@PathVariable Long cursusId) {
        return regles.eligibilite(cursusId);
    }

    @PostMapping("/delivrance")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('MONITEUR')")
    public void delivrer(@PathVariable Long cursusId,
                         @RequestParam(required = false) String numeroBrevet,
                         @AuthenticationPrincipal UtilisateurPrincipal auteur) {
        regles.delivrer(cursusId, numeroBrevet, auteur);
    }

    /** Un NT « non travaillé » se montre tel qu'il a été saisi, pas avec l'état d'avant la séance qu'il porte. */
    private EvaluationVue vue(Evaluation e) {
        return new EvaluationVue(e.getId(), e.getCritere().getId(),
                e.isNonTravaille() ? StatutAcquisition.NON_ABORDE.name() : e.getStatut().name(),
                e.getCommentaire(), e.getDateEvaluation(), e.getMoniteur().nomComplet(),
                e.getSaisiPar() == null ? null : e.getSaisiPar().nomComplet(),
                e.isEntrainement(), GrilleService.ExerciceNoteVue.de(e),
                e.getStatutExercice() == null ? null : e.getStatutExercice().name());
    }
}
