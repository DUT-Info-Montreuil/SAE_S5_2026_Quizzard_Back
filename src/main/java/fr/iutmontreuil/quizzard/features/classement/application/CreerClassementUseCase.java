package fr.iutmontreuil.quizzard.features.classement.application;

import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.classement.application.dto.ClassementDetaille;
import fr.iutmontreuil.quizzard.features.classement.application.dto.EnregistrerClassementDto;
import fr.iutmontreuil.quizzard.features.classement.application.port.ClassementRepository;
import fr.iutmontreuil.quizzard.features.classement.domain.Classement;
import fr.iutmontreuil.quizzard.features.classement.domain.NomClassementDejaUtiliseException;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * UC10 « Créer un classement et le relier à des quiz » (écran E4). Le classement est simple s'il relie un quiz,
 * cumulé s'il en relie plusieurs, éventuellement de cours différents. Tout est enregistré, ou rien.
 */
@Service
public class CreerClassementUseCase {

    private final EnseignantConnecte enseignant;
    private final ClassementRepository classements;
    private final VerificationQuizRelies verificationQuiz;
    private final LectureDetailClassement detail;
    private final JournalEvenements journal;

    public CreerClassementUseCase(EnseignantConnecte enseignant, ClassementRepository classements,
                                  VerificationQuizRelies verificationQuiz, LectureDetailClassement detail,
                                  JournalEvenements journal) {
        this.enseignant = enseignant;
        this.classements = classements;
        this.verificationQuiz = verificationQuiz;
        this.detail = detail;
        this.journal = journal;
    }

    /**
     * @throws fr.iutmontreuil.quizzard.features.classement.domain.NomClassementInvalideException nom invalide (422)
     * @throws fr.iutmontreuil.quizzard.features.classement.domain.ClassementSansQuizException    aucun quiz (422)
     * @throws fr.iutmontreuil.quizzard.features.classement.domain.QuizIntrouvableException      quiz d'un autre (404)
     * @throws NomClassementDejaUtiliseException                                                 nom déjà pris (409)
     */
    @Transactional
    public ClassementDetaille executer(EnregistrerClassementDto dto) {
        Long idEnseignant = enseignant.idEnseignant();
        Classement classement = Classement.creer(idEnseignant, dto.nom(), dto.idQuiz());
        verificationQuiz.verifier(idEnseignant, classement.idQuiz());
        if (classements.nomDejaUtilise(idEnseignant, classement.nom(), null)) {
            throw new NomClassementDejaUtiliseException();
        }
        classements.creer(classement);
        ClassementDetaille cree = detail.de(classement);
        journal.evenement("classement_cree", Map.of("idClassement", cree.idClassement(), "cumule", cree.cumule(),
                "nombreQuiz", cree.quiz().size(), "nombreCours", cree.nombreCours()));
        return cree;
    }
}
