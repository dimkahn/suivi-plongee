package fr.club.plongee;

import fr.club.plongee.commun.Calendrier;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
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
 * Quatre états, comme le classeur du club (2026-11-23) : NT non travaillé
 * (rien d'enregistré), NA non acquis (« ça ne va pas du tout »), ECA en cours
 * d'acquisition, A acquis.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class NonAcquisTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private String admin;
    private String moniteur;
    private long eleveId;
    private long seanceId;
    private long cursusId;
    private long critereId;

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

    private void noter(String statut) throws Exception {
        envoyer("POST", "/api/cursus/" + cursusId + "/evaluations", moniteur, """
                {"critereId":%d,"seanceId":%d,"statut":"%s","commentaire":"Panique au vidage"}"""
                .formatted(critereId, seanceId, statut), 201);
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
                {"nom":"NonAcquis","prenom":"Lou","dateNaissance":"2000-01-01","autorisationLegale":true}""",
                201).get("id").asLong();
        seanceId = envoyer("POST", "/api/seances", admin, """
                {"dateSeance":"%s","ordre":13,"milieu":"ARTIFICIEL","lieu":"Piscine non acquis"}"""
                .formatted(Calendrier.aujourdhui()), 201).get("id").asLong();
        cursusId = envoyer("POST", "/api/cursus", admin, """
                {"eleveId":%d,"saisonId":%d,"niveau":"N1"}""".formatted(eleveId, saison), 201).get("id").asLong();
        envoyer("PUT", "/api/seances/" + seanceId + "/presences", moniteur, """
                [{"cursusId":%d,"statut":"PRESENT","atelier":"BLOC"}]""".formatted(cursusId), 200);
        critereId = premierBloc().get("criteres").get(0).get("id").asLong();
    }

    @AfterEach
    void nettoyer() throws Exception {
        mvc.perform(post("/api/eleves/" + eleveId + "/archivage").header("Authorization", admin));
        mvc.perform(delete("/api/eleves/" + eleveId).header("Authorization", admin));
        mvc.perform(delete("/api/seances/" + seanceId).header("Authorization", admin));
    }

    @Test
    @DisplayName("Un critère noté « non acquis » est enregistré, et sa compétence est en cours d'acquisition")
    void critereNonAcquis() throws Exception {
        noter("NON_ACQUIS");

        JsonNode bloc = premierBloc();
        assertThat(bloc.get("criteres").get(0).get("statut").asText()).isEqualTo("NON_ACQUIS");
        assertThat(bloc.get("etat").asText()).isEqualTo("ECA");
    }

    @Test
    @DisplayName("La synthèse des notes d'une séance compte les élèves « non acquis » à part")
    void syntheseCompteLesNonAcquis() throws Exception {
        noter("NON_ACQUIS");

        JsonNode ligne = envoyer("GET", "/api/seances/" + seanceId + "/synthese?niveau=N1", moniteur, null, 200)
                .get("criteres").get(0);
        assertThat(ligne.get("nonAcquis").asInt()).isEqualTo(1);
        assertThat(ligne.get("enCours").asInt()).isZero();
        assertThat(ligne.get("nonAborde").asInt()).isZero();
    }

    @Test
    @DisplayName("La notation groupée laisse « non acquis » un critère noté non acquis, et ajoute son commentaire")
    void notationGroupeeGardeLeNonAcquis() throws Exception {
        noter("NON_ACQUIS");

        envoyer("POST", "/api/seances/" + seanceId + "/notation-groupee", moniteur, """
                {"cursusIds":[%d],"criteres":[{"critereId":%d,"commentaire":"Travaillé en groupe"}]}"""
                .formatted(cursusId, critereId), 200);

        JsonNode critere = premierBloc().get("criteres").get(0);
        assertThat(critere.get("statut").asText()).isEqualTo("NON_ACQUIS");
        assertThat(critere.get("commentaire").asText()).isEqualTo("Travaillé en groupe");
    }

    @Test
    @DisplayName("La fiche PDF de l'élève écrit « Non acquis » pour un critère noté non acquis")
    void fichePdf() throws Exception {
        noter("NON_ACQUIS");

        byte[] pdf = mvc.perform(get("/api/cursus/" + cursusId + "/fiche.pdf").header("Authorization", moniteur))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertThat(new PDFTextStripper().getText(document)).contains("Non acquis");
        }
    }
}
