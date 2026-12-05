package fr.club.plongee;

import fr.club.plongee.commun.Calendrier;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base d'exercices par compétence : contenu initial du N1 PE20, exercice noté
 * avec chaque évaluation (seule la maîtrise fait passer à acquis), programme
 * de séance tiré de la base, et modification par un administrateur.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class BaseExercicesTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired fr.club.plongee.evaluation.repository.EvaluationRepository evaluations;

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

    private long referentielN1(String jeton) throws Exception {
        for (JsonNode r : envoyer("GET", "/api/referentiels", jeton, null, 200)) {
            if ("N1".equals(r.get("niveau").asText()) && r.get("versionMft").asText().startsWith("PE20")) {
                return r.get("id").asLong();
            }
        }
        throw new AssertionError("Référentiel N1 PE20 absent");
    }

    private long saisonOuverte(String admin) throws Exception {
        for (JsonNode s : envoyer("GET", "/api/saisons", admin, null, 200)) {
            if (s.get("ouverte").asBoolean()) return s.get("id").asLong();
        }
        throw new AssertionError("Aucune saison ouverte");
    }

    @Test
    @DisplayName("La base du N1 PE20 compte 90 exercices, 9 par compétence, dont 3 de maîtrise")
    void contenuInitial() throws Exception {
        String moniteur = jeton("e1@club.fr");
        long ref = referentielN1(moniteur);
        JsonNode exercices = envoyer("GET", "/api/referentiels/" + ref + "/exercices", moniteur, null, 200);
        assertThat(exercices).hasSize(90);

        Map<Long, Integer> maitriseParBloc = new HashMap<>();
        for (JsonNode e : exercices) {
            if ("MAITRISE".equals(e.get("phase").asText())) maitriseParBloc.merge(e.get("blocId").asLong(), 1, Integer::sum);
        }
        assertThat(maitriseParBloc).hasSize(10).allSatisfy((bloc, n) -> assertThat(n).isEqualTo(3));
        // Chaque exercice travaille au moins un critère de sa compétence (V54).
        for (JsonNode e : exercices) {
            assertThat(e.get("critereIds")).as("critères de l'exercice " + e.get("numero").asText()).isNotEmpty();
        }

        // Le document numérote « 9 » Retourner en surface : rattaché au bon bloc du MFT.
        JsonNode detail = envoyer("GET", "/api/referentiels/" + ref, moniteur, null, 200);
        long blocSurface = -1;
        for (JsonNode b : detail.get("blocs")) {
            if (b.get("intitule").asText().equals("Retourner en surface")) blocSurface = b.get("id").asLong();
        }
        for (JsonNode e : exercices) {
            if (e.get("numero").asText().equals("9.7")) {
                assertThat(e.get("blocId").asLong()).isEqualTo(blocSurface);
                assertThat(e.get("intitule").asText()).isEqualTo("REC depuis 6 m");
            }
        }
    }

    @Test
    @DisplayName("La base du N2 PA20 | PE40 compte 99 exercices ; chaque critère a un exercice de maîtrise")
    void contenuN2() throws Exception {
        List<String> avecSchema = verifierBase("N2", "PA20", 11);
        // Schémas dessinés pour 31 exercices (V60), puis pour les 68 autres (V68).
        assertThat(avecSchema).hasSize(99).contains("1.1", "2.9", "7.7", "10.9", "11.7");
    }

    @Test
    @DisplayName("Parcours du N2 : conseils partout, maîtrises en milieu naturel en fin de saison")
    void parcoursN2() throws Exception {
        verifierParcours("N2", "PA20", 99);
    }

    @Test
    @DisplayName("La base du N3 PA40 | PE60 compte 63 exercices ; chaque critère a un exercice de maîtrise")
    void contenuN3() throws Exception {
        List<String> avecSchema = verifierBase("N3", "PA40", 7);
        // Schémas dessinés pour 20 exercices (V62), puis pour les 43 autres (V70).
        assertThat(avecSchema).hasSize(63).contains("3.7", "4.8", "5.1", "6.9", "7.9");
    }

    @Test
    @DisplayName("Parcours du N3 : conseils partout, maîtrises en milieu naturel en fin de saison")
    void parcoursN3() throws Exception {
        verifierParcours("N3", "PA40", 63);
    }

    /**
     * 9 exercices par compétence dont 3 de maîtrise, chacun relié à au moins
     * un critère, et chaque critère non transverse a un exercice de maîtrise.
     * Rend les numéros des exercices qui ont un schéma.
     */
    private List<String> verifierBase(String niveau, String version, int competences) throws Exception {
        String moniteur = jeton("e3@club.fr");
        long ref = -1;
        for (JsonNode r : envoyer("GET", "/api/referentiels", moniteur, null, 200)) {
            if (niveau.equals(r.get("niveau").asText()) && r.get("versionMft").asText().startsWith(version)) {
                ref = r.get("id").asLong();
            }
        }
        JsonNode exercices = envoyer("GET", "/api/referentiels/" + ref + "/exercices", moniteur, null, 200);
        assertThat(exercices).hasSize(9 * competences);

        Map<Long, List<String>> maitriseParCritere = new HashMap<>();
        Map<Long, Integer> maitriseParBloc = new HashMap<>();
        for (JsonNode e : exercices) {
            assertThat(e.get("critereIds")).as("critères de l'exercice " + e.get("numero").asText()).isNotEmpty();
            if (!"MAITRISE".equals(e.get("phase").asText())) continue;
            maitriseParBloc.merge(e.get("blocId").asLong(), 1, Integer::sum);
            for (JsonNode c : e.get("critereIds")) {
                maitriseParCritere.computeIfAbsent(c.asLong(), k -> new ArrayList<>()).add(e.get("numero").asText());
            }
        }
        assertThat(maitriseParBloc).hasSize(competences).allSatisfy((bloc, n) -> assertThat(n).isEqualTo(3));

        // Seules les connaissances théoriques (transverses) n'ont pas d'exercice.
        JsonNode detail = envoyer("GET", "/api/referentiels/" + ref, moniteur, null, 200);
        for (JsonNode b : detail.get("blocs")) {
            if (b.get("evaluationTransverse").asBoolean()) continue;
            for (JsonNode c : b.get("criteres")) {
                assertThat(maitriseParCritere).as("exercice de maîtrise pour « " + c.get("savoirFaire").asText() + " »")
                        .containsKey(c.get("id").asLong());
            }
        }

        List<String> avecSchema = new ArrayList<>();
        for (JsonNode e : exercices) if (e.get("aSchema").asBoolean()) avecSchema.add(e.get("numero").asText());
        return avecSchema;
    }

    @Test
    @DisplayName("Un critère ne passe à acquis que sur un exercice de maîtrise de sa compétence")
    void notationSurExercice() throws Exception {
        String admin = jeton("presidente@club.fr");
        String moniteur = jeton("e1@club.fr");

        long eleveId = envoyer("POST", "/api/eleves", admin, """
                {"nom":"Exercice","prenom":"Test","dateNaissance":"2000-01-01","autorisationLegale":true}""",
                201).get("id").asLong();
        long seanceId = envoyer("POST", "/api/seances", admin, """
                {"dateSeance":"%s","ordre":8,"milieu":"ARTIFICIEL","lieu":"Piscine exercices"}"""
                .formatted(Calendrier.aujourdhui()), 201).get("id").asLong();
        try {
            long cursus = envoyer("POST", "/api/cursus", admin, """
                    {"eleveId":%d,"saisonId":%d,"niveau":"N1"}""".formatted(eleveId, saisonOuverte(admin)),
                    201).get("id").asLong();
            envoyer("PUT", "/api/seances/" + seanceId + "/presences", moniteur, """
                    [{"cursusId":%d,"statut":"PRESENT","atelier":"BLOC"}]""".formatted(cursus), 200);

            JsonNode grille = envoyer("GET", "/api/cursus/" + cursus + "/grille", moniteur, null, 200);
            JsonNode bloc = grille.get("blocs").get(0);
            long critere = bloc.get("criteres").get(0).get("id").asLong();
            Map<String, Long> parNumero = new HashMap<>();
            for (JsonNode e : bloc.get("exercices")) parNumero.put(e.get("numero").asText(), e.get("id").asLong());
            assertThat(parNumero).containsKeys("1.1", "1.6", "1.7", "1.8");
            // « Gréage et dégréage » : 1.1, 1.3, 1.6 et 1.7 ; 1.8 travaille le capelage.
            assertThat(bloc.get("criteres").get(0).get("savoirFaire").asText()).isEqualTo("Gréage et dégréage");
            for (JsonNode e : bloc.get("exercices")) {
                if (e.get("numero").asText().equals("1.8")) {
                    assertThat(e.get("critereIds")).extracting(JsonNode::asLong)
                            .containsExactly(bloc.get("criteres").get(1).get("id").asLong());
                }
            }

            String url = "/api/cursus/" + cursus + "/evaluations";
            String note = """
                    {"critereId":%d,"seanceId":%d,"statut":"%s","exerciceId":%s}""";
            JsonNode refus = envoyer("POST", url, moniteur, note.formatted(critere, seanceId, "ACQUIS", "null"), 422);
            assertThat(refus.get("detail").asText()).contains("exercice de maîtrise").contains("(1.7)");
            // Une note sur un exercice, même « non acquis », met le critère en cours.
            // (« Non abordé » est devenu NT, qui ne note rien : NonTravailleTest.)
            JsonNode nonAcquis = envoyer("POST", url, moniteur,
                    note.formatted(critere, seanceId, "NON_ACQUIS", parNumero.get("1.1")), 201);
            assertThat(nonAcquis.get("statut").asText()).isEqualTo("EN_COURS");
            // Exercice de perfectionnement acquis : c'est l'exercice qui est acquis, le critère reste en cours.
            JsonNode perfectionnement = envoyer("POST", url, moniteur,
                    note.formatted(critere, seanceId, "ACQUIS", parNumero.get("1.6")), 201);
            assertThat(perfectionnement.get("statutExercice").asText()).isEqualTo("ACQUIS");
            assertThat(perfectionnement.get("statut").asText()).isEqualTo("EN_COURS");
            refus = envoyer("POST", url, moniteur,
                    note.formatted(critere, seanceId, "ACQUIS", parNumero.get("1.8")), 422);
            assertThat(refus.get("detail").asText()).contains("ne travaille pas le critère « Gréage et dégréage »");

            JsonNode enCours = envoyer("POST", url, moniteur,
                    note.formatted(critere, seanceId, "EN_COURS", parNumero.get("1.1")), 201);
            assertThat(enCours.get("exercice").get("phase").asText()).isEqualTo("INITIATION");
            // Validation de la compétence : un perfectionnement acquis ne compte pas, la maîtrise si.
            long blocId = bloc.get("id").asLong();
            assertThat(evaluations.maitriseAcquiseDansLeBloc(cursus, blocId)).isFalse();
            envoyer("POST", url, moniteur, note.formatted(critere, seanceId, "ACQUIS", parNumero.get("1.7")), 201);
            assertThat(evaluations.maitriseAcquiseDansLeBloc(cursus, blocId)).isTrue();
            // Déjà acquis : un simple commentaire n'a pas à redonner l'exercice.
            envoyer("POST", url, moniteur, """
                    {"critereId":%d,"seanceId":%d,"statut":"ACQUIS","commentaire":"Toujours propre"}"""
                    .formatted(critere, seanceId), 201);

            JsonNode historique = envoyer("GET", "/api/cursus/" + cursus + "/criteres/" + critere + "/historique",
                    moniteur, null, 200);
            List<String> numeros = new ArrayList<>();
            for (JsonNode h : historique) numeros.add(h.get("exercice").isNull() ? "-" : h.get("exercice").get("numero").asText());
            assertThat(numeros).containsExactly("1.1", "1.6", "1.1", "1.7", "-");

            JsonNode matrice = envoyer("GET", "/api/cursus/" + cursus + "/matrice", moniteur, null, 200);
            assertThat(matrice.get("exercices")).hasSize(90);
            JsonNode cellules = null;
            for (JsonNode l : matrice.get("lignes")) if (l.get("critereId").asLong() == critere) cellules = l.get("historique");
            assertThat(cellules.get(3).get("exerciceId").asLong()).isEqualTo(parNumero.get("1.7"));
            // La case garde l'état de l'exercice (P acquis) et celui du critère (en cours).
            assertThat(cellules.get(1).get("statutExercice").asText()).isEqualTo("ACQUIS");
            assertThat(cellules.get(1).get("statut").asText()).isEqualTo("EN_COURS");

            // La vue globale porte aussi le programme de la séance : exercice libre et exercice de la base.
            Map<String, Object> libre = new HashMap<>();
            libre.put("intitule", "Échauffement : 200 m");
            libre.put("critereIds", List.of());
            libre.put("phase", "INITIATION");
            Map<String, Object> deLaBase = new HashMap<>();
            deLaBase.put("intitule", "1.7 Gréage avec anomalie cachée");
            deLaBase.put("referentielId", referentielN1(moniteur));
            deLaBase.put("critereIds", List.of());
            deLaBase.put("exerciceBaseId", parNumero.get("1.7"));
            envoyer("PUT", "/api/seances/" + seanceId + "/programme", moniteur, List.of(libre, deLaBase), 200);
            JsonNode programme = null;
            JsonNode vueGlobale = envoyer("GET", "/api/cursus/" + cursus + "/matrice", moniteur, null, 200);
            for (JsonNode p : vueGlobale.get("programmes")) {
                if (p.get("seanceId").asLong() == seanceId) programme = p.get("exercices");
            }
            assertThat(vueGlobale.get("seancesPresent")).extracting(JsonNode::asLong).contains(seanceId);
            assertThat(programme).hasSize(2);
            assertThat(programme.get(0).get("exerciceBase").isNull()).isTrue();
            assertThat(programme.get(1).get("exerciceBase").get("numero").asText()).isEqualTo("1.7");
            // Phase choisie pour l'exercice libre ; celle de la base pour l'autre.
            assertThat(programme.get(0).get("phase").asText()).isEqualTo("INITIATION");
            assertThat(programme.get(1).get("phase").asText()).isEqualTo("MAITRISE");

            JsonNode apres = envoyer("GET", "/api/cursus/" + cursus + "/grille", moniteur, null, 200);
            JsonNode critereApres = apres.get("blocs").get(0).get("criteres").get(0);
            assertThat(critereApres.get("statut").asText()).isEqualTo("ACQUIS");
            // État de chaque exercice (sa dernière note), pour noter sous les exercices de la séance :
            // 1.1 noté non acquis puis en cours ; la note sans exercice n'y figure pas.
            Map<Long, String> parExercice = new HashMap<>();
            for (JsonNode x : critereApres.get("etatsExercices")) {
                assertThat(x.get("entrainement").asBoolean()).isFalse();
                parExercice.put(x.get("exerciceId").asLong(), x.get("statut").asText());
            }
            assertThat(parExercice).containsOnly(
                    Map.entry(parNumero.get("1.1"), "EN_COURS"),
                    Map.entry(parNumero.get("1.6"), "ACQUIS"),
                    Map.entry(parNumero.get("1.7"), "ACQUIS"));
        } finally {
            mvc.perform(post("/api/eleves/" + eleveId + "/archivage").header("Authorization", admin));
            mvc.perform(delete("/api/eleves/" + eleveId).header("Authorization", admin));
            mvc.perform(delete("/api/seances/" + seanceId).header("Authorization", admin));
        }
    }

    @Test
    @DisplayName("Un exercice libre du programme, relié au critère et avec une phase, sert à noter")
    void notationSurExerciceLibre() throws Exception {
        String admin = jeton("presidente@club.fr");
        String moniteur = jeton("e1@club.fr");

        long eleveId = envoyer("POST", "/api/eleves", admin, """
                {"nom":"Libre","prenom":"Test","dateNaissance":"2000-01-01","autorisationLegale":true}""",
                201).get("id").asLong();
        long seanceId = envoyer("POST", "/api/seances", admin, """
                {"dateSeance":"%s","ordre":9,"milieu":"ARTIFICIEL","lieu":"Piscine exercices libres"}"""
                .formatted(Calendrier.aujourdhui()), 201).get("id").asLong();
        try {
            long cursus = envoyer("POST", "/api/cursus", admin, """
                    {"eleveId":%d,"saisonId":%d,"niveau":"N1"}""".formatted(eleveId, saisonOuverte(admin)),
                    201).get("id").asLong();
            envoyer("PUT", "/api/seances/" + seanceId + "/presences", moniteur, """
                    [{"cursusId":%d,"statut":"PRESENT","atelier":"BLOC"}]""".formatted(cursus), 200);
            JsonNode bloc = envoyer("GET", "/api/cursus/" + cursus + "/grille", moniteur, null, 200).get("blocs").get(0);
            long critere = bloc.get("criteres").get(0).get("id").asLong();

            long ref = referentielN1(moniteur);
            Map<String, Object> initiation = new HashMap<>();
            initiation.put("intitule", "Gréage en binôme");
            initiation.put("referentielId", ref);
            initiation.put("critereIds", List.of(critere));
            initiation.put("phase", "INITIATION");
            Map<String, Object> maitrise = new HashMap<>(initiation);
            maitrise.put("intitule", "Gréage seul, yeux fermés");
            maitrise.put("phase", "MAITRISE");
            Map<String, Object> sansPhase = new HashMap<>(initiation);
            sansPhase.put("intitule", "Gréage libre");
            sansPhase.remove("phase");
            envoyer("PUT", "/api/seances/" + seanceId + "/programme", moniteur,
                    List.of(initiation, maitrise, sansPhase), 200);

            String url = "/api/cursus/" + cursus + "/evaluations";
            String note = """
                    {"critereId":%d,"seanceId":%d,"statut":"%s","exerciceLibre":"%s"}""";
            // Exercice libre d'initiation acquis : le critère reste en cours.
            JsonNode n = envoyer("POST", url, moniteur,
                    note.formatted(critere, seanceId, "ACQUIS", "Gréage en binôme"), 201);
            assertThat(n.get("statut").asText()).isEqualTo("EN_COURS");
            assertThat(n.get("statutExercice").asText()).isEqualTo("ACQUIS");
            assertThat(n.get("exercice").get("intitule").asText()).isEqualTo("Gréage en binôme");
            assertThat(n.get("exercice").get("phase").asText()).isEqualTo("INITIATION");
            assertThat(n.get("exercice").get("id").isNull()).isTrue();

            JsonNode refus = envoyer("POST", url, moniteur,
                    note.formatted(critere, seanceId, "ACQUIS", "Gréage libre"), 422);
            assertThat(refus.get("detail").asText()).contains("Donnez une phase");
            refus = envoyer("POST", url, moniteur, note.formatted(critere, seanceId, "ACQUIS", "Inconnu"), 422);
            assertThat(refus.get("detail").asText()).contains("n'est plus au programme");
            long autreCritere = bloc.get("criteres").get(1).get("id").asLong();
            refus = envoyer("POST", url, moniteur,
                    note.formatted(autreCritere, seanceId, "ACQUIS", "Gréage en binôme"), 422);
            assertThat(refus.get("detail").asText()).contains("ne travaille pas le critère");

            // Exercice libre de maîtrise acquis : le critère est acquis.
            n = envoyer("POST", url, moniteur, note.formatted(critere, seanceId, "ACQUIS", "Gréage seul, yeux fermés"), 201);
            assertThat(n.get("statut").asText()).isEqualTo("ACQUIS");

            JsonNode matrice = envoyer("GET", "/api/cursus/" + cursus + "/matrice", moniteur, null, 200);
            JsonNode cellules = null;
            for (JsonNode l : matrice.get("lignes")) if (l.get("critereId").asLong() == critere) cellules = l.get("historique");
            assertThat(cellules.get(0).get("exerciceLibre").asText()).isEqualTo("Gréage en binôme");
            assertThat(cellules.get(0).get("phaseExercice").asText()).isEqualTo("INITIATION");
            assertThat(cellules.get(1).get("phaseExercice").asText()).isEqualTo("MAITRISE");

            // Le programme remplacé, la note garde l'intitulé et la phase de l'exercice.
            envoyer("PUT", "/api/seances/" + seanceId + "/programme", moniteur, List.of(), 200);
            JsonNode critereVu = envoyer("GET", "/api/cursus/" + cursus + "/grille", moniteur, null, 200)
                    .get("blocs").get(0).get("criteres").get(0);
            assertThat(critereVu.get("exercice").get("intitule").asText()).isEqualTo("Gréage seul, yeux fermés");
            assertThat(critereVu.get("statut").asText()).isEqualTo("ACQUIS");
        } finally {
            mvc.perform(post("/api/eleves/" + eleveId + "/archivage").header("Authorization", admin));
            mvc.perform(delete("/api/eleves/" + eleveId).header("Authorization", admin));
            mvc.perform(delete("/api/seances/" + seanceId).header("Authorization", admin));
        }
    }

    @Test
    @DisplayName("Un exercice hors de la base et du programme, saisi avec sa phase, sert à noter le critère")
    void notationSurExerciceHorsProgramme() throws Exception {
        String admin = jeton("presidente@club.fr");
        String moniteur = jeton("e1@club.fr");

        long eleveId = envoyer("POST", "/api/eleves", admin, """
                {"nom":"HorsProgramme","prenom":"Test","dateNaissance":"2000-01-01","autorisationLegale":true}""",
                201).get("id").asLong();
        long seanceId = envoyer("POST", "/api/seances", admin, """
                {"dateSeance":"%s","ordre":7,"milieu":"ARTIFICIEL","lieu":"Piscine exercice imprévu"}"""
                .formatted(Calendrier.aujourdhui()), 201).get("id").asLong();
        try {
            long cursus = envoyer("POST", "/api/cursus", admin, """
                    {"eleveId":%d,"saisonId":%d,"niveau":"N1"}""".formatted(eleveId, saisonOuverte(admin)),
                    201).get("id").asLong();
            envoyer("PUT", "/api/seances/" + seanceId + "/presences", moniteur, """
                    [{"cursusId":%d,"statut":"PRESENT","atelier":"BLOC"}]""".formatted(cursus), 200);
            long critere = envoyer("GET", "/api/cursus/" + cursus + "/grille", moniteur, null, 200)
                    .get("blocs").get(0).get("criteres").get(0).get("id").asLong();

            String url = "/api/cursus/" + cursus + "/evaluations";
            String note = """
                    {"critereId":%d,"seanceId":%d,"statut":"%s","exerciceLibre":"%s","phaseLibre":%s}""";
            // Aucun programme : l'exercice imaginé sur place, avec sa phase, est accepté.
            JsonNode n = envoyer("POST", url, moniteur,
                    note.formatted(critere, seanceId, "ACQUIS", "Gréage sous la pluie", "\"PERFECTIONNEMENT\""), 201);
            assertThat(n.get("statutExercice").asText()).isEqualTo("ACQUIS");
            assertThat(n.get("statut").asText()).isEqualTo("EN_COURS");
            assertThat(n.get("exercice").get("intitule").asText()).isEqualTo("Gréage sous la pluie");
            assertThat(n.get("exercice").get("phase").asText()).isEqualTo("PERFECTIONNEMENT");

            // Sans phase, il faut qu'il soit au programme.
            JsonNode refus = envoyer("POST", url, moniteur,
                    note.formatted(critere, seanceId, "ACQUIS", "Autre gréage", "null"), 422);
            assertThat(refus.get("detail").asText()).contains("n'est plus au programme");
            refus = envoyer("POST", url, moniteur,
                    note.formatted(critere, seanceId, "EN_COURS", "x".repeat(201), "\"INITIATION\""), 422);
            assertThat(refus.get("detail").asText()).contains("200 caractères");

            // Rappelé dans la grille avec sa phase, pour le noter de nouveau d'un appui.
            JsonNode etats = envoyer("GET", "/api/cursus/" + cursus + "/grille", moniteur, null, 200)
                    .get("blocs").get(0).get("criteres").get(0).get("etatsExercices");
            assertThat(etats).hasSize(1);
            assertThat(etats.get(0).get("exerciceLibre").asText()).isEqualTo("Gréage sous la pluie");
            assertThat(etats.get(0).get("phase").asText()).isEqualTo("PERFECTIONNEMENT");
        } finally {
            mvc.perform(post("/api/eleves/" + eleveId + "/archivage").header("Authorization", admin));
            mvc.perform(delete("/api/eleves/" + eleveId).header("Authorization", admin));
            mvc.perform(delete("/api/seances/" + seanceId).header("Authorization", admin));
        }
    }

    @Test
    @DisplayName("Le programme d'une séance se construit à partir des exercices de la base")
    void programmeDepuisLaBase() throws Exception {
        String admin = jeton("presidente@club.fr");
        long ref = referentielN1(admin);
        JsonNode base = envoyer("GET", "/api/referentiels/" + ref + "/exercices", admin, null, 200).get(3);
        long seanceId = envoyer("POST", "/api/seances", admin, """
                {"dateSeance":"%s","ordre":7,"milieu":"ARTIFICIEL","lieu":"Piscine base"}"""
                .formatted(Calendrier.aujourdhui()), 201).get("id").asLong();
        try {
            Map<String, Object> exercice = new HashMap<>();
            exercice.put("intitule", base.get("numero").asText() + " " + base.get("intitule").asText());
            exercice.put("consignes", base.get("deroulement").asText());
            exercice.put("referentielId", ref);
            exercice.put("critereIds", List.of());
            exercice.put("exerciceBaseId", base.get("id").asLong());
            JsonNode programme = envoyer("PUT", "/api/seances/" + seanceId + "/programme", admin, List.of(exercice), 200);
            JsonNode lu = programme.get("exercices").get(0).get("exerciceBase");
            assertThat(lu.get("numero").asText()).isEqualTo("1.4");
            assertThat(lu.get("phase").asText()).isEqualTo("PERFECTIONNEMENT");
            // 1.4 Test du lestage : « Choix de son matériel personnel ».
            assertThat(lu.get("critereIds")).hasSize(1);
            assertThat(lu.get("critereIds").get(0).asLong()).isEqualTo(base.get("critereIds").get(0).asLong());
            // Envoyé sans critère : l'exercice du programme reprend ceux de la base.
            JsonNode criteres = programme.get("exercices").get(0).get("criteres");
            assertThat(criteres).hasSize(1);
            assertThat(criteres.get(0).get("id").asLong()).isEqualTo(base.get("critereIds").get(0).asLong());
        } finally {
            mvc.perform(delete("/api/seances/" + seanceId).header("Authorization", admin));
        }
    }

    @Test
    @DisplayName("Les schémas du document du club sont rattachés aux exercices ; un administrateur les remplace")
    void schemas() throws Exception {
        String admin = jeton("presidente@club.fr");
        String moniteur = jeton("e1@club.fr");
        long ref = referentielN1(moniteur);
        Map<String, JsonNode> parNumero = new HashMap<>();
        int avecSchema = 0;
        for (JsonNode e : envoyer("GET", "/api/referentiels/" + ref + "/exercices", moniteur, null, 200)) {
            parNumero.put(e.get("numero").asText(), e);
            if (e.get("aSchema").asBoolean()) avecSchema++;
        }
        // 29 schémas du document (5.3 et 5.4 partagent le même, V53), les 60 autres dessinés (V66).
        assertThat(avecSchema).isEqualTo(90);
        assertThat(parNumero.get("5.4").get("aSchema").asBoolean()).isTrue();
        assertThat(parNumero.get("10.1").get("aSchema").asBoolean()).isTrue();

        long schema = parNumero.get("1.1").get("id").asLong();
        byte[] png = mvc.perform(get("/api/exercices/" + schema + "/schema").header("Authorization", moniteur))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .content().contentType("image/png"))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(png[1]).isEqualTo((byte) 'P');

        long autre = parNumero.get("10.1").get("id").asLong();
        String url = "/api/exercices/" + autre + "/schema";
        mvc.perform(get(url).header("Authorization", moniteur)).andExpect(status().isOk());
        mvc.perform(delete(url).header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(get(url).header("Authorization", moniteur)).andExpect(status().isNotFound());
        var fichier = new org.springframework.mock.web.MockMultipartFile("fichier", "schema.png", "image/png", png);
        var texte = new org.springframework.mock.web.MockMultipartFile("fichier", "schema.png", "image/png",
                "pas une image".getBytes());
        mvc.perform(multipart(url).file(fichier).with(r -> { r.setMethod("PUT"); return r; })
                .header("Authorization", moniteur)).andExpect(status().isForbidden());
        mvc.perform(multipart(url).file(texte).with(r -> { r.setMethod("PUT"); return r; })
                .header("Authorization", admin)).andExpect(status().isUnprocessableContent());
        mvc.perform(multipart(url).file(fichier).with(r -> { r.setMethod("PUT"); return r; })
                .header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(get(url).header("Authorization", moniteur)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Parcours du N1 : chaque exercice a ses conseils et figure dans une période de la progression type")
    void parcoursN1() throws Exception {
        verifierParcours("N1", "PE20", 90);
    }

    /**
     * Chaque exercice de la formation a des conseils et est prévu dans
     * exactement une période de la progression type du club ; l'initiation
     * d'une compétence ne vient jamais après sa maîtrise.
     */
    private void verifierParcours(String niveau, String version, int nombre) throws Exception {
        String moniteur = jeton("e3@club.fr");
        long ref = -1;
        for (JsonNode r : envoyer("GET", "/api/referentiels", moniteur, null, 200)) {
            if (niveau.equals(r.get("niveau").asText()) && r.get("versionMft").asText().startsWith(version)) {
                ref = r.get("id").asLong();
            }
        }
        JsonNode exercices = envoyer("GET", "/api/referentiels/" + ref + "/exercices", moniteur, null, 200);
        assertThat(exercices).hasSize(nombre);
        for (JsonNode e : exercices) {
            assertThat(e.get("conseils").asText("")).as("conseils de " + e.get("numero").asText()).isNotBlank();
        }

        long progression = -1;
        for (JsonNode p : envoyer("GET", "/api/progressions", moniteur, null, 200)) {
            if (p.get("referentielId").asLong() == ref && p.get("nom").asText().endsWith("progression type du club")) {
                progression = p.get("id").asLong();
            }
        }
        JsonNode periodes = envoyer("GET", "/api/progressions/" + progression, moniteur, null, 200).get("periodes");
        Map<Long, Integer> rangDeLExercice = new HashMap<>();
        for (JsonNode p : periodes) {
            for (JsonNode e : p.get("exercices")) {
                assertThat(rangDeLExercice.put(e.get("id").asLong(), p.get("rang").asInt()))
                        .as("exercice " + e.get("numero").asText() + " dans une seule période").isNull();
            }
        }
        assertThat(rangDeLExercice).hasSize(nombre);

        // Par compétence : la maîtrise ne vient jamais avant l'initiation.
        Map<Long, Integer> derniereInitiation = new HashMap<>();
        Map<Long, Integer> premiereMaitrise = new HashMap<>();
        for (JsonNode e : exercices) {
            long bloc = e.get("blocId").asLong();
            int rang = rangDeLExercice.get(e.get("id").asLong());
            if ("INITIATION".equals(e.get("phase").asText())) derniereInitiation.merge(bloc, rang, Math::max);
            if ("MAITRISE".equals(e.get("phase").asText())) premiereMaitrise.merge(bloc, rang, Math::min);
        }
        premiereMaitrise.forEach((bloc, rang) ->
                assertThat(rang).as("maîtrise du bloc " + bloc).isGreaterThanOrEqualTo(derniereInitiation.get(bloc)));
    }

    @Test
    @DisplayName("Fiche complète d'un exercice : conseils, photos (accord exigé), vidéos (liens https), voisins")
    void ficheEtMedias() throws Exception {
        String admin = jeton("presidente@club.fr");
        String moniteur = jeton("e1@club.fr");
        long ref = referentielN1(moniteur);
        Map<String, JsonNode> parNumero = new HashMap<>();
        for (JsonNode e : envoyer("GET", "/api/referentiels/" + ref + "/exercices", moniteur, null, 200)) {
            parNumero.put(e.get("numero").asText(), e);
        }
        long id = parNumero.get("2.5").get("id").asLong();
        String url = "/api/exercices/" + id;

        JsonNode fiche = envoyer("GET", url, moniteur, null, 200);
        assertThat(fiche.get("niveau").asText()).isEqualTo("N1");
        assertThat(fiche.get("bloc").asText()).isNotBlank();
        assertThat(fiche.get("precedent").get("numero").asText()).isEqualTo("2.4");
        assertThat(fiche.get("suivant").get("numero").asText()).isEqualTo("2.6");
        assertThat(fiche.get("criteres")).isNotEmpty();
        JsonNode premier = envoyer("GET", "/api/exercices/" + parNumero.get("1.1").get("id").asLong(), moniteur, null, 200);
        assertThat(premier.get("precedent").isNull()).isTrue();

        // Photos : JPEG/PNG, accord des personnes reconnaissables exigé, réservé à l'admin.
        byte[] png = mvc.perform(get("/api/exercices/" + parNumero.get("1.1").get("id").asLong() + "/schema")
                .header("Authorization", moniteur)).andReturn().getResponse().getContentAsByteArray();
        var fichier = new org.springframework.mock.web.MockMultipartFile("fichier", "photo.png", "image/png", png);
        mvc.perform(multipart(url + "/photos").file(fichier).param("accordPersonnes", "true")
                .header("Authorization", moniteur)).andExpect(status().isForbidden());
        String refus = mvc.perform(multipart(url + "/photos").file(fichier).header("Authorization", admin))
                .andExpect(status().isUnprocessableContent()).andReturn().getResponse().getContentAsString();
        assertThat(refus).contains("droit à l");
        JsonNode photo = json.readTree(mvc.perform(multipart(url + "/photos").file(fichier)
                        .param("accordPersonnes", "true").param("legende", "Palmes chaussées sur le binôme")
                        .header("Authorization", admin))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        long photoId = photo.get("id").asLong();
        mvc.perform(get(url + "/photos/" + photoId).header("Authorization", moniteur))
                .andExpect(status().isOk());

        // Vidéos : liens https ou publiés par le club sous /medias/.
        JsonNode refusVideo = envoyer("POST", url + "/videos", admin,
                Map.of("adresse", "javascript:alert(1)"), 422);
        assertThat(refusVideo.get("detail").asText()).contains("https://");
        envoyer("POST", url + "/videos", moniteur, Map.of("adresse", "https://videos.club.fr/2-5.mp4"), 403);
        long videoId = envoyer("POST", url + "/videos", admin,
                Map.of("adresse", "https://videos.club.fr/2-5.mp4", "legende", "Départ plage"), 201).get("id").asLong();

        fiche = envoyer("GET", url, moniteur, null, 200);
        assertThat(fiche.get("photos")).hasSize(1);
        assertThat(fiche.get("photos").get(0).get("legende").asText()).isEqualTo("Palmes chaussées sur le binôme");
        assertThat(fiche.get("videos").get(0).get("adresse").asText()).isEqualTo("https://videos.club.fr/2-5.mp4");
        JsonNode liste = null;
        for (JsonNode e : envoyer("GET", "/api/referentiels/" + ref + "/exercices", moniteur, null, 200)) {
            if (e.get("id").asLong() == id) liste = e;
        }
        assertThat(liste.get("nombrePhotos").asInt()).isEqualTo(1);
        assertThat(liste.get("nombreVideos").asInt()).isEqualTo(1);

        envoyer("DELETE", url + "/photos/" + photoId, admin, null, 200);
        envoyer("DELETE", url + "/videos/" + videoId, admin, null, 200);
        fiche = envoyer("GET", url, moniteur, null, 200);
        assertThat(fiche.get("photos")).isEmpty();
        assertThat(fiche.get("videos")).isEmpty();
    }

    @Test
    @DisplayName("Un administrateur ajoute, modifie et supprime un exercice ; un moniteur ne peut que lire")
    void administration() throws Exception {
        String admin = jeton("presidente@club.fr");
        String moniteur = jeton("e1@club.fr");
        long ref = referentielN1(admin);
        JsonNode blocs = envoyer("GET", "/api/referentiels/" + ref, admin, null, 200).get("blocs");
        long bloc = blocs.get(0).get("id").asLong();
        long greage = blocs.get(0).get("criteres").get(0).get("id").asLong();
        long capelage = blocs.get(0).get("criteres").get(1).get("id").asLong();
        long autreBloc = blocs.get(1).get("criteres").get(0).get("id").asLong();
        String url = "/api/referentiels/" + ref + "/blocs/" + bloc + "/exercices";
        String corps = """
                {"numero":"%s","ordre":10,"phase":"MAITRISE","intitule":"Équipement de nuit","actif":%s,
                 "critereIds":%s}""";

        envoyer("POST", url, moniteur, corps.formatted("1.10", true, "[" + greage + "]"), 403);
        JsonNode doublon = envoyer("POST", url, admin, corps.formatted("1.7", true, "[" + greage + "]"), 422);
        assertThat(doublon.get("detail").asText()).contains("déjà pris");
        JsonNode sansCritere = envoyer("POST", url, admin, corps.formatted("1.10", true, "[]"), 422);
        assertThat(sansCritere.get("detail").asText()).contains("au moins un critère");
        envoyer("POST", url, admin, corps.formatted("1.10", true, "[" + autreBloc + "]"), 422);

        long id = envoyer("POST", url, admin, corps.formatted("1.10", true, "[" + greage + "]"), 201).get("id").asLong();
        String avecConseils = """
                {"numero":"1.10","ordre":10,"phase":"MAITRISE","intitule":"Équipement de nuit","actif":false,
                 "critereIds":%s,"conseils":"Lampe testée avant l'équipement."}""";
        JsonNode modifie = envoyer("PUT", "/api/referentiels/" + ref + "/exercices/" + id, admin,
                avecConseils.formatted("[" + greage + "," + capelage + "]"), 200);
        assertThat(modifie.get("actif").asBoolean()).isFalse();
        assertThat(modifie.get("critereIds")).hasSize(2);
        assertThat(modifie.get("conseils").asText()).isEqualTo("Lampe testée avant l'équipement.");
        // Sans le champ (écran d'une version précédente), les conseils restent.
        modifie = envoyer("PUT", "/api/referentiels/" + ref + "/exercices/" + id, admin,
                corps.formatted("1.10", false, "[" + greage + "]"), 200);
        assertThat(modifie.get("conseils").asText()).isEqualTo("Lampe testée avant l'équipement.");
        envoyer("DELETE", "/api/referentiels/" + ref + "/exercices/" + id, admin, null, 200);
        assertThat(envoyer("GET", "/api/referentiels/" + ref + "/exercices", moniteur, null, 200)).hasSize(90);
    }
}
