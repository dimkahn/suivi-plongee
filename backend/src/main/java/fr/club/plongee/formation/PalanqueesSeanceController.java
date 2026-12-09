package fr.club.plongee.formation;

import fr.club.plongee.evaluation.service.HabilitationService;
import fr.club.plongee.formation.service.PalanqueesSeanceService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Palanquées d'une séance au bassin : une liste par groupe d'entraînement,
 * composée avec les présents par les encadrants du groupe (ou un admin),
 * lue par tous les encadrants, envoyée par e-mail à chaque encadrant.
 */
@RestController
@RequestMapping("/api/seances/{seanceId}/palanquees")
public class PalanqueesSeanceController {

    private final PalanqueesSeanceService service;

    public PalanqueesSeanceController(PalanqueesSeanceService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('MONITEUR','ADMIN')")
    public PalanqueesSeanceService.PalanqueesVue lire(@PathVariable Long seanceId, Authentication authentication) {
        return service.palanquees(seanceId, HabilitationService.principal(authentication));
    }

    /** Remplace les palanquées du groupe par la liste reçue, numérotées dans son ordre. */
    @PutMapping
    @PreAuthorize("hasAnyRole('MONITEUR','ADMIN')")
    public PalanqueesSeanceService.PalanqueesVue enregistrer(
            @PathVariable Long seanceId,
            @RequestParam Long groupeId,
            @RequestBody List<PalanqueesSeanceService.DemandePalanquee> palanquees,
            Authentication authentication) {
        return service.enregistrer(seanceId, groupeId, palanquees, HabilitationService.principal(authentication));
    }

    /** Envoie à chaque encadrant des palanquées du groupe la sienne, par e-mail. */
    @PostMapping("/envoi")
    @PreAuthorize("hasAnyRole('MONITEUR','ADMIN')")
    public PalanqueesSeanceService.BilanEnvoi envoyer(@PathVariable Long seanceId, @RequestParam Long groupeId,
                                                      Authentication authentication) {
        return service.envoyer(seanceId, groupeId, HabilitationService.principal(authentication));
    }
}
