package fr.iutmontreuil.quizzard.features.quiz.application;

import org.springframework.stereotype.Service;

import fr.iutmontreuil.quizzard.features.quiz.domain.ContenuInvalideException;
import fr.iutmontreuil.quizzard.features.quiz.domain.ContenuQuestion;
import fr.iutmontreuil.quizzard.features.quiz.domain.MotifInvalideException;
import fr.iutmontreuil.quizzard.features.quiz.domain.MotifSaisi;
import fr.iutmontreuil.quizzard.features.seance.domain.Motif;
import fr.iutmontreuil.quizzard.features.seance.domain.TexteReponse;
import fr.iutmontreuil.quizzard.features.seance.domain.VerificateurMotif;

/**
 * UC4, « test d'un exemple » (élément 13 de E3) : dit si un motif accepte un exemple de réponse, avec le même moteur à
 * temps linéaire et la même normalisation que pendant la séance. Rien n'est écrit, rien n'est tracé.
 */
@Service
public class TesterMotifExempleUseCase {

    private final VerificateurMotif verificateur;

    public TesterMotifExempleUseCase(VerificateurMotif verificateur) {
        this.verificateur = verificateur;
    }

    /**
     * @return vrai si le motif accepte l'exemple normalisé
     * @throws ContenuInvalideException motif vide ou de plus de 500 caractères (422)
     * @throws MotifInvalideException   expression régulière qui ne compile pas (422)
     */
    public boolean executer(MotifSaisi motif, String exemple) {
        MotifSaisi controle = ContenuQuestion.controlerMotif(motif, "motif", verificateur);
        return verificateur.accepte(new Motif(controle.motif(), controle.modeMotif()),
                TexteReponse.normaliser(exemple));
    }
}
