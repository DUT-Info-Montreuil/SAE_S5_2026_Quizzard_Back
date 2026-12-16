package fr.iutmontreuil.quizzard.features.quiz.infrastructure.web;

import java.util.List;

import fr.iutmontreuil.quizzard.features.quiz.application.dto.ConfigurerDerouleDto.EcransQuestion;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.DerouleConfigure;
import fr.iutmontreuil.quizzard.features.quiz.domain.Deroule;
import fr.iutmontreuil.quizzard.features.quiz.domain.EcranSaisi;
import fr.iutmontreuil.quizzard.features.quiz.infrastructure.web.ConfigurerDerouleRequete.EcransQuestionRequete;
import fr.iutmontreuil.quizzard.features.quiz.infrastructure.web.DerouleResponse.EcranResponse;
import fr.iutmontreuil.quizzard.features.quiz.infrastructure.web.DerouleResponse.EcransQuestionResponse;

/** Conversions de l'UC14 entre le JSON et les objets du cas d'usage. */
final class DerouleMapper {

    private DerouleMapper() {
    }

    static List<EcransQuestion> versEcrans(List<EcransQuestionRequete> requetes) {
        if (requetes == null) {
            return List.of();
        }
        return requetes.stream()
                .map(q -> new EcransQuestion(q.idQuestion(), q.ecrans().stream()
                        .map(e -> new EcranSaisi(e.typeEcran(), e.rang(), e.delaiApresClotureSec(), e.parametres()))
                        .toList()))
                .toList();
    }

    static DerouleResponse versReponse(DerouleConfigure d) {
        Deroule deroule = d.deroule();
        List<EcransQuestionResponse> ecrans = d.ecransParQuestion().entrySet().stream()
                .map(q -> new EcransQuestionResponse(q.getKey(), q.getValue().ecrans().stream()
                        .map(e -> new EcranResponse(e.type().name(), e.rang(), e.delaiApresClotureSec(),
                                e.parametres()))
                        .toList()))
                .toList();
        return new DerouleResponse(d.idQuiz(), deroule.estNote(), deroule.passage().automatique(),
                deroule.passage().delaiSec(), deroule.affichageCours().name(), ecrans, d.modeModifie(),
                d.modifiable());
    }
}
