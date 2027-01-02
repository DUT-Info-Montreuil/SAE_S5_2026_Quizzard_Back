package fr.iutmontreuil.quizzard.features.resultat.application.port;

import java.util.List;
import java.util.Optional;

import fr.iutmontreuil.quizzard.features.resultat.domain.ParticipantSeance;
import fr.iutmontreuil.quizzard.features.resultat.domain.QuestionSeance;
import fr.iutmontreuil.quizzard.features.resultat.domain.ReponseSeance;
import fr.iutmontreuil.quizzard.features.resultat.domain.SeanceConsultee;
import fr.iutmontreuil.quizzard.features.resultat.domain.SeanceResumee;

/**
 * Lectures de l'historique des séances et de leurs résultats (UC17, UC18), sans aucune écriture. Aucune méthode ne
 * lève d'exception du domaine : les cas d'usage la lèvent quand un résultat est vide.
 */
public interface ResultatRepository {

    /** Vrai si le cours existe et appartient à cet enseignant, archivé ou non. */
    boolean coursAppartient(Long idCours, Long idEnseignant);

    /**
     * Séances clôturées des quiz du cours (archivés compris), avec leur nombre de participants, les plus récentes
     * d'abord.
     */
    List<SeanceResumee> seancesCloturees(Long idCours);

    /** Séance avec l'enseignant propriétaire de son cours ; vide si elle n'existe pas ou a été purgée. */
    Optional<SeanceConsultee> trouverSeance(Long idSession);

    /** Questions posées (copie figée {@code seance_question}), dans l'ordre figé au lancement de la séance. */
    List<QuestionSeance> listerQuestions(Long idSession);

    /** Participants de la séance ; leur identité n'est lue que si la séance est notée. */
    List<ParticipantSeance> listerParticipants(Long idSession);

    /** Réponses aux questions de la séance, avec les propositions cochées et le nombre de liens justes. */
    List<ReponseSeance> listerReponses(Long idSession);
}
