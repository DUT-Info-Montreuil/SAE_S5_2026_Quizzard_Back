package fr.iutmontreuil.quizzard.features.classement.application;

import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.classement.application.dto.ClassementDetaille;
import fr.iutmontreuil.quizzard.features.classement.application.dto.EnregistrerClassementDto;
import fr.iutmontreuil.quizzard.features.classement.application.port.ClassementRepository;
import fr.iutmontreuil.quizzard.features.classement.domain.Classement;
import fr.iutmontreuil.quizzard.features.classement.domain.ClassementIntrouvableException;
import fr.iutmontreuil.quizzard.features.classement.domain.NomClassementDejaUtiliseException;
import fr.iutmontreuil.quizzard.shared.application.port.EnseignantConnecte;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * UC10, bouton « Enregistrer » d'E4 : renommer le classement, relier ou délier des quiz. Les lignes étant calculées
 * à la lecture, délier un quiz recalcule le classement. Seuls les quiz nouvellement reliés sont contrôlés : ceux
 * déjà reliés l'ont été à leur liaison.
 */
@Service
public class ModifierClassementUseCase {

    private final EnseignantConnecte enseignant;
    private final ClassementRepository classements;
    private final VerificationQuizRelies verificationQuiz;
    private final LectureDetailClassement detail;
    private final JournalEvenements journal;

    public ModifierClassementUseCase(EnseignantConnecte enseignant, ClassementRepository classements,
                                     VerificationQuizRelies verificationQuiz, LectureDetailClassement detail,
                                     JournalEvenements journal) {
        this.enseignant = enseignant;
        this.classements = classements;
        this.verificationQuiz = verificationQuiz;
        this.detail = detail;
        this.journal = journal;
    }

    /**
     * @throws ClassementIntrouvableException                                                     inconnu ou d'un autre (404)
     * @throws fr.iutmontreuil.quizzard.features.classement.domain.NomClassementInvalideException nom invalide (422)
     * @throws fr.iutmontreuil.quizzard.features.classement.domain.ClassementSansQuizException    aucun quiz (422)
     * @throws fr.iutmontreuil.quizzard.features.classement.domain.QuizIntrouvableException      quiz d'un autre (404)
     * @throws NomClassementDejaUtiliseException                                                 nom déjà pris (409)
     */
    @Transactional
    public ClassementDetaille executer(Long idClassement, EnregistrerClassementDto dto) {
        Long idEnseignant = enseignant.idEnseignant();
        Classement classement = classements.trouverPourModification(idClassement, idEnseignant)
                .orElseThrow(ClassementIntrouvableException::new);
        Classement.ChangementQuiz changement = classement.modifier(dto.nom(), dto.idQuiz());
        verificationQuiz.verifier(idEnseignant, changement.relies());
        if (classements.nomDejaUtilise(idEnseignant, classement.nom(), classement.idClassement())) {
            throw new NomClassementDejaUtiliseException();
        }
        classements.mettreAJour(classement);
        journal.evenement("classement_modifie", Map.of("idClassement", classement.idClassement(),
                "nombreQuiz", classement.idQuiz().size(), "quizRelies", changement.relies().size(),
                "quizDelies", changement.delies().size()));
        return detail.de(classement);
    }
}
