package fr.club.plongee;

import fr.club.plongee.commun.Calendrier;
import fr.club.plongee.notification.relance.FausseMessagerie;
import fr.club.plongee.notification.relance.FausseMessagerie.Boite;
import fr.club.plongee.notification.relance.FausseMessagerie.Message;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Palanquées d'une séance au bassin : les encadrants d'un groupe
 * d'entraînement répartissent les présents (encadrants qui ont répondu
 * présents, élèves annoncés présents), donnent à chaque moniteur son rôle,
 * choisissent les exercices du programme, puis envoient à chaque encadrant
 * sa palanquée par e-mail.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Import(FausseMessagerie.class)
class PalanqueesSeanceTest {

    /** Une date à ce test, loin de celles des autres, dans la saison ouverte. */
    private static final LocalDate JOUR = Calendrier.aujourdhui().minusDays(23);

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired Boite messagerie;

    private String admin;
    private long saisonId;
    private long seanceId;
    private long groupeId;
    private long autreGroupeId;
    private long idE1;
    private long idE2;
    private long idE3;
    private long idE4;
    private long presentId;
    private long absentId;
    private long cursusPresentId;
    private long exercice1;
    private long exercice2;

    private String jeton(String email) throws Exception {
        String reponse = mvc.perform(post("/api/auth/connexion").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"email":"%s","motDePasse":"plongee2026"}""".formatted(email)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(reponse).get("jetonAcces").asText();
    }

    private JsonNode envoyer(String methode, String url, String jeton, Object corps, int attendu) throws Exception {
        var requete = switch (methode) {
            case "POST" -> post(url);
            case "PUT" -> put(url);
            case "DELETE" -> delete(url);
            default -> get(url);
        };
        String contenu = corps == null ? "" : corps instanceof String s ? s : json.writeValueAsString(corps);
        String reponse = mvc.perform(requete.header("Authorization", jeton).contentType(MediaType.APPLICATION_JSON)
                        .content(contenu))
                .andExpect(status().is(attendu)).andReturn().getResponse().getContentAsString();
        return reponse.isEmpty() ? null : json.readTree(reponse);
    }

    /** Crée l'élève, l'inscrit en N1 sur la saison et le range dans le groupe ; renvoie son cursus. */
    private long[] eleve(String nom, String prenom) throws Exception {
        long id = envoyer("POST", "/api/eleves", admin, """
                {"nom":"%s","prenom":"%s","dateNaissance":"2000-01-01","autorisationLegale":true}"""
                .formatted(nom, prenom), 201).get("id").asLong();
        long cursusId = envoyer("POST", "/api/cursus", admin, """
                {"eleveId":%d,"saisonId":%d,"niveau":"N1"}""".formatted(id, saisonId), 201)
                .get("id").asLong();
        envoyer("PUT", "/api/groupes-entrainement/saison/" + saisonId + "/eleves/" + id, admin,
                "{\"groupeId\":" + groupeId + "}", 200);
        return new long[] {id, cursusId};
    }

    private void disponibilite(long utilisateurId, String reponse) throws Exception {
        envoyer("PUT", "/api/planning/saison/" + saisonId + "/soirees/" + JOUR + "/disponibilites/" + utilisateurId,
                admin, "{\"reponse\":" + (reponse == null ? "null" : "\"" + reponse + "\"") + "}", 200);
    }

    @BeforeEach
    void preparer() throws Exception {
        messagerie.vider();
        admin = jeton("presidente@club.fr");
        for (JsonNode s : envoyer("GET", "/api/saisons", admin, null, 200)) {
            if (s.get("ouverte").asBoolean()) saisonId = s.get("id").asLong();
        }
        for (JsonNode m : envoyer("GET", "/api/admin/moniteurs", admin, null, 200)) {
            switch (m.get("email").asText()) {
                case "e1@club.fr" -> idE1 = m.get("id").asLong();
                case "e2@club.fr" -> idE2 = m.get("id").asLong();
                case "e3@club.fr" -> idE3 = m.get("id").asLong();
                case "presidente@club.fr" -> idE4 = m.get("id").asLong();
                default -> { }
            }
        }
        seanceId = envoyer("POST", "/api/seances", admin, """
                {"dateSeance":"%s","ordre":7,"milieu":"ARTIFICIEL","lieu":"Piscine palanquées"}"""
                .formatted(JOUR), 201).get("id").asLong();
        groupeId = envoyer("POST", "/api/groupes-entrainement", admin, """
                {"saisonId":%d,"nom":"Groupe palanquées","niveauPrepare":"N1","encadrantIds":[%d]}"""
                .formatted(saisonId, idE1), 201).get("id").asLong();
        autreGroupeId = envoyer("POST", "/api/groupes-entrainement", admin, """
                {"saisonId":%d,"nom":"Autre groupe palanquées","encadrantIds":[%d]}"""
                .formatted(saisonId, idE2), 201).get("id").asLong();
        long[] present = eleve("Palanquee", "Présente");
        long[] absent = eleve("Palanquee", "Absent");
        presentId = present[0];
        absentId = absent[0];
        cursusPresentId = present[1];
        String e1 = jeton("e1@club.fr");
        envoyer("PUT", "/api/seances/" + seanceId + "/presences", e1, """
                [{"cursusId":%d,"statut":"PRESENT","atelier":"BLOC"}]""".formatted(cursusPresentId), 200);
        disponibilite(idE1, "PRESENT");
        disponibilite(idE3, "PRESENT");
        disponibilite(idE2, "ABSENT");
        disponibilite(idE4, null);

        Map<String, Object> palmes = new HashMap<>();
        palmes.put("intitule", "Palmage ventral 200 m");
        palmes.put("dureeMinutes", 10);
        palmes.put("consignes", "Bras le long du corps");
        Map<String, Object> masque = new HashMap<>();
        masque.put("intitule", "Vidage de masque");
        JsonNode programme = envoyer("PUT", "/api/seances/" + seanceId + "/programme?groupeId=" + groupeId, e1,
                List.of(palmes, masque), 200);
        exercice1 = programme.get("exercices").get(0).get("id").asLong();
        exercice2 = programme.get("exercices").get(1).get("id").asLong();
    }

    @AfterEach
    void nettoyer() throws Exception {
        for (long id : List.of(presentId, absentId)) {
            mvc.perform(post("/api/eleves/" + id + "/archivage").header("Authorization", admin));
            mvc.perform(delete("/api/eleves/" + id).header("Authorization", admin));
        }
        for (long id : List.of(idE1, idE2, idE3, idE4)) disponibilite(id, null);
        mvc.perform(delete("/api/groupes-entrainement/" + groupeId).header("Authorization", admin));
        mvc.perform(delete("/api/groupes-entrainement/" + autreGroupeId).header("Authorization", admin));
        mvc.perform(delete("/api/seances/" + seanceId).header("Authorization", admin));
    }

    private String url() {
        return "/api/seances/" + seanceId + "/palanquees";
    }

    private static Map<String, Object> encadrant(long id, String role) {
        return Map.of("utilisateurId", id, "role", role);
    }

    private static Map<String, Object> palanquee(List<Map<String, Object>> encadrants, List<Long> eleves,
                                                 List<Long> exercicesExclus) {
        return Map.of("encadrants", encadrants, "eleveIds", eleves, "exercicesExclus", exercicesExclus);
    }

    private JsonNode groupe(JsonNode vue, long id) {
        for (JsonNode g : vue.get("groupes")) if (g.get("id").asLong() == id) return g;
        throw new AssertionError("Groupe " + id + " absent de la vue");
    }

    @Test
    @DisplayName("Un encadrant compose une palanquée de son groupe avec les présents et l'envoie à ses encadrants")
    void composerEtEnvoyer() throws Exception {
        String e1 = jeton("e1@club.fr");

        // Seuls les présents sont proposés : e1 et e3 (présents), pas e2 (absent) ni la présidente E4 (sans réponse).
        JsonNode vue = envoyer("GET", url(), e1, null, 200);
        assertThat(vue.get("encadrantsPresents")).extracting(e -> e.get("utilisateurId").asLong())
                .contains(idE1, idE3).doesNotContain(idE2, idE4);
        assertThat(vue.get("elevesPresents")).extracting(e -> e.get("eleveId").asLong())
                .contains(presentId).doesNotContain(absentId);
        JsonNode monGroupe = groupe(vue, groupeId);
        assertThat(monGroupe.get("modifiable").asBoolean()).isTrue();
        assertThat(monGroupe.get("palanquees")).isEmpty();
        assertThat(groupe(vue, autreGroupeId).get("modifiable").asBoolean()).isFalse();

        vue = envoyer("PUT", url() + "?groupeId=" + groupeId, e1, List.of(palanquee(
                List.of(encadrant(idE1, "RESPONSABLE"), encadrant(idE3, "STAGIAIRE")),
                List.of(presentId), List.of(exercice2))), 200);
        JsonNode p = groupe(vue, groupeId).get("palanquees").get(0);
        assertThat(p.get("numero").asInt()).isEqualTo(1);
        assertThat(p.get("encadrants")).extracting(e -> e.get("role").asText())
                .containsExactly("RESPONSABLE", "STAGIAIRE");
        assertThat(p.get("eleves").get(0).get("eleveId").asLong()).isEqualTo(presentId);
        assertThat(p.get("eleves").get(0).get("present").asBoolean()).isTrue();
        assertThat(p.get("exercicesExclus")).extracting(JsonNode::asLong).containsExactly(exercice2);
        assertThat(groupe(vue, groupeId).get("envoyeesLe").isNull()).isTrue();

        // Envoi : chaque encadrant reçoit sa palanquée, ses élèves et les seuls exercices retenus.
        JsonNode bilan = envoyer("POST", url() + "/envoi?groupeId=" + groupeId, e1, null, 200);
        assertThat(bilan.get("envoyes")).hasSize(2);
        List<Message> pourE3 = messagerie.vers("e3@club.fr");
        assertThat(pourE3).hasSize(1);
        Message m = pourE3.get(0);
        assertThat(m.sujet()).contains("Votre palanquée");
        assertThat(m.corps()).contains("Moniteur stagiaire", "Présente PALANQUEE", "Palmage ventral 200 m",
                "Bras le long du corps").doesNotContain("Vidage de masque", "Absent");
        assertThat(messagerie.vers("e1@club.fr")).hasSize(1);
        assertThat(messagerie.vers("e1@club.fr").get(0).corps()).contains("Encadrant responsable");

        vue = envoyer("GET", url(), e1, null, 200);
        assertThat(groupe(vue, groupeId).get("envoyeesLe").isNull()).isFalse();
        assertThat(groupe(vue, groupeId).get("modifieesDepuisEnvoi").asBoolean()).isFalse();

        // Modifier après l'envoi se voit.
        vue = envoyer("PUT", url() + "?groupeId=" + groupeId, e1, List.of(palanquee(
                List.of(encadrant(idE1, "RESPONSABLE")), List.of(presentId), List.of())), 200);
        assertThat(groupe(vue, groupeId).get("modifieesDepuisEnvoi").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("Seuls les présents se placent, une fois chacun, avec un seul encadrant responsable")
    void seulsLesPresents() throws Exception {
        String e1 = jeton("e1@club.fr");
        String put = url() + "?groupeId=" + groupeId;

        JsonNode refus = envoyer("PUT", put, e1, List.of(palanquee(
                List.of(encadrant(idE1, "RESPONSABLE")), List.of(absentId), List.of())), 422);
        // Le refus ne nomme pas la personne : un identifiant au hasard ne doit pas révéler un nom.
        assertThat(refus.get("detail").asText()).isEqualTo("Un élève choisi n'est pas annoncé présent à cette séance : "
                + "seuls les élèves présents peuvent être placés dans une palanquée.");

        refus = envoyer("PUT", put, e1, List.of(palanquee(
                List.of(encadrant(idE2, "RESPONSABLE")), List.of(presentId), List.of())), 422);
        assertThat(refus.get("detail").asText()).isEqualTo("Un encadrant choisi n'a pas répondu présent pour la soirée du "
                + JOUR.format(Calendrier.DATE_FR)
                + " : seuls les encadrants présents peuvent être placés dans une palanquée.");

        refus = envoyer("PUT", put, e1, List.of(palanquee(
                List.of(encadrant(idE1, "SECOND"), encadrant(idE3, "STAGIAIRE")), List.of(), List.of())), 422);
        assertThat(refus.get("detail").asText())
                .isEqualTo("La palanquée n° 1 doit avoir un encadrant responsable, et un seul.");

        refus = envoyer("PUT", put, e1, List.of(
                palanquee(List.of(encadrant(idE1, "RESPONSABLE")), List.of(presentId), List.of()),
                palanquee(List.of(encadrant(idE3, "RESPONSABLE")), List.of(presentId), List.of())), 422);
        assertThat(refus.get("detail").asText()).isEqualTo("Présente Palanquee est placé dans deux palanquées : "
                + "un élève n'est que dans une palanquée de la séance.");

        // e3 est déjà placé par le groupe de e1 : l'autre groupe ne peut pas le reprendre.
        envoyer("PUT", put, e1, List.of(palanquee(
                List.of(encadrant(idE1, "RESPONSABLE"), encadrant(idE3, "SECOND")), List.of(), List.of())), 200);
        refus = envoyer("PUT", url() + "?groupeId=" + autreGroupeId, admin, List.of(palanquee(
                List.of(encadrant(idE3, "RESPONSABLE")), List.of(), List.of())), 422);
        assertThat(refus.get("detail").asText())
                .isEqualTo("Gwendoline Marchand est déjà dans une palanquée du groupe « Groupe palanquées » pour cette séance.");

        // Un refus n'a rien changé.
        JsonNode p = groupe(envoyer("GET", url(), e1, null, 200), groupeId).get("palanquees");
        assertThat(p).hasSize(1);
        assertThat(p.get(0).get("encadrants")).hasSize(2);
    }

    @Test
    @DisplayName("Les palanquées d'un groupe sont composées par ses encadrants ; un élève n'y a pas accès")
    void droits() throws Exception {
        JsonNode refus = envoyer("PUT", url() + "?groupeId=" + autreGroupeId, jeton("e1@club.fr"), List.of(), 422);
        assertThat(refus.get("detail").asText()).isEqualTo("Seuls les encadrants du groupe « Autre groupe palanquées » "
                + "et les administrateurs composent ses palanquées.");
        refus = envoyer("POST", url() + "/envoi?groupeId=" + autreGroupeId, jeton("e1@club.fr"), null, 422);
        assertThat(refus.get("detail").asText()).startsWith("Seuls les encadrants du groupe");
        envoyer("GET", url(), jeton("eleve@club.fr"), null, 403);

        refus = envoyer("POST", url() + "/envoi?groupeId=" + groupeId, jeton("e1@club.fr"), null, 422);
        assertThat(refus.get("detail").asText())
                .isEqualTo("Aucune palanquée à envoyer pour le groupe « Groupe palanquées » : composez-les d'abord.");
    }

    @Test
    @DisplayName("Un élève qui se désiste reste dans sa palanquée, signalé, sans bloquer l'enregistrement")
    void desistement() throws Exception {
        String e1 = jeton("e1@club.fr");
        String put = url() + "?groupeId=" + groupeId;
        List<Map<String, Object>> composition = List.of(palanquee(
                List.of(encadrant(idE1, "RESPONSABLE")), List.of(presentId), List.of()));
        envoyer("PUT", put, e1, composition, 200);

        envoyer("PUT", "/api/seances/" + seanceId + "/presences", e1, """
                [{"cursusId":%d,"statut":"ABSENT"}]""".formatted(cursusPresentId), 200);
        disponibilite(idE1, "ABSENT");

        JsonNode p = groupe(envoyer("GET", url(), e1, null, 200), groupeId).get("palanquees").get(0);
        assertThat(p.get("eleves").get(0).get("present").asBoolean()).isFalse();
        assertThat(p.get("encadrants").get(0).get("present").asBoolean()).isFalse();
        envoyer("PUT", put, e1, composition, 200);

        // Un encadrant qui n'est plus présent ne reçoit pas les noms des élèves.
        JsonNode bilan = envoyer("POST", url() + "/envoi?groupeId=" + groupeId, e1, null, 200);
        assertThat(bilan.get("envoyes")).isEmpty();
        assertThat(bilan.get("nonPresents")).extracting(JsonNode::asText).containsExactly("Tiago Nogueira");
        assertThat(messagerie.vers("e1@club.fr")).isEmpty();
    }
}
