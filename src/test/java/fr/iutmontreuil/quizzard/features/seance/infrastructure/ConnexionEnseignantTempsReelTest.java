package fr.iutmontreuil.quizzard.features.seance.infrastructure;

import static fr.iutmontreuil.quizzard.features.seance.infrastructure.ClientStompDeTest.attendre;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.concurrent.BlockingQueue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.jdbc.Sql;

import com.jayway.jsonpath.JsonPath;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;

/**
 * Canal temps réel de l'enseignant avec une vraie connexion (UC1), sans {@code SECURITE_OUVERTE} : le cookie de session
 * suffit à la poignée de main, et chaque enseignant ne suit que ses propres séances.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
@Sql("/seance/seance-en-cours.sql")
class ConnexionEnseignantTempsReelTest {

    private static final String REPARTITION = "/topic/sessions/QUIZ-UC9/repartition";

    @LocalServerPort
    int port;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    Clock horloge;

    private final HttpClient http = HttpClient.newHttpClient();

    /** Le jeu de test vide la table des enseignants : les comptes sont créés ici, pas par COMPTES_PROVISOIRES. */
    @BeforeEach
    void comptes() {
        String empreinte = new BCryptPasswordEncoder().encode("secret");
        jdbc.sql("UPDATE enseignant SET mot_de_passe_hash = :h WHERE identifiant_ldap = 'enseignant.test'")
                .param("h", empreinte).update();
        jdbc.sql("""
                        INSERT INTO enseignant (identifiant_ldap, nom, prenom, origine_compte, role, mot_de_passe_hash,
                                                date_creation)
                        VALUES ('autre.test', 'Autre', 'Enseignant', 'LOCAL', 'ENSEIGNANT', :h, LOCALTIMESTAMP),
                               ('admin.test', 'Admin', 'Test', 'LOCAL', 'ADMINISTRATEUR', :h, LOCALTIMESTAMP)
                        """)
                .param("h", empreinte).update();
    }

    private HttpResponse<String> envoyer(HttpRequest.Builder requete) throws Exception {
        return http.send(requete.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder requete(String chemin) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + chemin));
    }

    private static String cookie(HttpResponse<?> reponse) {
        return reponse.headers().firstValue("Set-Cookie").orElseThrow();
    }

    /** Connexion en HTTP, comme le front ; renvoie l'en-tête Set-Cookie de la session ouverte. */
    private String seConnecter(String identifiant) throws Exception {
        HttpResponse<String> csrf = envoyer(requete("/api/auth/csrf"));
        HttpResponse<String> connexion = envoyer(requete("/api/auth/connexion")
                .header("Content-Type", "application/json")
                .header("Cookie", valeur(cookie(csrf)))
                .header("X-XSRF-TOKEN", JsonPath.read(csrf.body(), "$.token"))
                // Le proxy a reçu la requête en HTTPS.
                .header("X-Forwarded-Proto", "https")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"identifiant\":\"" + identifiant + "\",\"motDePasse\":\"secret\"}")));
        assertThat(connexion.statusCode()).isEqualTo(200);
        return cookie(connexion);
    }

    private static String valeur(String setCookie) {
        return setCookie.substring(0, setCookie.indexOf(';'));
    }

    @Test
    void le_cookie_de_session_est_protege() throws Exception {
        assertThat(seConnecter("enseignant.test")).contains("HttpOnly").contains("Secure").contains("SameSite=Lax");
        // Sans HTTPS (développement), pas de Secure : le navigateur refuserait de le renvoyer.
        assertThat(cookie(envoyer(requete("/api/auth/csrf")))).contains("HttpOnly").doesNotContain("Secure");
    }

    @Test
    void un_enseignant_connecte_suit_sa_seance_sans_jeton() throws Exception {
        jdbc.sql("UPDATE session_quiz SET position_courante = 1, echeance_question = :e WHERE id_session = 1000")
                .param("e", LocalDateTime.now(horloge).plusSeconds(15)).update();
        ClientStompDeTest ecran = ClientStompDeTest.connecter(port, null, valeur(seConnecter("enseignant.test")));
        try {
            BlockingQueue<String> repartition = ecran.abonner(REPARTITION);
            Thread.sleep(200);

            HttpResponse<String> reponse = envoyer(requete("/api/public/sessions/QUIZ-UC9/reponses")
                    .header("Content-Type", "application/json")
                    .header("X-Jeton-Participant", "jeton-de-test-uc9")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"idQuestion\":1000,\"idPropositions\":[1000]}")));
            assertThat(reponse.statusCode()).isEqualTo(201);

            assertThat(attendre(repartition)).contains("\"idQuestion\":1000").contains("\"total\":1");
        } finally {
            ecran.fermer();
        }
    }

    @Test
    void un_autre_enseignant_ne_suit_pas_cette_seance() throws Exception {
        String session = valeur(seConnecter("autre.test"));
        for (String canal : new String[] {REPARTITION, "/topic/sessions/*/repartition", "/topic/**"}) {
            ClientStompDeTest ecran = ClientStompDeTest.connecter(port, null, session);
            try {
                assertThat(ecran.estConnecte()).isTrue();
                ecran.abonner(canal);
                assertThat(attendre(ecran.erreurs)).as(canal).isEqualTo("ABONNEMENT_REFUSE");
            } finally {
                ecran.fermer();
            }
        }
    }

    @Test
    void un_administrateur_ou_un_visiteur_n_ouvre_pas_le_canal() throws Exception {
        for (String session : new String[] {valeur(seConnecter("admin.test")), null}) {
            ClientStompDeTest ecran = ClientStompDeTest.connecter(port, null, session);
            assertThat(attendre(ecran.erreurs)).isEqualTo("JETON_INVALIDE");
            assertThat(ecran.estConnecte()).isFalse();
        }
    }
}
