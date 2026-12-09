package fr.club.plongee;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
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
 * Lieu où un exercice de la base se fait (au sec, piscine, fosse, milieu
 * naturel), profondeur qu'il demande et matériel à prévoir : saisis par un
 * administrateur, lus par les encadrants dans la liste et sur la fiche.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class LieuExerciceTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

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
            case "DELETE" -> delete(url);
            default -> get(url);
        };
        String reponse = mvc.perform(requete.header("Authorization", jeton).contentType(MediaType.APPLICATION_JSON)
                        .content(corps == null ? "" : corps))
                .andExpect(status().is(attendu)).andReturn().getResponse().getContentAsString();
        return reponse.isEmpty() ? null : json.readTree(reponse);
    }

    private long referentielN1(String jeton) throws Exception {
        for (JsonNode r : envoyer("GET", "/api/referentiels", jeton, null, 200)) {
            if ("N1".equals(r.get("niveau").asText()) && r.get("versionMft").asText().startsWith("PE20")) {
                return r.get("id").asLong();
            }
        }
        throw new AssertionError("Référentiel N1 PE20 absent");
    }

    @Test
    @DisplayName("Un administrateur donne le lieu, la profondeur et le matériel d'un exercice ; liste et fiche les rendent")
    void lieuProfondeurEtMateriel() throws Exception {
        String admin = jeton("presidente@club.fr");
        String moniteur = jeton("e1@club.fr");
        long ref = referentielN1(admin);
        JsonNode blocs = envoyer("GET", "/api/referentiels/" + ref, admin, null, 200).get("blocs");
        long bloc = blocs.get(0).get("id").asLong();
        long greage = blocs.get(0).get("criteres").get(0).get("id").asLong();
        String corps = """
                {"numero":"1.11","ordre":11,"phase":"PERFECTIONNEMENT","intitule":"Gréage en fosse","actif":true,
                 "critereIds":[%d],"lieu":%s,"profondeurMin":%s,"materiel":%s}""";

        JsonNode refus = envoyer("POST", "/api/referentiels/" + ref + "/blocs/" + bloc + "/exercices", admin,
                corps.formatted(greage, "\"FOSSE\"", "-1", "null"), 422);
        assertThat(refus.get("detail").asText()).contains("profondeur");
        envoyer("POST", "/api/referentiels/" + ref + "/blocs/" + bloc + "/exercices", admin,
                corps.formatted(greage, "\"FOSSE\"", "61", "null"), 422);
        refus = envoyer("POST", "/api/referentiels/" + ref + "/blocs/" + bloc + "/exercices", admin,
                corps.formatted(greage, "\"PLAGE\"", "null", "null"), 422);
        assertThat(refus.get("detail").asText()).contains("lieu");

        JsonNode cree = envoyer("POST", "/api/referentiels/" + ref + "/blocs/" + bloc + "/exercices", admin,
                corps.formatted(greage, "\"FOSSE\"", "6", "\"  Bout lesté, plots  \""), 201);
        long id = cree.get("id").asLong();
        try {
            assertThat(cree.get("lieu").asText()).isEqualTo("FOSSE");
            assertThat(cree.get("profondeurMin").asInt()).isEqualTo(6);
            assertThat(cree.get("materiel").asText()).isEqualTo("Bout lesté, plots");

            JsonNode fiche = envoyer("GET", "/api/exercices/" + id, moniteur, null, 200);
            assertThat(fiche.get("lieu").asText()).isEqualTo("FOSSE");
            assertThat(fiche.get("profondeurMin").asInt()).isEqualTo(6);
            assertThat(fiche.get("materiel").asText()).isEqualTo("Bout lesté, plots");

            // Absents (écran d'une version précédente) : inchangés.
            JsonNode modifie = envoyer("PUT", "/api/referentiels/" + ref + "/exercices/" + id, admin, """
                    {"numero":"1.11","ordre":11,"phase":"PERFECTIONNEMENT","intitule":"Gréage en fosse","actif":true,
                     "critereIds":[%d]}""".formatted(greage), 200);
            assertThat(modifie.get("lieu").asText()).isEqualTo("FOSSE");
            assertThat(modifie.get("profondeurMin").asInt()).isEqualTo(6);
            assertThat(modifie.get("materiel").asText()).isEqualTo("Bout lesté, plots");

            // Vides (profondeur 0) : retirés.
            modifie = envoyer("PUT", "/api/referentiels/" + ref + "/exercices/" + id, admin,
                    corps.formatted(greage, "\"\"", "0", "\"\""), 200);
            assertThat(modifie.get("lieu").isNull()).isTrue();
            assertThat(modifie.get("profondeurMin").isNull()).isTrue();
            assertThat(modifie.get("materiel").isNull()).isTrue();
        } finally {
            envoyer("DELETE", "/api/referentiels/" + ref + "/exercices/" + id, admin, null, 200);
        }
    }
}
