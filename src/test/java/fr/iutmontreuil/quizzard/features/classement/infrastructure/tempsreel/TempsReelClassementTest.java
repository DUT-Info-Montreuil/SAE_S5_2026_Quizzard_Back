package fr.iutmontreuil.quizzard.features.classement.infrastructure.tempsreel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import fr.iutmontreuil.quizzard.features.classement.application.PublierClassementUseCase;
import fr.iutmontreuil.quizzard.features.classement.domain.ClassementProjete;
import fr.iutmontreuil.quizzard.features.classement.domain.LigneClassement;
import fr.iutmontreuil.quizzard.features.classement.infrastructure.web.ClassementSeanceResponse;
import fr.iutmontreuil.quizzard.shared.application.evenement.QuestionCloturee;

/** UC12 : destination et corps du message de classement, écouteur de la clôture. */
class TempsReelClassementTest {

    private final SimpMessagingTemplate messagerie = mock(SimpMessagingTemplate.class);
    private final StompDiffuseurClassement diffuseur = new StompDiffuseurClassement(messagerie);
    private final PublierClassementUseCase publier = mock(PublierClassementUseCase.class);
    private final EcouteurQuestionCloturee ecouteur = new EcouteurQuestionCloturee(publier);

    private static final ClassementProjete CLASSEMENT = new ClassementProjete("Quiz 1", 2, false, 2, List.of(
            new LigneClassement(1, "Bob", 1300, 1), new LigneClassement(2, "Alice", 1000, -1)));

    @Test
    void le_message_a_le_corps_de_la_route_get_sur_la_destination_de_l_ecran_projete() {
        diffuseur.diffuserClassement("CODE", CLASSEMENT);

        ArgumentCaptor<Object> message = ArgumentCaptor.forClass(Object.class);
        verify(messagerie).convertAndSend(eq("/topic/sessions/CODE/classement"), message.capture());
        assertThat(message.getValue()).isEqualTo(ClassementSeanceResponse.de(CLASSEMENT));
    }

    @Test
    void un_echec_d_envoi_n_est_pas_leve() {
        doThrow(new MessagingException("broker arrêté")).when(messagerie).convertAndSend(anyString(), any(Object.class));

        assertThatCode(() -> diffuseur.diffuserClassement("CODE", CLASSEMENT)).doesNotThrowAnyException();
    }

    @Test
    void l_ecouteur_lance_la_publication_de_la_seance() {
        ecouteur.surQuestionCloturee(new QuestionCloturee(7L, "CODE", 12L, 2));

        verify(publier).executer(7L, "CODE");
    }

    @Test
    void l_ecouteur_retente_une_fois_puis_abandonne_sans_lever() {
        doThrow(new IllegalStateException("base indisponible")).when(publier).executer(7L, "CODE");

        assertThatCode(() -> ecouteur.surQuestionCloturee(new QuestionCloturee(7L, "CODE", 12L, 2)))
                .doesNotThrowAnyException();
        verify(publier, times(EcouteurQuestionCloturee.TENTATIVES)).executer(7L, "CODE");
    }
}
