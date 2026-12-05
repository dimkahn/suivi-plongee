package fr.club.plongee;

import fr.club.plongee.commun.Calendrier;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * NT « non travaillé » sur une séance (choix du club, 2026-12-05) : annule la
 * note donnée sur cette séance, ou dit seulement que le thème n'y a pas été
 * travaillé. Le critère retrouve l'état qu'il avait sans cette séance.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class NonTravailleTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private String admin;
    private String moniteur;
    private long eleveId;
    private long seance1;
    private long seance2;
    private long cursusId;
    private long critereId;
    private long exercice16;

    private String jeton(String email) throws Exception {
        String reponse = mvc.perform(post("/api/auth/connexion").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"email":"%s","motDePasse":"plongee2026"}""".formatted(email)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(reponse).get("jetonAcces").asText();
    }

    private JsonNode envoyer(String methode, String url, String jeton, String corps, int attendu) throws Exception {
        var requete = switch (methode) {
            case "POST" -> post(url);
            case "PUT" -> put(url);
            default -> get(url);
        };
        String reponse = mvc.perform(requete.header("Authorization", jeton).contentType(MediaType.APPLICATION_JSON)
                        .content(corps == null ? "" : corps))
                .andExpect(status().is(attendu)).andReturn().getResponse().getContentAsString();
        return reponse.isEmpty() ? null : json.readTree(reponse);
    }

    private JsonNode premierBloc() throws Exception {
        return envoyer("GET", "/api/cursus/" + cursusId + "/grille", moniteur, null, 200).get("blocs").get(0);
    }

    private JsonNode critere() throws Exception {
        return premierBloc().get("criteres").get(0);
    }

    private void noter(long seance, String statut) throws Exception {
        envoyer("POST", "/api/cursus/" + cursusId + "/evaluations", moniteur, """
                {"critereId":%d,"seanceId":%d,"statut":"%s"}""".formatted(critereId, seance, statut), 201);
    }

    private long seance(int ordre, java.time.LocalDate date) throws Exception {
        long id = envoyer("POST", "/api/seances", admin, """
                {"dateSeance":"%s","ordre":%d,"milieu":"ARTIFICIEL","lieu":"Piscine NT"}"""
                .formatted(date, ordre), 201).get("id").asLong();
        envoyer("PUT", "/api/seances/" + id + "/presences", moniteur, """
                [{"cursusId":%d,"statut":"PRESENT","atelier":"BLOC"}]""".formatted(cursusId), 200);
        return id;
    }

    @BeforeEach
    void preparer() throws Exception {
        admin = jeton("presidente@club.fr");
        moniteur = jeton("e2@club.fr");
        long saison = 0;
        for (JsonNode s : envoyer("GET", "/api/saisons", admin, null, 200)) {
            if (s.get("ouverte").asBoolean()) saison = s.get("id").asLong();
        }
        eleveId = envoyer("POST", "/api/eleves", admin, """
                {"nom":"NonTravaille","prenom":"Noa","dateNaissance":"2000-01-01","autorisationLegale":true}""",
                201).get("id").asLong();
        cursusId = envoyer("POST", "/api/cursus", admin, """
                {"eleveId":%d,"saisonId":%d,"niveau":"N1"}""".formatted(eleveId, saison), 201).get("id").asLong();
        seance1 = seance(14, Calendrier.aujourdhui().minusDays(7));
        seance2 = seance(15, Calendrier.aujourdhui());
        JsonNode bloc = premierBloc();
        critereId = bloc.get("criteres").get(0).get("id").asLong();
        for (JsonNode e : bloc.get("exercices")) {
            if (e.get("numero").asText().equals("1.6")) exercice16 = e.get("id").asLong();
        }
    }

    @AfterEach
    void nettoyer() throws Exception {
        mvc.perform(post("/api/eleves/" + eleveId + "/archivage").header("Authorization", admin));
        mvc.perform(delete("/api/eleves/" + eleveId).header("Authorization", admin));
        mvc.perform(delete("/api/seances/" + seance1).header("Authorization", admin));
        mvc.perform(delete("/api/seances/" + seance2).header("Authorization", admin));
    }

    @Test
    @DisplayName("NT sur une séance annule la note de cette séance : le critère revient à son état d'avant")
    void annuleLaNoteDeLaSeance() throws Exception {
        noter(seance1, "EN_COURS");
        noter(seance2, "NON_ACQUIS");

        noter(seance2, "NON_ABORDE");

        JsonNode critere = critere();
        assertThat(critere.get("statut").asText()).isEqualTo("EN_COURS");
        assertThat(critere.get("nonTravaille").asBoolean()).isTrue();
        // L'historique garde tout, et montre le NT tel qu'il a été saisi.
        JsonNode historique = envoyer("GET", "/api/cursus/" + cursusId + "/criteres/" + critereId + "/historique",
                moniteur, null, 200);
        assertThat(historique).hasSize(3);
        assertThat(historique.get(2).get("statut").asText()).isEqualTo("NON_ABORDE");
    }

    @Test
    @DisplayName("NT sur une séance sans note dit seulement que le thème n'y a pas été travaillé : rien ne change")
    void seanceSansNote() throws Exception {
        noter(seance1, "EN_COURS");

        noter(seance2, "NON_ABORDE");

        assertThat(critere().get("statut").asText()).isEqualTo("EN_COURS");
    }

    @Test
    @DisplayName("NT annule aussi la note d'un exercice prise sur la séance")
    void annuleLaNoteDeLExercice() throws Exception {
        envoyer("POST", "/api/cursus/" + cursusId + "/evaluations", moniteur, """
                {"critereId":%d,"seanceId":%d,"statut":"ACQUIS","exerciceId":%d}"""
                .formatted(critereId, seance2, exercice16), 201);
        assertThat(critere().get("etatsExercices")).hasSize(1);

        noter(seance2, "NON_ABORDE");

        JsonNode critere = critere();
        assertThat(critere.get("statut").asText()).isEqualTo("NON_ABORDE");
        assertThat(critere.get("etatsExercices")).isEmpty();
    }

    private long exercice(String numero) throws Exception {
        for (JsonNode e : premierBloc().get("exercices")) {
            if (e.get("numero").asText().equals(numero)) return e.get("id").asLong();
        }
        throw new AssertionError("Pas d'exercice " + numero);
    }

    private JsonNode noterExercice(long seance, String statut, long exercice) throws Exception {
        return envoyer("POST", "/api/cursus/" + cursusId + "/evaluations", moniteur, """
                {"critereId":%d,"seanceId":%d,"statut":"%s","exerciceId":%d}"""
                .formatted(critereId, seance, statut, exercice), 201);
    }

    @Test
    @DisplayName("NT sur un exercice annule sa note de la séance, pas celle d'un autre exercice ; le critère est recalculé")
    void ntSurUnExercice() throws Exception {
        long maitrise = exercice("1.7");
        long initiation = exercice("1.1");
        noterExercice(seance2, "ACQUIS", maitrise);              // critère acquis
        noterExercice(seance2, "ACQUIS", initiation);            // reste acquis (jamais de recul)

        noterExercice(seance2, "NON_ABORDE", maitrise);          // la maîtrise était une erreur

        JsonNode critere = critere();
        // Sans la maîtrise, il ne reste que l'initiation : le critère est en cours.
        assertThat(critere.get("statut").asText()).isEqualTo("EN_COURS");
        assertThat(critere.get("etatsExercices")).extracting(x -> x.get("exerciceId").asLong())
                .containsExactly(initiation);
        // Vue globale : la note annulée disparaît, le NT de l'exercice reste visible.
        JsonNode historique = envoyer("GET", "/api/cursus/" + cursusId + "/matrice", moniteur, null, 200)
                .get("lignes").get(0).get("historique");
        assertThat(historique).hasSize(2);
        assertThat(historique.get(1).get("statutExercice").asText()).isEqualTo("NON_ABORDE");
        assertThat(historique.get(1).get("statut").asText()).isEqualTo("EN_COURS");
        // Synthèse de la séance : reste la note de l'initiation.
        JsonNode note = envoyer("GET", "/api/seances/" + seance2 + "/synthese?niveau=N1", moniteur, null, 200)
                .get("criteres").get(0).get("notes").get(0);
        assertThat(note.get("exercice").get("numero").asText()).isEqualTo("1.1");
        assertThat(note.get("statutAffiche").asText()).isEqualTo("ACQUIS");
    }

    @Test
    @DisplayName("NT sur un exercice : il reprend sa note d'une séance précédente")
    void exerciceReprendSaNoteDAvant() throws Exception {
        noterExercice(seance1, "EN_COURS", exercice16);
        noterExercice(seance2, "ACQUIS", exercice16);

        noterExercice(seance2, "NON_ABORDE", exercice16);

        JsonNode etats = critere().get("etatsExercices");
        assertThat(etats).hasSize(1);
        assertThat(etats.get(0).get("statut").asText()).isEqualTo("EN_COURS");
    }

    @Test
    @DisplayName("Un exercice de maîtrise obligatoire annulé par NT redevient attendu")
    void annuleUneMaitrise() throws Exception {
        String numero = null;
        long maitrise = 0;
        for (JsonNode e : premierBloc().get("exercices")) {
            boolean duCritere = false;
            for (JsonNode id : e.get("critereIds")) duCritere |= id.asLong() == critereId;
            if (duCritere && e.get("obligatoire").asBoolean()) {
                maitrise = e.get("id").asLong();
                numero = e.get("numero").asText();
            }
        }
        assertThat(numero).as("un exercice de maîtrise obligatoire du premier critère N1").isNotNull();
        // Critère acquis avant la séance, sur un exercice de maîtrise hors liste.
        envoyer("POST", "/api/cursus/" + cursusId + "/evaluations", moniteur, """
                {"critereId":%d,"seanceId":%d,"statut":"ACQUIS","exerciceLibre":"Parcours en fosse","phaseLibre":"MAITRISE"}"""
                .formatted(critereId, seance1), 201);
        envoyer("POST", "/api/cursus/" + cursusId + "/evaluations", moniteur, """
                {"critereId":%d,"seanceId":%d,"statut":"ACQUIS","exerciceId":%d}"""
                .formatted(critereId, seance2, maitrise), 201);
        assertThat(critere().get("maitriseAttendue").toString()).doesNotContain(numero);

        noter(seance2, "NON_ABORDE");

        JsonNode critere = critere();
        assertThat(critere.get("statut").asText()).isEqualTo("ACQUIS");
        assertThat(critere.get("maitriseAttendue").toString()).contains(numero);
    }

    @Test
    @DisplayName("Dans la vue globale, la séance annulée par NT n'a plus de note : reste celle de la séance d'avant")
    void vueGlobale() throws Exception {
        noter(seance1, "EN_COURS");
        noter(seance2, "NON_ACQUIS");
        noter(seance2, "NON_ABORDE");

        JsonNode historique = envoyer("GET", "/api/cursus/" + cursusId + "/matrice", moniteur, null, 200)
                .get("lignes").get(0).get("historique");
        assertThat(historique).hasSize(1);
        assertThat(historique.get(0).get("seanceId").asLong()).isEqualTo(seance1);
        assertThat(historique.get(0).get("statut").asText()).isEqualTo("EN_COURS");
    }

    @Test
    @DisplayName("La synthèse de la séance montre NT pour un critère annulé, même si l'élève était en cours avant")
    void syntheseMontreNT() throws Exception {
        noter(seance1, "EN_COURS");
        noter(seance2, "NON_ACQUIS");
        noter(seance2, "NON_ABORDE");

        JsonNode ligne = envoyer("GET", "/api/seances/" + seance2 + "/synthese?niveau=N1", moniteur, null, 200)
                .get("criteres").get(0);
        assertThat(ligne.get("nonAborde").asInt()).isEqualTo(1);
        assertThat(ligne.get("enCours").asInt()).isZero();
        assertThat(ligne.get("notes").get(0).get("statutAffiche").asText()).isEqualTo("NON_ABORDE");
    }
}
