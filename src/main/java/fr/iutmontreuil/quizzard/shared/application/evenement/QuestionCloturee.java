package fr.iutmontreuil.quizzard.shared.application.evenement;

/**
 * Une question d'une séance vient d'être close (cas « Lancer un quiz en séance », à l'échéance ou sur « Clore »).
 * Publié dans la transaction de clôture ; les écouteurs le reçoivent une fois cette transaction validée, quand
 * aucune réponse ne peut plus arriver. Placé dans {@code shared} pour que la feature {@code classement} ne connaisse
 * jamais le code de la feature {@code seance} (dossier de conception, UC12).
 *
 * @param codeAcces code d'accès de la séance, secret tant qu'elle dure : jamais dans un log
 * @param position  rang de la question close dans la séance (1 pour la première)
 */
public record QuestionCloturee(Long idSession, String codeAcces, Long idQuestion, int position) {

    @Override
    public String toString() {
        // Jamais le code d'accès dans un log.
        return "QuestionCloturee[idSession=" + idSession + ", idQuestion=" + idQuestion + ", position=" + position
                + "]";
    }
}
