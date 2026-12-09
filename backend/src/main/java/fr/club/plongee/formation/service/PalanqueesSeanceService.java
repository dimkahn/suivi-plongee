package fr.club.plongee.formation.service;

import fr.club.plongee.commun.Calendrier;
import fr.club.plongee.commun.RegleMetierException;
import fr.club.plongee.commun.RessourceIntrouvableException;
import fr.club.plongee.formation.domain.Cursus;
import fr.club.plongee.formation.domain.Eleve;
import fr.club.plongee.formation.domain.EnvoiPalanqueesSeance;
import fr.club.plongee.formation.domain.ExerciceSeance;
import fr.club.plongee.formation.domain.Milieu;
import fr.club.plongee.formation.domain.PalanqueeSeance;
import fr.club.plongee.formation.domain.Participation;
import fr.club.plongee.formation.domain.RolePalanqueeSeance;
import fr.club.plongee.formation.domain.Seance;
import fr.club.plongee.formation.repository.EnvoiPalanqueesSeanceRepository;
import fr.club.plongee.formation.repository.ExerciceSeanceRepository;
import fr.club.plongee.formation.repository.PalanqueeSeanceRepository;
import fr.club.plongee.formation.repository.ParticipationRepository;
import fr.club.plongee.formation.repository.SeanceRepository;
import fr.club.plongee.notification.courriel.Courriel;
import fr.club.plongee.notification.courriel.CourrielRendu;
import fr.club.plongee.notification.courriel.GabaritCourriel;
import fr.club.plongee.notification.service.ServiceNotification;
import fr.club.plongee.planning.domain.DisponibiliteEncadrant;
import fr.club.plongee.planning.domain.GroupeEntrainement;
import fr.club.plongee.planning.repository.AffectationEncadrantRepository;
import fr.club.plongee.planning.repository.DisponibiliteEncadrantRepository;
import fr.club.plongee.planning.repository.GroupeEntrainementRepository;
import fr.club.plongee.securite.UtilisateurPrincipal;
import fr.club.plongee.securite.domain.Utilisateur;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Palanquées d'une séance au bassin (piscine, fosse). Avant la séance, les
 * encadrants d'un groupe d'entraînement répartissent les présents en
 * palanquées : les encadrants qui ont répondu présents à la soirée, les
 * élèves annoncés présents à la séance. Chaque moniteur y a un rôle ; chaque
 * palanquée retient les exercices du programme du groupe (et du programme
 * commun), tous par défaut. Puis chaque encadrant reçoit sa palanquée par
 * e-mail. Mêmes droits que le programme d'exercices du groupe.
 *
 * <p>Un présent qui se désiste après coup reste dans sa palanquée, signalé
 * ({@code present} faux) : on ne retire personne sans prévenir. Il peut y
 * rester à l'enregistrement, mais on ne peut plus l'y ajouter.
 */
@Service
public class PalanqueesSeanceService {

    /** Au-delà, c'est plus probablement une erreur qu'un groupe. */
    public static final int PALANQUEES_MAX = 30;

    public record EncadrantPresentVue(Long utilisateurId, String prenom, String nom, String niveauEncadrement,
                                      /** Ses groupes ce soir-là : attitrés, ou celui où le planning le met. */
                                      List<Long> groupeIds) {}

    public record ElevePresentVue(Long eleveId, String prenom, String nom, String niveau,
                                  /** Son groupe d'entraînement ; null s'il n'est rangé dans aucun. */
                                  Long groupeId) {}

    public record EncadrantVue(Long utilisateurId, String prenom, String nom, String niveauEncadrement,
                               RolePalanqueeSeance role, String libelleRole, boolean present) {}

    public record EleveVue(Long eleveId, String prenom, String nom, String niveau, boolean present) {}

    public record PalanqueeVue(int numero, List<EncadrantVue> encadrants, List<EleveVue> eleves,
                               List<Long> exercicesExclus) {}

    /** Un exercice que les palanquées du groupe peuvent faire : le sien ou un exercice commun. */
    public record ExerciceVue(Long id, String intitule, Integer dureeMinutes, boolean commun) {}

    /**
     * {@code modifiable} : l'utilisateur compose ses palanquées (mêmes droits que
     * son programme) ; {@code mien} : c'est son groupe ce soir-là.
     */
    public record GroupeVue(Long id, String nom, String niveauPrepare, boolean modifiable, boolean mien,
                            List<PalanqueeVue> palanquees, List<ExerciceVue> exercices,
                            LocalDateTime envoyeesLe, boolean modifieesDepuisEnvoi) {}

    public record PalanqueesVue(Long seanceId, LocalDate date, String lieu, List<GroupeVue> groupes,
                                List<EncadrantPresentVue> encadrantsPresents, List<ElevePresentVue> elevesPresents) {}

    public record DemandeEncadrant(Long utilisateurId, RolePalanqueeSeance role) {}

    public record DemandePalanquee(List<DemandeEncadrant> encadrants, List<Long> eleveIds, List<Long> exercicesExclus) {}

    /**
     * Qui a reçu sa palanquée, qui n'a pas d'adresse, les envois refusés par la
     * messagerie, et les encadrants placés qui ne sont plus présents (rien envoyé).
     */
    public record BilanEnvoi(List<String> envoyes, List<String> sansEmail, List<String> echecs,
                             List<String> nonPresents) {}

    private final SeanceRepository seances;
    private final PalanqueeSeanceRepository palanquees;
    private final EnvoiPalanqueesSeanceRepository envois;
    private final GroupeEntrainementRepository groupes;
    private final AffectationEncadrantRepository changementsEncadrants;
    private final DisponibiliteEncadrantRepository disponibilites;
    private final ParticipationRepository participations;
    private final ExerciceSeanceRepository exercices;
    private final ServiceNotification notification;
    private final GabaritCourriel gabarit;
    private final Clock horloge;

    public PalanqueesSeanceService(SeanceRepository seances, PalanqueeSeanceRepository palanquees,
                                   EnvoiPalanqueesSeanceRepository envois, GroupeEntrainementRepository groupes,
                                   AffectationEncadrantRepository changementsEncadrants,
                                   DisponibiliteEncadrantRepository disponibilites,
                                   ParticipationRepository participations, ExerciceSeanceRepository exercices,
                                   ServiceNotification notification, GabaritCourriel gabarit, Clock horloge) {
        this.seances = seances;
        this.palanquees = palanquees;
        this.envois = envois;
        this.groupes = groupes;
        this.changementsEncadrants = changementsEncadrants;
        this.disponibilites = disponibilites;
        this.participations = participations;
        this.exercices = exercices;
        this.notification = notification;
        this.gabarit = gabarit;
        this.horloge = horloge;
    }

    @Transactional(readOnly = true)
    public PalanqueesVue palanquees(Long seanceId, UtilisateurPrincipal moi) {
        Seance seance = seanceAuBassin(seanceId);
        List<GroupeEntrainement> groupesSaison = groupes.parSaison(seance.getSaison().getId());
        Set<Long> encadrantsPresents = encadrantsPresents(seance).keySet();
        Map<Long, Cursus> elevesPresents = elevesPresents(seance);
        Map<Long, List<PalanqueeSeance>> parGroupe = palanquees.deLaSeance(seanceId).stream()
                .collect(Collectors.groupingBy(p -> p.getGroupe().getId(), LinkedHashMap::new, Collectors.toList()));
        Map<Long, EnvoiPalanqueesSeance> envoiParGroupe = envois.findBySeanceId(seanceId).stream()
                .collect(Collectors.toMap(EnvoiPalanqueesSeance::getGroupeId, Function.identity()));
        List<ExerciceSeance> programme = exercices.deLaSeance(seanceId);
        Optional<Long> groupeDuSoir = groupeDuSoir(seance, moi);

        List<GroupeVue> groupesVue = groupesSaison.stream().map(g -> {
            boolean attitre = estEncadrant(g, moi);
            boolean mien = groupeDuSoir.map(g.getId()::equals).orElse(attitre);
            EnvoiPalanqueesSeance envoi = envoiParGroupe.get(g.getId());
            List<ExerciceVue> exercicesGroupe = programme.stream()
                    .filter(e -> e.getGroupe() == null || e.getGroupe().getId().equals(g.getId()))
                    .sorted(Comparator.comparing((ExerciceSeance e) -> e.getGroupe() != null)
                            .thenComparingInt(ExerciceSeance::getOrdre))
                    .map(e -> new ExerciceVue(e.getId(), e.getIntitule(), e.getDureeMinutes(), e.getGroupe() == null))
                    .toList();
            List<PalanqueeVue> palanqueesVue = parGroupe.getOrDefault(g.getId(), List.of()).stream()
                    .map(p -> vue(p, encadrantsPresents, elevesPresents))
                    .toList();
            return new GroupeVue(g.getId(), g.getNom(), g.getNiveauPrepare(), mien || attitre || estAdmin(moi), mien,
                    palanqueesVue, exercicesGroupe,
                    envoi == null ? null : envoi.getEnvoyeesLe(), envoi != null && envoi.isModifieesDepuisEnvoi());
        }).toList();

        Map<Long, List<Long>> groupesDesEncadrants = groupesDesEncadrants(seance, groupesSaison);
        List<EncadrantPresentVue> encadrantsVue = encadrantsPresents(seance).values().stream()
                .sorted(Comparator.comparing(Utilisateur::getNom, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Utilisateur::getPrenom, String.CASE_INSENSITIVE_ORDER))
                .map(u -> new EncadrantPresentVue(u.getId(), u.getPrenom(), u.getNom(), niveau(u),
                        groupesDesEncadrants.getOrDefault(u.getId(), List.of())))
                .toList();
        Map<Long, Long> groupeDesEleves = new HashMap<>();
        groupesSaison.forEach(g -> g.getEleves().forEach(e -> groupeDesEleves.put(e.getId(), g.getId())));
        List<ElevePresentVue> elevesVue = elevesPresents.values().stream()
                .map(Cursus::getEleve)
                .sorted(Comparator.comparing(Eleve::getNom, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Eleve::getPrenom, String.CASE_INSENSITIVE_ORDER))
                .map(e -> new ElevePresentVue(e.getId(), e.getPrenom(), e.getNom(),
                        elevesPresents.get(e.getId()).getReferentiel().getNiveau().name(),
                        groupeDesEleves.get(e.getId())))
                .toList();
        return new PalanqueesVue(seanceId, seance.getDateSeance(), seance.getLieu(), groupesVue,
                encadrantsVue, elevesVue);
    }

    /**
     * Remplace les palanquées du groupe pour la séance par la liste reçue,
     * numérotées dans son ordre ; celles des autres groupes ne bougent pas.
     * Tout ou rien : une palanquée refusée n'enregistre aucune des autres.
     */
    @Transactional
    public PalanqueesVue enregistrer(Long seanceId, Long groupeId, List<DemandePalanquee> demandes,
                                     UtilisateurPrincipal moi) {
        Seance seance = seanceAuBassin(seanceId);
        GroupeEntrainement groupe = groupeModifiable(seance, groupeId, moi);
        List<DemandePalanquee> liste = demandes == null ? List.of() : demandes;
        if (liste.size() > PALANQUEES_MAX) {
            throw new RegleMetierException("Un groupe compte au plus " + PALANQUEES_MAX + " palanquées.");
        }

        Map<Long, Utilisateur> encadrantsPresents = encadrantsPresents(seance);
        Map<Long, Cursus> elevesPresents = elevesPresents(seance);
        List<PalanqueeSeance> existantes = palanquees.deLaSeance(seanceId);
        // Déjà placés dans ce groupe : un désistement après coup ne les fait pas refuser.
        Map<Long, Utilisateur> encadrantsDejaLa = new HashMap<>();
        Map<Long, Eleve> elevesDejaLa = new HashMap<>();
        // Placés dans les palanquées des autres groupes : une personne n'est que dans une palanquée.
        Map<Long, String> encadrantsAilleurs = new HashMap<>();
        Map<Long, String> elevesAilleurs = new HashMap<>();
        for (PalanqueeSeance p : existantes) {
            boolean ici = p.getGroupe().getId().equals(groupeId);
            for (PalanqueeSeance.Encadrant e : p.getEncadrants()) {
                if (ici) encadrantsDejaLa.put(e.getUtilisateur().getId(), e.getUtilisateur());
                else encadrantsAilleurs.put(e.getUtilisateur().getId(), p.getGroupe().getNom());
            }
            for (Eleve e : p.getEleves()) {
                if (ici) elevesDejaLa.put(e.getId(), e);
                else elevesAilleurs.put(e.getId(), p.getGroupe().getNom());
            }
        }
        Set<Long> exercicesPossibles = exercices.deLaSeance(seanceId).stream()
                .filter(e -> e.getGroupe() == null || e.getGroupe().getId().equals(groupeId))
                .map(ExerciceSeance::getId)
                .collect(Collectors.toSet());

        String soiree = seance.getDateSeance().format(Calendrier.DATE_FR);
        Set<Long> encadrantsPlaces = new HashSet<>();
        Set<Long> elevesPlaces = new HashSet<>();
        List<PalanqueeSeance> nouvelles = new ArrayList<>();
        int numero = 1;
        for (DemandePalanquee d : liste) {
            List<DemandeEncadrant> demandesEncadrants = d.encadrants() == null ? List.of() : d.encadrants();
            long responsables = demandesEncadrants.stream()
                    .filter(e -> e.role() == RolePalanqueeSeance.RESPONSABLE).count();
            if (responsables != 1) {
                throw new RegleMetierException("La palanquée n° " + numero
                        + " doit avoir un encadrant responsable, et un seul.");
            }
            PalanqueeSeance p = new PalanqueeSeance();
            p.setNumero(numero);
            for (DemandeEncadrant de : demandesEncadrants) {
                if (de.utilisateurId() == null || de.role() == null) {
                    throw new RegleMetierException("Choisissez l'encadrant et son rôle (palanquée n° " + numero + ").");
                }
                // Sans nom dans le refus : un identifiant pris au hasard ne doit révéler personne.
                Utilisateur u = Optional.ofNullable(encadrantsPresents.get(de.utilisateurId()))
                        .or(() -> Optional.ofNullable(encadrantsDejaLa.get(de.utilisateurId())))
                        .orElseThrow(() -> new RegleMetierException("Un encadrant choisi n'a pas répondu présent pour la soirée du "
                                + soiree + " : seuls les encadrants présents peuvent être placés dans une palanquée."));
                if (!encadrantsPlaces.add(u.getId())) {
                    throw new RegleMetierException(u.nomComplet() + " est placé dans deux palanquées : "
                            + "un encadrant n'est que dans une palanquée de la séance.");
                }
                if (encadrantsAilleurs.containsKey(u.getId())) {
                    throw new RegleMetierException(u.nomComplet() + " est déjà dans une palanquée du groupe « "
                            + encadrantsAilleurs.get(u.getId()) + " » pour cette séance.");
                }
                p.getEncadrants().add(new PalanqueeSeance.Encadrant(u, de.role()));
            }
            for (Long eleveId : d.eleveIds() == null ? List.<Long>of() : d.eleveIds()) {
                Eleve e = Optional.ofNullable(elevesPresents.get(eleveId)).map(Cursus::getEleve)
                        .or(() -> Optional.ofNullable(elevesDejaLa.get(eleveId)))
                        .orElseThrow(() -> new RegleMetierException("Un élève choisi n'est pas annoncé présent à cette séance : "
                                + "seuls les élèves présents peuvent être placés dans une palanquée."));
                if (!elevesPlaces.add(eleveId)) {
                    throw new RegleMetierException(e.nomComplet() + " est placé dans deux palanquées : "
                            + "un élève n'est que dans une palanquée de la séance.");
                }
                if (elevesAilleurs.containsKey(eleveId)) {
                    throw new RegleMetierException(e.nomComplet() + " est déjà dans une palanquée du groupe « "
                            + elevesAilleurs.get(eleveId) + " » pour cette séance.");
                }
                p.getEleves().add(e);
            }
            for (Long exerciceId : d.exercicesExclus() == null ? List.<Long>of() : d.exercicesExclus()) {
                if (!exercicesPossibles.contains(exerciceId)) {
                    throw new RegleMetierException("Un exercice décoché n'est plus au programme du groupe « "
                            + groupe.getNom() + " » : rechargez la page.");
                }
                p.getExercicesExclus().add(exerciceId);
            }
            nouvelles.add(p);
            numero++;
        }

        palanquees.deleteAll(existantes.stream().filter(p -> p.getGroupe().getId().equals(groupeId)).toList());
        palanquees.flush();
        nouvelles.forEach(p -> {
            p.setSeance(seance);
            p.setGroupe(groupe);
        });
        palanquees.saveAll(nouvelles);
        EnvoiPalanqueesSeance envoi = envois.findBySeanceIdAndGroupeId(seanceId, groupeId)
                .orElseGet(() -> new EnvoiPalanqueesSeance(seanceId, groupeId));
        envoi.modifiees();
        envois.save(envoi);
        palanquees.flush();
        return palanquees(seanceId, moi);
    }

    /**
     * Envoie à chaque encadrant des palanquées du groupe la sienne : son rôle,
     * les autres encadrants, ses élèves et les exercices retenus.
     */
    @Transactional
    public BilanEnvoi envoyer(Long seanceId, Long groupeId, UtilisateurPrincipal moi) {
        Seance seance = seanceAuBassin(seanceId);
        GroupeEntrainement groupe = groupeModifiable(seance, groupeId, moi);
        List<PalanqueeSeance> duGroupe = palanquees.deLaSeance(seanceId).stream()
                .filter(p -> p.getGroupe().getId().equals(groupeId))
                .toList();
        if (duGroupe.isEmpty()) {
            throw new RegleMetierException("Aucune palanquée à envoyer pour le groupe « " + groupe.getNom()
                    + " » : composez-les d'abord.");
        }
        Map<Long, Cursus> elevesPresents = elevesPresents(seance);
        Map<Long, Utilisateur> encadrantsPresents = encadrantsPresents(seance);
        List<ExerciceSeance> programme = exercices.deLaSeance(seanceId).stream()
                .filter(e -> e.getGroupe() == null || e.getGroupe().getId().equals(groupeId))
                .sorted(Comparator.comparing((ExerciceSeance e) -> e.getGroupe() != null)
                        .thenComparingInt(ExerciceSeance::getOrdre))
                .toList();

        List<String> envoyes = new ArrayList<>();
        List<String> sansEmail = new ArrayList<>();
        List<String> echecs = new ArrayList<>();
        List<String> nonPresents = new ArrayList<>();
        for (PalanqueeSeance p : duGroupe) {
            for (PalanqueeSeance.Encadrant destinataire : p.getEncadrants()) {
                Utilisateur u = destinataire.getUtilisateur();
                // Désisté, compte fermé ou accès terminé : il ne reçoit pas les noms des élèves.
                if (!encadrantsPresents.containsKey(u.getId())) {
                    nonPresents.add(u.nomComplet());
                    continue;
                }
                String adresse = u.getEmail() == null || u.getEmail().isBlank() ? null : u.getEmail().trim();
                if (adresse == null) {
                    sansEmail.add(u.nomComplet());
                    continue;
                }
                CourrielRendu rendu = gabarit.rendre(courriel(seance, groupe, p, destinataire, programme, elevesPresents));
                if (notification.envoyerCourriel(adresse, sujet(seance), rendu)) envoyes.add(u.nomComplet());
                else echecs.add(u.nomComplet());
            }
        }
        EnvoiPalanqueesSeance envoi = envois.findBySeanceIdAndGroupeId(seanceId, groupeId)
                .orElseGet(() -> new EnvoiPalanqueesSeance(seanceId, groupeId));
        envoi.envoyees(LocalDateTime.now(horloge.withZone(Calendrier.ZONE_CLUB)));
        envois.save(envoi);
        return new BilanEnvoi(envoyes, sansEmail, echecs, nonPresents);
    }

    private static String sujet(Seance seance) {
        return "Votre palanquée — " + jour(seance) + (seance.getLieu() == null ? "" : ", " + seance.getLieu());
    }

    /** « lundi 16/11/2026 » */
    private static String jour(Seance seance) {
        return seance.getDateSeance().getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.FRENCH) + " "
                + seance.getDateSeance().format(Calendrier.DATE_FR);
    }

    /**
     * L'e-mail d'un encadrant : seulement sa palanquée. Des élèves, le prénom,
     * le nom et le niveau préparé, rien d'autre (le club suit des mineurs).
     */
    private Courriel courriel(Seance seance, GroupeEntrainement groupe, PalanqueeSeance p,
                              PalanqueeSeance.Encadrant destinataire, List<ExerciceSeance> programme,
                              Map<Long, Cursus> elevesPresents) {
        Utilisateur moi = destinataire.getUtilisateur();
        List<Map.Entry<String, String>> infos = new ArrayList<>();
        infos.add(Map.entry("Votre rôle", destinataire.getRole().libelle()));
        infos.add(Map.entry("Groupe", groupe.getNom()));
        infos.add(Map.entry("Palanquée", "n° " + p.getNumero()));
        List<String> autres = p.getEncadrants().stream()
                .filter(e -> !e.getUtilisateur().getId().equals(moi.getId()))
                .map(e -> nom(e.getUtilisateur().getPrenom(), e.getUtilisateur().getNom())
                        + " (" + e.getRole().libelle().toLowerCase(Locale.FRENCH) + ")")
                .toList();
        if (!autres.isEmpty()) infos.add(Map.entry("Avec", String.join(", ", autres)));

        Courriel c = Courriel.titre("Votre palanquée")
                .sousTitre(groupe.getNom() + " — " + jour(seance))
                .bonjour(moi.getPrenom())
                .paragraphe("Voici votre palanquée pour la séance du " + jour(seance)
                        + (seance.getLieu() == null ? "" : " (" + seance.getLieu() + ")")
                        + " : votre rôle, vos élèves et les exercices prévus.")
                .encadre("Votre palanquée", infos)
                .section("Vos élèves (" + p.getEleves().size() + ")");
        if (p.getEleves().isEmpty()) {
            c.paragraphe("Aucun élève n'est encore placé dans cette palanquée.");
        } else {
            c.liste(p.getEleves().stream().map(e -> {
                Cursus cursus = elevesPresents.get(e.getId());
                List<String> details = cursus == null ? List.of("Plus annoncé présent à la séance")
                        : List.of("Prépare le " + cursus.getReferentiel().getNiveau().name());
                return new Courriel.Liste.Element(nom(e.getPrenom(), e.getNom()), details);
            }).toList());
        }
        List<ExerciceSeance> retenus = programme.stream()
                .filter(e -> !p.getExercicesExclus().contains(e.getId()))
                .toList();
        c.section("Exercices prévus (" + retenus.size() + ")");
        if (retenus.isEmpty()) {
            c.paragraphe("Aucun exercice n'est prévu : voyez le programme de la séance dans l'appli.");
        } else {
            c.liste(retenus.stream().map(e -> {
                List<String> details = new ArrayList<>();
                if (e.getConsignes() != null && !e.getConsignes().isBlank()) details.add(e.getConsignes());
                if (e.critereReussiteEffectif() != null && !e.critereReussiteEffectif().isBlank()) {
                    details.add("Réussite : " + e.critereReussiteEffectif());
                }
                String intitule = e.getIntitule() + (e.getDureeMinutes() == null ? "" : " — " + e.getDureeMinutes() + " min");
                return new Courriel.Liste.Element(intitule, details);
            }).toList());
        }
        return c.note("Réservé à l'encadrement de la séance : merci de ne pas transférer ce message.")
                .signature("Bonne séance");
    }

    /** « Léa MOREL » */
    private static String nom(String prenom, String nom) {
        return prenom + " " + (nom == null ? "" : nom.toUpperCase(Locale.FRENCH));
    }

    private static PalanqueeVue vue(PalanqueeSeance p, Set<Long> encadrantsPresents, Map<Long, Cursus> elevesPresents) {
        List<EncadrantVue> encadrants = p.getEncadrants().stream()
                .map(e -> {
                    Utilisateur u = e.getUtilisateur();
                    return new EncadrantVue(u.getId(), u.getPrenom(), u.getNom(), niveau(u), e.getRole(),
                            e.getRole().libelle(), encadrantsPresents.contains(u.getId()));
                })
                .toList();
        List<EleveVue> eleves = p.getEleves().stream()
                .map(e -> {
                    Cursus c = elevesPresents.get(e.getId());
                    return new EleveVue(e.getId(), e.getPrenom(), e.getNom(),
                            c == null ? null : c.getReferentiel().getNiveau().name(), c != null);
                })
                .toList();
        return new PalanqueeVue(p.getNumero(), encadrants, eleves, p.getExercicesExclus().stream().sorted().toList());
    }

    private static String niveau(Utilisateur u) {
        return u.getNiveauEncadrement() == null ? null : u.getNiveauEncadrement().name();
    }

    /** Les encadrants actifs qui ont répondu présents à la soirée de la séance, par id. */
    private Map<Long, Utilisateur> encadrantsPresents(Seance seance) {
        Map<Long, Utilisateur> presents = new LinkedHashMap<>();
        for (DisponibiliteEncadrant d : disponibilites.parSoiree(seance.getDateSeance(), DisponibiliteEncadrant.Reponse.PRESENT)) {
            Utilisateur u = d.getUtilisateur();
            if (u.estMoniteur() && u.estActifLe(seance.getDateSeance())) presents.put(u.getId(), u);
        }
        return presents;
    }

    /** Les élèves notés ou annoncés présents à la séance, par id d'élève, avec leur cursus. */
    private Map<Long, Cursus> elevesPresents(Seance seance) {
        Map<Long, Cursus> presents = new LinkedHashMap<>();
        for (Participation p : participations.findBySeanceId(seance.getId())) {
            if (p.getStatut() == Participation.Statut.PRESENT) presents.put(p.getCursus().getEleve().getId(), p.getCursus());
        }
        return presents;
    }

    /** Groupes de chaque encadrant ce soir-là : celui où le planning le met, sinon ses groupes attitrés. */
    private Map<Long, List<Long>> groupesDesEncadrants(Seance seance, List<GroupeEntrainement> groupesSaison) {
        Map<Long, List<Long>> parEncadrant = new HashMap<>();
        for (GroupeEntrainement g : groupesSaison) {
            g.getEncadrants().forEach(u -> parEncadrant.computeIfAbsent(u.getId(), k -> new ArrayList<>()).add(g.getId()));
        }
        changementsEncadrants.parSaison(seance.getSaison().getId()).stream()
                .filter(a -> a.getDateSoiree().equals(seance.getDateSeance()))
                .forEach(a -> parEncadrant.put(a.getUtilisateur().getId(), List.of(a.getGroupe().getId())));
        return parEncadrant;
    }

    private GroupeEntrainement groupeModifiable(Seance seance, Long groupeId, UtilisateurPrincipal moi) {
        if (groupeId == null) throw new RegleMetierException("Choisissez le groupe des palanquées.");
        GroupeEntrainement g = groupes.findById(groupeId)
                .orElseThrow(() -> new RessourceIntrouvableException("Groupe introuvable"));
        if (!g.getSaison().getId().equals(seance.getSaison().getId())) {
            throw new RegleMetierException("Le groupe « " + g.getNom() + " » n'appartient pas à la saison de cette séance.");
        }
        boolean misCeSoir = groupeDuSoir(seance, moi).filter(g.getId()::equals).isPresent();
        if (!estEncadrant(g, moi) && !misCeSoir && !estAdmin(moi)) {
            throw new RegleMetierException("Seuls les encadrants du groupe « " + g.getNom()
                    + " » et les administrateurs composent ses palanquées.");
        }
        return g;
    }

    /** Encadrant attitré du groupe ; un référent l'est toujours aussi (règle de GroupeEntrainementService). */
    private static boolean estEncadrant(GroupeEntrainement g, UtilisateurPrincipal moi) {
        return moi != null && g.getEncadrants().stream().anyMatch(u -> u.getId().equals(moi.id()));
    }

    /** Groupe où le planning du bassin met l'utilisateur ce soir-là, à la place de ses groupes attitrés. */
    private Optional<Long> groupeDuSoir(Seance seance, UtilisateurPrincipal moi) {
        if (moi == null) return Optional.empty();
        return changementsEncadrants.findByUtilisateurIdAndDateSoiree(moi.id(), seance.getDateSeance())
                .map(a -> a.getGroupe().getId());
    }

    private static boolean estAdmin(UtilisateurPrincipal moi) {
        return moi != null && moi.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    private Seance seanceAuBassin(Long id) {
        Seance seance = seances.findById(id).orElseThrow(() -> new RessourceIntrouvableException("Seance introuvable"));
        if (seance.getMilieu() != Milieu.ARTIFICIEL) {
            throw new RegleMetierException("Les palanquées de séance sont pour la piscine et la fosse : "
                    + "en milieu naturel, composez-les dans la fiche de sécurité.");
        }
        return seance;
    }
}
