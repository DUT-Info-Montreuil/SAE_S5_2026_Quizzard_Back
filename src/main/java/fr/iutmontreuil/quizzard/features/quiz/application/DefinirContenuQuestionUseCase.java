package fr.iutmontreuil.quizzard.features.quiz.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.iutmontreuil.quizzard.features.cours.application.port.StockageFichiers;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.ContenuDefini;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.DefinirContenuDto;
import fr.iutmontreuil.quizzard.features.quiz.application.port.ImageRepository;
import fr.iutmontreuil.quizzard.features.quiz.application.port.QuestionAEditerRepository;
import fr.iutmontreuil.quizzard.features.quiz.domain.ContenuInvalideException;
import fr.iutmontreuil.quizzard.features.quiz.domain.ContenuQuestion;
import fr.iutmontreuil.quizzard.features.quiz.domain.Image;
import fr.iutmontreuil.quizzard.features.quiz.domain.ImageDejaRattacheeException;
import fr.iutmontreuil.quizzard.features.quiz.domain.ImageIntrouvableException;
import fr.iutmontreuil.quizzard.features.quiz.domain.MotifInvalideException;
import fr.iutmontreuil.quizzard.features.quiz.domain.PropositionSaisie;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionAEditer;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuestionIntrouvableException;
import fr.iutmontreuil.quizzard.features.quiz.domain.QuizEnSeanceException;
import fr.iutmontreuil.quizzard.features.seance.domain.VerificateurMotif;
import fr.iutmontreuil.quizzard.shared.application.port.JournalEvenements;

/**
 * UC4 « Choisir le type de question » : retrouve la question de l'enseignant, vérifie qu'aucune séance du quiz n'est
 * en cours, fabrique le contenu, contrôle l'image, duplique la question si elle est verrouillée et que le contenu
 * change, applique le contenu, l'enregistre et trace l'événement. Tout ou rien, dans une seule transaction, ligne du
 * quiz verrouillée.
 * <p>
 * La route est idempotente : un contenu et une image identiques à ceux enregistrés n'écrivent rien et ne dupliquent
 * rien. L'enregistrement n'est pas une action sensible : il est tracé dans les logs ({@code contenu_question_defini}),
 * pas dans {@code journal_evenement}.
 */
@Service
public class DefinirContenuQuestionUseCase {

    private final QuestionAEditerRepository questions;
    private final ImageRepository images;
    private final StockageFichiers stockage;
    private final VerificateurMotif verificateur;
    private final JournalEvenements journal;
    private final Clock horloge;

    public DefinirContenuQuestionUseCase(QuestionAEditerRepository questions, ImageRepository images,
                                         StockageFichiers stockage, VerificateurMotif verificateur,
                                         JournalEvenements journal, Clock horloge) {
        this.questions = questions;
        this.images = images;
        this.stockage = stockage;
        this.verificateur = verificateur;
        this.journal = journal;
        this.horloge = horloge;
    }

    /**
     * @throws QuestionIntrouvableException question inexistante, archivée ou d'un autre enseignant (404)
     * @throws QuizEnSeanceException        une séance du quiz est en cours (409)
     * @throws ContenuInvalideException     énoncé, élément ou liste refusé (422)
     * @throws MotifInvalideException       expression régulière qui ne compile pas (422)
     * @throws ImageIntrouvableException    image inexistante, d'un autre enseignant ou sans fichier (404)
     * @throws ImageDejaRattacheeException  image qui illustre une autre question (409)
     */
    @Transactional
    public ContenuDefini executer(DefinirContenuDto dto) {
        QuestionAEditer question = questions.trouverPourModification(dto.idQuestion(), dto.idEnseignant())
                .orElseThrow(QuestionIntrouvableException::new);
        question.verifierModifiable();

        ContenuQuestion contenu = ContenuQuestion.creer(dto.type(), dto.enonce(), dto.propositions(), dto.paires(),
                dto.motifs(), verificateur);
        Image image = dto.idImage() == null ? null
                : images.trouverPourRattachement(dto.idImage(), dto.idEnseignant())
                        .orElseThrow(ImageIntrouvableException::new);
        question.verifierImageRattachable(image);
        verifierImagesDesPropositions(question, contenu, dto);

        if (question.aDeja(contenu, dto.idImage())) {
            tracer(question.idQuestion(), null, contenu, question);
            return new ContenuDefini(questions.lire(question.idQuestion()), null, question.completude(), false);
        }
        if (question.estVerrouillee()) {
            return remplacerParUneCopie(question, contenu, image, dto.idEnseignant());
        }
        boolean pointsPartielsDesactives = question.definirContenu(contenu, image);
        questions.enregistrerContenu(question);
        tracer(question.idQuestion(), null, contenu, question);
        return new ContenuDefini(questions.lire(question.idQuestion()), null, question.completude(),
                pointsPartielsDesactives);
    }

    /**
     * Question déjà jouée : la copie reçoit le nouveau contenu et remplace l'ancienne, archivée avec ses réponses.
     * L'image de l'ancienne reste figée avec elle ; si la copie garde la même image, elle en reçoit sa propre copie.
     */
    private ContenuDefini remplacerParUneCopie(QuestionAEditer ancienne, ContenuQuestion contenu, Image image,
                                               Long idEnseignant) {
        Image imageDeLaCopie = image;
        if (image != null && image.idImage().equals(ancienne.idImage())) {
            imageDeLaCopie = copierImage(image, idEnseignant);
        }
        ContenuQuestion contenuDeLaCopie = copierImagesDesPropositions(ancienne, contenu, idEnseignant);
        QuestionAEditer copie = ancienne.dupliquer();
        boolean pointsPartielsDesactives = copie.definirContenu(contenuDeLaCopie, imageDeLaCopie);
        Long idCopie = questions.enregistrerCopie(ancienne, copie);
        tracer(idCopie, ancienne.idQuestion(), contenuDeLaCopie, copie);
        return new ContenuDefini(questions.lire(idCopie), ancienne.idQuestion(), copie.completude(),
                pointsPartielsDesactives);
    }

    /**
     * Images des propositions d'un QCM : chacune doit être à l'enseignant et libre, ou déjà celle de cette question
     * (ticket 145). Une image ne peut pas illustrer à la fois la question et une proposition.
     *
     * @throws ImageIntrouvableException   image inexistante, d'un autre enseignant ou sans fichier (404)
     * @throws ImageDejaRattacheeException image qui illustre une autre question (409)
     * @throws ContenuInvalideException    image déjà utilisée pour la question elle-même (422)
     */
    private void verifierImagesDesPropositions(QuestionAEditer question, ContenuQuestion contenu,
                                               DefinirContenuDto dto) {
        List<PropositionSaisie> propositions = propositionsDe(contenu);
        for (int i = 0; i < propositions.size(); i++) {
            Long idImage = propositions.get(i).idImage();
            if (idImage == null) {
                continue;
            }
            if (idImage.equals(dto.idImage())) {
                throw new ContenuInvalideException("propositions[" + i + "].idImage",
                        "Cette image illustre déjà la question.");
            }
            Image image = images.trouverPourRattachement(idImage, dto.idEnseignant())
                    .orElseThrow(ImageIntrouvableException::new);
            question.verifierImageRattachable(image);
        }
    }

    /**
     * La copie ne partage jamais un fichier avec l'ancienne question : chaque image de proposition qui était déjà
     * celle de l'ancienne reçoit sa propre copie.
     */
    private ContenuQuestion copierImagesDesPropositions(QuestionAEditer ancienne, ContenuQuestion contenu,
                                                        Long idEnseignant) {
        if (!(contenu instanceof ContenuQuestion.ContenuQcm qcm)) {
            return contenu;
        }
        Set<Long> figees = new HashSet<>();
        propositionsDe(ancienne.contenu()).forEach(p -> figees.add(p.idImage()));
        figees.add(ancienne.idImage());
        List<PropositionSaisie> propositions = qcm.propositions().stream().map(p -> {
            if (p.idImage() == null || !figees.contains(p.idImage())) {
                return p;
            }
            Image copie = copierImage(images.trouverPourRattachement(p.idImage(), idEnseignant)
                    .orElseThrow(ImageIntrouvableException::new), idEnseignant);
            return new PropositionSaisie(p.libelle(), p.estCorrecte(), copie.idImage());
        }).toList();
        return new ContenuQuestion.ContenuQcm(qcm.enonce(), propositions);
    }

    private static List<PropositionSaisie> propositionsDe(ContenuQuestion contenu) {
        return contenu instanceof ContenuQuestion.ContenuQcm qcm ? qcm.propositions() : List.of();
    }

    private Image copierImage(Image image, Long idEnseignant) {
        String chemin = "images/" + UUID.randomUUID() + extension(image.cheminStockage());
        stockage.copier(image.cheminStockage(), chemin);
        LocalDateTime maintenant = LocalDateTime.now(horloge).truncatedTo(ChronoUnit.MILLIS);
        return images.enregistrer(image.copie(chemin, maintenant));
    }

    private static String extension(String chemin) {
        int point = chemin.lastIndexOf('.');
        return point < 0 || point < chemin.lastIndexOf('/') ? "" : chemin.substring(point);
    }

    /** Aucune donnée personnelle ni texte saisi : des identifiants, le type et des nombres. */
    private void tracer(Long idQuestion, Long idQuestionRemplacee, ContenuQuestion contenu,
                        QuestionAEditer question) {
        Map<String, Object> champs = new LinkedHashMap<>();
        champs.put("idQuestion", idQuestion);
        champs.put("idQuestionRemplacee", idQuestionRemplacee);
        champs.put("type", contenu.type().name());
        champs.put("nbElements", contenu.nbElements());
        champs.put("complete", question.completude().complete());
        journal.evenement("contenu_question_defini", champs);
    }
}
