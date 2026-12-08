package fr.iutmontreuil.quizzard.features.seance.infrastructure;

import static fr.iutmontreuil.quizzard.features.seance.infrastructure.ClientStompDeTest.attendre;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.jdbc.Sql;

import fr.iutmontreuil.quizzard.TestcontainersConfiguration;

/**
 * UC12 « Consulter le classement » : « l'étudiant ne voit que son propre rang » est garanti par le serveur. Le
 * contrôle des abonnements de l'UC9 ({@code JetonParticipantInterceptor}) refuse à un jeton de participant le
 * classement complet et les écrans de l'enseignant ; il reçoit son rang sur sa file personnelle.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
@Sql("/seance/seance-en-cours.sql")
class AbonnementClassementTest {

    private static final String JETON = "jeton-de-test-uc9";

    @LocalServerPort
    int port;

    private ClientStompDeTest client;

    @AfterEach
    void fermer() {
        if (client != null) {
            client.fermer();
        }
    }

    @Test
    void un_etudiant_ne_peut_pas_s_abonner_au_classement_complet() throws Exception {
        client = ClientStompDeTest.connecter(port, JETON);
        assertThat(client.estConnecte()).isTrue();

        client.abonner("/topic/sessions/QUIZ-UC9/classement");

        assertThat(attendre(client.erreurs)).isEqualTo("ABONNEMENT_REFUSE");
    }

    @Test
    void un_etudiant_ne_peut_pas_s_abonner_aux_ecrans_de_l_enseignant() throws Exception {
        client = ClientStompDeTest.connecter(port, JETON);

        client.abonner("/topic/sessions/QUIZ-UC9/ecran");

        assertThat(attendre(client.erreurs)).isEqualTo("ABONNEMENT_REFUSE");
    }
}
