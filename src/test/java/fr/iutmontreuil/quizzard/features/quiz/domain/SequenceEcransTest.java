package fr.iutmontreuil.quizzard.features.quiz.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** Règles des écrans intermédiaires d'une question (UC14, tableau « Règles de valeur »). */
class SequenceEcransTest {

    private static EcranSaisi ecran(String type, int rang, int delai) {
        return new EcranSaisi(type, rang, delai, null);
    }

    private static EcranSaisi ecran(String type, int rang, int delai, Map<String, Object> parametres) {
        return new EcranSaisi(type, rang, delai, parametres);
    }

    private static void refuse(List<EcranSaisi> saisis, String champ) {
        assertThatThrownBy(() -> SequenceEcrans.de(saisis))
                .isInstanceOfSatisfying(EcransInvalidesException.class, e -> {
                    assertThat(e.champ()).isEqualTo(champ);
                    assertThat(e.code()).isEqualTo("ECRANS_INVALIDES");
                });
    }

    @Test
    void trois_ecrans_valides_sont_tries_par_rang_et_completes_par_les_valeurs_par_defaut() {
        SequenceEcrans sequence = SequenceEcrans.de(List.of(
                ecran("CLASSEMENT", 3, 10),
                ecran("BONNE_REPONSE", 1, 0),
                ecran("REPARTITION", 2, 4, Map.of("afficherPourcentages", false))));

        assertThat(sequence.ecrans()).extracting(EcranIntermediaire::type)
                .containsExactly(TypeEcran.BONNE_REPONSE, TypeEcran.REPARTITION, TypeEcran.CLASSEMENT);
        assertThat(sequence.ecrans().get(0).parametres()).isEmpty();
        assertThat(sequence.ecrans().get(1).parametres()).containsEntry("afficherPourcentages", false);
        assertThat(sequence.ecrans().get(2).parametres()).containsEntry("nbLignes", 5);
        assertThat(sequence.dernierDelaiSec()).isEqualTo(10);
    }

    @Test
    void aucun_ecran_est_accepte() {
        assertThat(SequenceEcrans.de(List.of())).isEqualTo(SequenceEcrans.VIDE);
        assertThat(SequenceEcrans.de(null).dernierDelaiSec()).isZero();
    }

    @Test
    void plus_de_trois_ecrans_sont_refuses() {
        refuse(List.of(ecran("BONNE_REPONSE", 1, 0), ecran("REPARTITION", 2, 3), ecran("CLASSEMENT", 3, 6),
                ecran("CLASSEMENT", 4, 9)), "ecrans");
    }

    @Test
    void un_type_inconnu_ou_absent_est_refuse() {
        refuse(List.of(ecran("PODIUM", 1, 0)), "ecrans[0].typeEcran");
        refuse(List.of(ecran("BONNE_REPONSE", 1, 0), new EcranSaisi(null, 2, 3, null)), "ecrans[1].typeEcran");
    }

    @Test
    void un_ecran_en_double_est_refuse() {
        refuse(List.of(ecran("REPARTITION", 1, 0), ecran("REPARTITION", 2, 3)), "ecrans[1].typeEcran");
    }

    @Test
    void les_rangs_vont_de_1_a_n_sans_trou_ni_doublon() {
        refuse(List.of(ecran("BONNE_REPONSE", 0, 0)), "ecrans[0].rang");
        refuse(List.of(ecran("BONNE_REPONSE", 1, 0), ecran("REPARTITION", 3, 3)), "ecrans[1].rang");
        refuse(List.of(ecran("BONNE_REPONSE", 1, 0), ecran("REPARTITION", 1, 3)), "ecrans[1].rang");
    }

    @Test
    void le_delai_va_de_0_a_30_s_et_augmente_avec_le_rang() {
        refuse(List.of(ecran("BONNE_REPONSE", 1, -1)), "ecrans[0].delaiApresClotureSec");
        refuse(List.of(ecran("BONNE_REPONSE", 1, 31)), "ecrans[0].delaiApresClotureSec");
        refuse(List.of(ecran("REPARTITION", 2, 5), ecran("BONNE_REPONSE", 1, 5)), "ecrans[0].delaiApresClotureSec");
        refuse(List.of(ecran("BONNE_REPONSE", 1, 8), ecran("REPARTITION", 2, 3)), "ecrans[1].delaiApresClotureSec");
        assertThat(SequenceEcrans.de(List.of(ecran("BONNE_REPONSE", 1, 30))).dernierDelaiSec()).isEqualTo(30);
    }

    @Test
    void le_classement_affiche_de_3_a_10_lignes_entieres() {
        assertThat(SequenceEcrans.de(List.of(ecran("CLASSEMENT", 1, 0, Map.of("nbLignes", 10)))).ecrans()
                .getFirst().parametres()).containsEntry("nbLignes", 10);
        refuse(List.of(ecran("CLASSEMENT", 1, 0, Map.of("nbLignes", 2))), "ecrans[0].parametres.nbLignes");
        refuse(List.of(ecran("CLASSEMENT", 1, 0, Map.of("nbLignes", 11))), "ecrans[0].parametres.nbLignes");
        refuse(List.of(ecran("CLASSEMENT", 1, 0, Map.of("nbLignes", 5.5))), "ecrans[0].parametres.nbLignes");
        refuse(List.of(ecran("CLASSEMENT", 1, 0, Map.of("nbLignes", "5"))), "ecrans[0].parametres.nbLignes");
    }

    @Test
    void les_parametres_non_prevus_pour_le_type_sont_refuses_sans_recopier_la_cle() {
        refuse(List.of(ecran("BONNE_REPONSE", 1, 0, Map.of("nbLignes", 5))), "ecrans[0].parametres");
        refuse(List.of(ecran("REPARTITION", 1, 0, Map.of("<script>", true))), "ecrans[0].parametres");
        refuse(List.of(ecran("REPARTITION", 1, 0, Map.of("afficherPourcentages", "oui"))),
                "ecrans[0].parametres.afficherPourcentages");
        Map<String, Object> nul = new HashMap<>();
        nul.put("afficherPourcentages", null);
        refuse(List.of(ecran("REPARTITION", 1, 0, nul)), "ecrans[0].parametres.afficherPourcentages");
    }

    @Test
    void un_ecran_nul_est_refuse() {
        List<EcranSaisi> saisis = new ArrayList<>();
        saisis.add(null);
        refuse(saisis, "ecrans[0]");
    }

    @Test
    void la_sequence_par_defaut_montre_la_bonne_reponse_puis_la_repartition_3_s_apres() {
        assertThat(SequenceEcrans.PAR_DEFAUT.ecrans())
                .extracting(EcranIntermediaire::type, EcranIntermediaire::rang,
                        EcranIntermediaire::delaiApresClotureSec)
                .containsExactly(tuple(TypeEcran.BONNE_REPONSE, 1, 0),
                        tuple(TypeEcran.REPARTITION, 2, 3));
    }

    @Test
    void deux_saisies_identiques_donnent_des_sequences_egales() {
        List<EcranSaisi> saisis = List.of(ecran("BONNE_REPONSE", 1, 0), ecran("CLASSEMENT", 2, 5,
                Map.of("nbLignes", 5)));
        assertThat(SequenceEcrans.de(saisis)).isEqualTo(SequenceEcrans.de(saisis));
        assertThat(SequenceEcrans.de(saisis)).isEqualTo(new SequenceEcrans(List.of(
                new EcranIntermediaire(TypeEcran.CLASSEMENT, 2, 5, Map.of("nbLignes", 5)),
                new EcranIntermediaire(TypeEcran.BONNE_REPONSE, 1, 0, Map.of()))));
    }
}
