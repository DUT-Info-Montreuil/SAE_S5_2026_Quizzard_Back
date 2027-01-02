package fr.iutmontreuil.quizzard.features.resultat.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import fr.iutmontreuil.quizzard.features.resultat.domain.ResultatParticipant.PointsQuestion;
import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;
import fr.iutmontreuil.quizzard.features.seance.domain.TypeQuestion;

/** Mise en forme du fichier CSV (UC18), sans base ; les deux premiers tests reprennent les exemples du dossier. */
class ExportCsvTest {

    private static final LocalDateTime CLOTURE = LocalDateTime.of(2026, 10, 6, 10, 15);

    private static ExportCsv exporter(String titre, boolean estNote, int aExaminer, List<String> enonces,
                                      ResultatParticipant... participants) {
        List<ResultatQuestion> questions = IntStream.range(0, enonces.size())
                .mapToObj(i -> new ResultatQuestion(i + 1L, i + 1, enonces.get(i), TypeQuestion.QCM, null, null,
                        List.of()))
                .toList();
        return ExportCsv.de(new ResultatsSeance(
                new SeanceConsultee(1L, 10L, titre, CLOTURE, estNote, EtatSession.CLOTUREE),
                new ResultatSession(questions, List.of(participants), new ResultatSession.Synthese(null, null, null),
                        aExaminer)));
    }

    private static ResultatParticipant participant(int rang, String pseudonyme, IdentiteEtudiant identite,
                                                   boolean verifiee, int total, Integer... points) {
        return new ResultatParticipant(rang, (long) rang, pseudonyme, identite, verifiee,
                Arrays.stream(points).map(p -> new PointsQuestion(1L, p)).toList(), total);
    }

    /** Deuxième ligne du fichier d'un quiz noté sans question, pour un seul participant. */
    private static String ligneNotee(String pseudonyme, IdentiteEtudiant identite) {
        return exporter("Quiz", true, 0, List.of(), participant(1, pseudonyme, identite, false, 0))
                .contenu().split("\r\n", 2)[1];
    }

    private static String titreQuestion(String enonce) {
        String entete = exporter("Quiz", false, 0, List.of(enonce)).contenu();
        return entete.substring("Rang;Pseudo;".length(), entete.length() - ";Total\r\n".length());
    }

    @Test
    void un_quiz_note_a_les_colonnes_d_identite() {
        ExportCsv export = exporter("Quiz 1", true, 0,
                List.of("Quelle structure garantit un accès en O(1) ?", "Expliquez le polymorphisme"),
                participant(1, "Capybara", new IdentiteEtudiant("Camille", "Martin", "cmartin"), true, 1900, 1000, 900),
                participant(2, "NullPointer", new IdentiteEtudiant("Sarah", "Leroy", "sleroy"), false, 760, 760, 0));

        assertThat(export.nomFichier()).isEqualTo("resultats-quiz-1-2026-10-06.csv");
        assertThat(export.contenu()).isEqualTo("""
                Rang;Nom;Prénom;Identifiant;Identité vérifiée;Pseudo;Q1 - Quelle structure garantit un accès en O(1) ?;\
                Q2 - Expliquez le polymorphisme;Total
                1;Martin;Camille;cmartin;oui;Capybara;1000;900;1900
                2;Leroy;Sarah;sleroy;non;NullPointer;760;0;760
                """.replace("\n", "\r\n"));
    }

    @Test
    void un_quiz_non_note_n_a_aucune_colonne_d_identite() {
        ExportCsv export = exporter("Quiz 2", false, 0,
                List.of("Quel port pour HTTP ?", "Citez un protocole de transport"),
                participant(1, "Alice", null, true, 1820, 1000, 820), participant(2, "Bob", null, true, 640, 640, 0));

        assertThat(export.contenu()).isEqualTo("""
                Rang;Pseudo;Q1 - Quel port pour HTTP ?;Q2 - Citez un protocole de transport;Total
                1;Alice;1000;820;1820
                2;Bob;640;0;640
                """.replace("\n", "\r\n"));
    }

    @Test
    void sans_participant_le_fichier_est_reduit_a_l_en_tete() {
        assertThat(exporter("Quiz", false, 0, List.of("Prêt ?")).contenu())
                .isEqualTo("Rang;Pseudo;Q1 - Prêt ?;Total\r\n");
    }

    @Test
    void une_identite_inconnue_laisse_ses_colonnes_vides() {
        assertThat(ligneNotee("Renard", new IdentiteEtudiant(null, null, null))).isEqualTo("1;;;;non;Renard;0\r\n");
        assertThat(ligneNotee("Renard", null)).isEqualTo("1;;;;non;Renard;0\r\n");
    }

    @Test
    void les_octets_sont_en_utf_8_precedes_du_bom() {
        byte[] octets = exporter("Quiz", false, 0, List.of("Été ?")).octets();

        assertThat(octets).startsWith(0xEF, 0xBB, 0xBF);
        assertThat(new String(octets, 3, octets.length - 3, StandardCharsets.UTF_8))
                .isEqualTo("Rang;Pseudo;Q1 - Été ?;Total\r\n");
    }

    @Test
    void un_point_virgule_un_guillemet_ou_un_retour_a_la_ligne_met_la_valeur_entre_guillemets() {
        assertThat(ligneNotee("P", new IdentiteEtudiant("Jo \"Jojo\"", "Le;Roux", "a\nb")))
                .isEqualTo("1;\"Le;Roux\";\"Jo \"\"Jojo\"\"\";\"a\nb\";non;P;0\r\n");
        assertThat(titreQuestion("Que vaut \"a;b\" ?")).isEqualTo("\"Q1 - Que vaut \"\"a;b\"\" ?\"");
    }

    @ParameterizedTest
    @ValueSource(strings = {"=1+1", "+33", "-2", "@SUM(A1)", "\tx"})
    void une_valeur_lisible_comme_une_formule_est_precedee_d_une_apostrophe(String valeur) {
        assertThat(ligneNotee(valeur, new IdentiteEtudiant(valeur, valeur, valeur)))
                .isEqualTo("1;'%1$s;'%1$s;'%1$s;non;'%1$s;0\r\n".formatted(valeur));
    }

    @Test
    void une_formule_a_proteger_recoit_l_apostrophe_a_l_interieur_des_guillemets() {
        assertThat(ligneNotee("P", new IdentiteEtudiant(null, "=LIEN(\"x\";\"y\")", "\rz")))
                .isEqualTo("1;\"'=LIEN(\"\"x\"\";\"\"y\"\")\";;\"'\rz\";non;P;0\r\n");
    }

    @Test
    void un_enonce_de_plus_de_60_caracteres_est_coupe_et_termine_par_des_points_de_suspension() {
        assertThat(titreQuestion("a".repeat(60))).isEqualTo("Q1 - " + "a".repeat(60));
        assertThat(titreQuestion("a".repeat(61))).isEqualTo("Q1 - " + "a".repeat(60) + "…");
        // Un émoji compte pour un caractère et n'est jamais coupé en deux.
        assertThat(titreQuestion("a".repeat(59) + "🎓🎓")).isEqualTo("Q1 - " + "a".repeat(59) + "🎓…");
    }

    @Test
    void les_retours_a_la_ligne_d_un_enonce_deviennent_des_espaces() {
        assertThat(titreQuestion("Ligne 1\r\nLigne 2\nLigne 3")).isEqualTo("Q1 - Ligne 1 Ligne 2 Ligne 3");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Quiz 1                    | resultats-quiz-1-2026-10-06.csv",
            "  Évaluation n°2 : Réseaux ! | resultats-evaluation-n-2-reseaux-2026-10-06.csv",
            "../etc/passwd             | resultats-etc-passwd-2026-10-06.csv",
            "???                       | resultats-2026-10-06.csv"})
    void le_nom_du_fichier_n_a_que_des_lettres_sans_accent_des_chiffres_et_des_tirets(String titre, String attendu) {
        assertThat(exporter(titre, false, 0, List.of()).nomFichier()).isEqualTo(attendu);
    }

    @Test
    void seul_un_quiz_note_avec_des_reponses_a_examiner_est_provisoire() {
        assertThat(exporter("Quiz", true, 2, List.of()).nomFichier())
                .isEqualTo("resultats-quiz-2026-10-06-provisoire.csv");
        assertThat(exporter("Quiz", true, 0, List.of()).nomFichier()).isEqualTo("resultats-quiz-2026-10-06.csv");
        assertThat(exporter("Quiz", false, 2, List.of()).nomFichier()).isEqualTo("resultats-quiz-2026-10-06.csv");
    }

    @Test
    void le_contenu_n_apparait_jamais_dans_un_log() {
        assertThat(exporter("Quiz", false, 0, List.of(), participant(1, "Alice", null, true, 0)).toString())
                .doesNotContain("Alice");
    }
}
