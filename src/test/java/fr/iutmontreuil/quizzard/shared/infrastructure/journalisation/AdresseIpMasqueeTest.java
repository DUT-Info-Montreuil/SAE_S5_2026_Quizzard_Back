package fr.iutmontreuil.quizzard.shared.infrastructure.journalisation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** QUIZZARD-83 : l'adresse IP journalisée ne désigne qu'un réseau, jamais un poste. */
class AdresseIpMasqueeTest {

    @ParameterizedTest
    @CsvSource({
            "192.168.1.42, 192.168.1.0",
            "10.0.0.1, 10.0.0.0",
            "127.0.0.1, 127.0.0.0",
            "2001:db8:abcd:12:34:56:78:9a, 2001:db8:abcd:0:0:0:0:0",
            "0:0:0:0:0:0:0:1, 0:0:0:0:0:0:0:0",
            "::ffff:192.168.1.42, 192.168.1.0"
    })
    void le_dernier_octet_d_une_ipv4_et_la_fin_d_une_ipv6_sont_effaces(String adresse, String attendue) {
        assertThat(AdresseIpMasquee.masquer(adresse)).isEqualTo(attendue);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "pas-une-ip", "intranet.iut.fr", "999.1.1.1"})
    void une_adresse_absente_ou_illisible_n_est_pas_journalisee(String adresse) {
        assertThat(AdresseIpMasquee.masquer(adresse)).isNull();
    }
}
