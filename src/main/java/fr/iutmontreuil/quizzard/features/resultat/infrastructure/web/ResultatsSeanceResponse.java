package fr.iutmontreuil.quizzard.features.resultat.infrastructure.web;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import fr.iutmontreuil.quizzard.features.resultat.domain.ResultatSession;
import fr.iutmontreuil.quizzard.features.resultat.domain.ResultatsSeance;
import fr.iutmontreuil.quizzard.features.resultat.domain.SeanceConsultee;
import fr.iutmontreuil.quizzard.features.seance.domain.TypeQuestion;

/**
 * Résultats détaillés d'une séance terminée (UC17, E10 éléments 2 et 3 et cartes de synthèse). Les dates portent leur
 * décalage horaire ; une valeur sans objet (aucune réponse, aucun participant) est {@code null}.
 *
 * @param nbReponsesAExaminer réponses libres pas encore corrigées : un quiz noté ne doit pas servir à l'évaluation
 *                            avant zéro
 */
record ResultatsSeanceResponse(Long idSession, String titreQuiz, OffsetDateTime dateCloture, boolean estNote,
                               int nbQuestions, int nbParticipants, int nbReponsesAExaminer, SyntheseResponse synthese,
                               List<QuestionResponse> questions, List<ParticipantResponse> participants) {

    record SyntheseResponse(Double reussiteMoyenne, Long scoreMoyen, Long tempsMoyenMs) {
    }

    /** @param tauxReussite entre 0 et 1 */
    record QuestionResponse(Long idQuestion, int position, String enonce, TypeQuestion type, Double tauxReussite,
                            Long tempsMoyenMs, List<RepartitionResponse> repartition) {
    }

    /** @param image image de la proposition d'un QCM (ticket 145), absente sinon */
    record RepartitionResponse(String cle, String libelle, int nombre,
                               @JsonInclude(JsonInclude.Include.NON_NULL) ImageResponse image) {
    }

    /** @param url route de l'enseignant qui sert le fichier */
    record ImageResponse(Long idImage, String url, int largeur, int hauteur) {
    }

    /** @param identite présente seulement pour un quiz noté */
    record ParticipantResponse(int rang, Long idParticipant, String pseudonyme,
                               @JsonInclude(JsonInclude.Include.NON_NULL) String identite,
                               boolean identiteVerifiee, List<PointsResponse> points, int total) {
    }

    /** @param points 0 si le participant n'a pas répondu */
    record PointsResponse(Long idQuestion, int points) {
    }

    static ResultatsSeanceResponse de(ResultatsSeance r, ZoneId fuseau) {
        SeanceConsultee s = r.seance();
        ResultatSession res = r.resultat();
        return new ResultatsSeanceResponse(s.idSession(), s.titreQuiz(), avecDecalage(s.dateCloture(), fuseau),
                s.estNote(), res.questions().size(), res.participants().size(), res.nbReponsesAExaminer(),
                new SyntheseResponse(res.synthese().reussiteMoyenne(), res.synthese().scoreMoyen(),
                        res.synthese().tempsMoyenMs()),
                res.questions().stream()
                        .map(q -> new QuestionResponse(q.idQuestion(), q.position(), q.enonce(), q.type(),
                                q.tauxReussite(), q.tempsMoyenMs(), q.repartition().stream()
                                .map(c -> new RepartitionResponse(c.cle(), c.libelle(), c.nombre(),
                                        c.image() == null ? null : new ImageResponse(c.image().idImage(),
                                                "/api/images/" + c.image().idImage(), c.image().largeur(),
                                                c.image().hauteur())))
                                .toList()))
                        .toList(),
                res.participants().stream()
                        .map(p -> new ParticipantResponse(p.rang(), p.idParticipant(), p.pseudonyme(),
                                p.identite() == null ? null : p.identite().libelle(), p.identiteVerifiee(),
                                p.points().stream()
                                        .map(q -> new PointsResponse(q.idQuestion(), q.points()))
                                        .toList(), p.total()))
                        .toList());
    }

    /** Date locale du serveur avec son décalage ({@code 2026-10-06T10:15:00+02:00}), comme les routes de séance. */
    static OffsetDateTime avecDecalage(LocalDateTime date, ZoneId fuseau) {
        return date == null ? null : date.atZone(fuseau).toOffsetDateTime();
    }
}
