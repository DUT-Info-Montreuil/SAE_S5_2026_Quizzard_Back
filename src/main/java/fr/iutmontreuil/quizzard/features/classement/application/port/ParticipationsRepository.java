package fr.iutmontreuil.quizzard.features.classement.application.port;

import java.util.Collection;
import java.util.List;

import fr.iutmontreuil.quizzard.features.classement.domain.Participation;

/** Participations aux séances closes ({@code CLOTUREE}) des quiz demandés ; aucune écriture. */
public interface ParticipationsRepository {

    List<Participation> seancesCloses(Collection<Long> idQuiz);
}
