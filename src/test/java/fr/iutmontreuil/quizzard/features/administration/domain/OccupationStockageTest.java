package fr.iutmontreuil.quizzard.features.administration.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class OccupationStockageTest {

    @ParameterizedTest
    @CsvSource({"799, false", "800, true", "801, true"})
    void l_alerte_commence_au_seuil(long utilise, boolean alerte) {
        assertThat(new OccupationStockage(1000, utilise, 0, 0, new SeuilAlerte(80)).alerte()).isEqualTo(alerte);
    }

    @Test
    void un_disque_reseau_immense_ne_fausse_pas_le_calcul() {
        assertThat(new OccupationStockage(Long.MAX_VALUE, Long.MAX_VALUE / 2, 0, 0, new SeuilAlerte(80)).alerte())
                .isFalse();
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 101})
    void un_seuil_hors_de_1_a_100_est_refuse(int pourcentage) {
        assertThatThrownBy(() -> new SeuilAlerte(pourcentage)).isInstanceOf(IllegalArgumentException.class);
    }
}
