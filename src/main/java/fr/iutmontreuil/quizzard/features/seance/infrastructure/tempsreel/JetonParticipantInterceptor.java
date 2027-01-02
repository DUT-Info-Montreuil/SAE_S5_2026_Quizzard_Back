package fr.iutmontreuil.quizzard.features.seance.infrastructure.tempsreel;

import java.security.Principal;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import fr.iutmontreuil.quizzard.features.seance.application.IdentificationParticipant;
import fr.iutmontreuil.quizzard.features.seance.application.IdentificationParticipant.ParticipantEnSeance;
import fr.iutmontreuil.quizzard.features.seance.domain.ParticipantInvalideException;

/**
 * Contrôle d'accès du canal temps réel (API.md §4).
 * <ul>
 *   <li>{@code CONNECT} : l'en-tête {@code X-Jeton-Participant} désigne l'étudiant ; un jeton inconnu est refusé
 *   par une trame ERROR dont le message contient {@code JETON_INVALIDE}. Sans jeton, la connexion est réservée à
 *   l'enseignant connecté (session HTTP lue à la poignée de main ; un administrateur est refusé), ou ouverte à tous
 *   en développement ({@code SECURITE_OUVERTE=true}).</li>
 *   <li>{@code SUBSCRIBE} : un étudiant ne s'abonne qu'aux canaux « étudiants » de sa séance et à ses files
 *   personnelles ; la répartition, le classement et les écrans de l'enseignant lui sont refusés. Un enseignant ne
 *   s'abonne qu'aux canaux de ses propres séances.</li>
 * </ul>
 */
@Component
class JetonParticipantInterceptor implements ChannelInterceptor {

    static final String EN_TETE_JETON = "X-Jeton-Participant";
    /** Canaux de diffusion ouverts aux étudiants (les autres sont destinés à l'écran de l'enseignant). */
    private static final Set<String> CANAUX_ETUDIANTS = Set.of("etat", "question", "correction");

    private static final Pattern CANAL_DE_SEANCE = Pattern.compile("/topic/sessions/([^/]+)/.+");

    private final IdentificationParticipant identification;
    private final JdbcClient jdbc;
    private final boolean securiteOuverte;

    JetonParticipantInterceptor(IdentificationParticipant identification, JdbcClient jdbc,
                                @Value("${quizzard.securite.ouverte}") boolean securiteOuverte) {
        this.identification = identification;
        this.jdbc = jdbc;
        this.securiteOuverte = securiteOuverte;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel canal) {
        StompHeaderAccessor entetes = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (entetes == null || entetes.getCommand() == null) {
            return message;
        }
        if (entetes.getCommand() == StompCommand.CONNECT) {
            connecter(entetes);
        } else if (entetes.getCommand() == StompCommand.SUBSCRIBE) {
            verifierAbonnement(entetes);
        }
        return message;
    }

    private void connecter(StompHeaderAccessor entetes) {
        String jeton = entetes.getFirstNativeHeader(EN_TETE_JETON);
        if (jeton == null) {
            if (!securiteOuverte && !estEnseignant(entetes.getUser())) {
                throw new MessagingException(ParticipantInvalideException.CODE);
            }
            return;
        }
        try {
            ParticipantEnSeance acces = identification.identifier(jeton);
            entetes.setUser(new ParticipantConnecte(acces.participant().idParticipant(),
                    acces.session().idSession(), acces.session().codeAcces(), jeton));
        } catch (ParticipantInvalideException e) {
            throw new MessagingException(ParticipantInvalideException.CODE);
        }
    }

    private static boolean estEnseignant(Principal utilisateur) {
        return utilisateur instanceof Authentication connecte && connecte.getAuthorities().stream()
                .anyMatch(role -> "ROLE_ENSEIGNANT".equals(role.getAuthority()));
    }

    private void verifierAbonnement(StompHeaderAccessor entetes) {
        Principal utilisateur = entetes.getUser();
        if (utilisateur == null) {
            // Possible seulement en développement (SECURITE_OUVERTE) : sinon CONNECT est refusé.
            return;
        }
        String destination = entetes.getDestination();
        boolean autorise = destination != null && (destination.startsWith("/user/queue/")
                || (utilisateur instanceof ParticipantConnecte participant
                        ? estCanalEtudiant(destination, participant)
                        : animeLaSeance(utilisateur.getName(), destination)));
        if (!autorise) {
            throw new MessagingException("ABONNEMENT_REFUSE");
        }
    }

    private static boolean estCanalEtudiant(String destination, ParticipantConnecte participant) {
        String prefixe = "/topic/sessions/" + participant.codeAcces() + "/";
        return destination.startsWith(prefixe) && CANAUX_ETUDIANTS.contains(destination.substring(prefixe.length()));
    }

    /** Vrai si le canal est celui d'une séance de cet enseignant. */
    private boolean animeLaSeance(String identifiantEnseignant, String destination) {
        Matcher canal = CANAL_DE_SEANCE.matcher(destination);
        return canal.matches() && jdbc.sql("""
                        SELECT EXISTS (
                            SELECT 1 FROM session_quiz s
                              JOIN quiz q ON q.id_quiz = s.id_quiz
                              JOIN cours c ON c.id_cours = q.id_cours
                              JOIN enseignant e ON e.id_enseignant = c.id_enseignant
                             WHERE s.code_acces = :codeAcces AND e.identifiant_ldap = :identifiant)
                        """)
                .param("codeAcces", canal.group(1))
                .param("identifiant", identifiantEnseignant)
                .query(Boolean.class)
                .single();
    }
}
