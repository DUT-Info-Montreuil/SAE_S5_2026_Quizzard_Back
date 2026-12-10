package fr.iutmontreuil.quizzard.features.seance.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.seance.application.IdentificationParticipant.ParticipantEnSeance;
import fr.iutmontreuil.quizzard.features.seance.application.dto.ReponseEnregistree;
import fr.iutmontreuil.quizzard.features.seance.application.dto.RepondreQuestionDto;
import fr.iutmontreuil.quizzard.features.seance.application.port.DiffuseurTempsReel;
import fr.iutmontreuil.quizzard.features.seance.application.port.GrainesDeMelange;
import fr.iutmontreuil.quizzard.features.seance.application.port.ParticipantRepository;
import fr.iutmontreuil.quizzard.features.seance.application.port.QuestionRepository;
import fr.iutmontreuil.quizzard.features.seance.application.port.ReponseRepository;
import fr.iutmontreuil.quizzard.features.seance.domain.ContenuReponse;
import fr.iutmontreuil.quizzard.features.seance.domain.DejaReponduException;
import fr.iutmontreuil.quizzard.features.seance.domain.ElementsARelier;
import fr.iutmontreuil.quizzard.features.seance.domain.HorsDelaiException;
import fr.iutmontreuil.quizzard.features.seance.domain.Lien;
import fr.iutmontreuil.quizzard.features.seance.domain.Paire;
import fr.iutmontreuil.quizzard.features.seance.domain.Question;
import fr.iutmontreuil.quizzard.features.seance.domain.QuestionCloseException;
import fr.iutmontreuil.quizzard.features.seance.domain.QuestionPointsARelier;
import fr.iutmontreuil.quizzard.features.seance.domain.Reponse;
import fr.iutmontreuil.quizzard.features.seance.domain.SessionQuiz;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * UC9 « Répondre à une question » : vérifie que la question est ouverte et le délai respecté, refuse une seconde
 * réponse, crée et valide la réponse, calcule ses points, l'enregistre et ajoute les points au score, dans une
 * seule transaction. Une erreur de base annule tout (rien n'est enregistré).
 */
@Service
public class RepondreQuestionUseCase {

    private final IdentificationParticipant identification;
    private final ParticipantRepository participants;
    private final QuestionRepository questions;
    private final ReponseRepository reponses;
    private final DiffuseurTempsReel diffuseur;
    private final GrainesDeMelange graines;
    private final JournalEvenements journal;
    private final Clock horloge;

    public RepondreQuestionUseCase(IdentificationParticipant identification, ParticipantRepository participants,
                                   QuestionRepository questions, ReponseRepository reponses,
                                   DiffuseurTempsReel diffuseur, GrainesDeMelange graines, JournalEvenements journal,
                                   Clock horloge) {
        this.identification = identification;
        this.participants = participants;
        this.questions = questions;
        this.reponses = reponses;
        this.diffuseur = diffuseur;
        this.graines = graines;
        this.journal = journal;
        this.horloge = horloge;
    }

    /**
     * L'étudiant relie des éléments désignés par leur place dans chaque colonne mélangée : le serveur, seul à
     * connaître la graine, retrouve les paires. Un élément inconnu devient {@code null} et la réponse est refusée.
     */
    private List<Lien> liensEnPaires(SessionQuiz session, Question question, List<Lien> liens) {
        if (!(question instanceof QuestionPointsARelier relier) || liens == null) {
            return liens;
        }
        ElementsARelier elements = ElementsARelier.melanger(relier.paires().stream().map(Paire::idPaire).toList(),
                graines.graine(session.idSession(), relier.idQuestion()));
        return liens.stream().map(elements::versPaires).toList();
    }

    @Transactional
    public ReponseEnregistree executer(RepondreQuestionDto dto) {
        LocalDateTime maintenant = LocalDateTime.now(horloge);
        ParticipantEnSeance acces = identification.identifier(dto.codeAcces(), dto.jeton());
        SessionQuiz session = acces.session();
        Long idParticipant = acces.participant().idParticipant();
        Map<String, Object> champs = Map.of("idSession", session.idSession(), "idQuestion",
                String.valueOf(dto.idQuestion()));

        Question question;
        long tempsMs;
        try {
            session.verifierQuestionOuverte(dto.idQuestion());
                        question = questions.trouverPourSeance(session.idSession(), session.idQuestionOuverte())
                    .orElseThrow(QuestionCloseException::autreQuestion);
            tempsMs = session.verifierReponseAcceptee(dto.idQuestion(), question.dureeSec(), maintenant);
        } catch (HorsDelaiException e) {
            journal.regleRefusee("reponse_hors_delai", champs);
            throw e;
        }
        if (reponses.existePour(idParticipant, question.idQuestion())) {
            journal.regleRefusee("reponse_deja_enregistree", champs);
            throw new DejaReponduException();
        }

        ContenuReponse contenu = new ContenuReponse(dto.idPropositions(),
                liensEnPaires(session, question, dto.liens()), dto.texteLibre());
        Reponse reponse = Reponse.creer(question, contenu, idParticipant, maintenant, tempsMs);
        reponse.valider(question);
        int points = question.evaluer(reponse, tempsMs);
        reponse.attribuerPoints(points, question.statutCorrection(reponse));

        reponses.enregistrer(reponse);
        participants.ajouterPoints(idParticipant, points, maintenant);
        diffuseur.signalerNouvelleReponse(session.codeAcces(), question.idQuestion());
        journal.evenement("reponse_enregistree", champs);
        return new ReponseEnregistree(reponse.idReponse(), question.idQuestion(), maintenant);
    }
}
