package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

import fr.iutmontreuil.quizzard.features.quiz.application.dto.ContenuDefini;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.ContenuLu;
import fr.iutmontreuil.quizzard.features.quiz.domain.Image;

/** Conversion du résultat de l'UC4 en réponses JSON. */
final class ContenuQuestionMapper {

    private ContenuQuestionMapper() {
    }

    static ContenuQuestionResponse versReponse(ContenuDefini c) {
        ContenuLu lu = c.contenu();
        ContenuQuestionResponse.ImageApercu image = apercu(lu.image());
        return new ContenuQuestionResponse(lu.idQuestion(), c.idQuestionRemplacee(), lu.type(), lu.enonce(),
                lu.verrouillee(),
                lu.propositions().stream().map(p -> new ContenuQuestionResponse.Proposition(p.idProposition(),
                        p.libelle(), p.estCorrecte(), p.rang(), apercu(p.image()))).toList(),
                lu.paires().stream().map(p -> new ContenuQuestionResponse.Paire(p.idPaire(), p.elementGauche(),
                        p.elementDroit(), apercu(p.imageGauche()), apercu(p.imageDroite()))).toList(),
                lu.motifs().stream().map(m -> new ContenuQuestionResponse.Motif(m.idMotif(), m.motif(),
                        m.modeMotif())).toList(),
                image, c.completude().complete(), c.completude().manques(), c.pointsPartielsDesactives());
    }

    private static ContenuQuestionResponse.ImageApercu apercu(ContenuLu.ImageLue image) {
        return image == null ? null
                : new ContenuQuestionResponse.ImageApercu(image.idImage(), url(image.idImage()), image.largeur(),
                        image.hauteur());
    }

    static ImageResponse versReponse(Image image) {
        return new ImageResponse(image.idImage(), image.typeMime(), image.tailleOctets(), image.largeur(),
                image.hauteur(), url(image.idImage()));
    }

    static String url(Long idImage) {
        return "/api/images/" + idImage;
    }
}
