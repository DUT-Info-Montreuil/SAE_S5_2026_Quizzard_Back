package fr.iutmontreuil.quizzard.features.seance.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class CookieAppareilTest {

    private static final UUID APPAREIL = UUID.randomUUID();

    @Test
    void l_identifiant_recu_est_repris() {
        assertThat(CookieAppareil.lire(APPAREIL.toString())).isEqualTo(APPAREIL);
    }

    @Test
    void un_cookie_absent_ou_illisible_donne_un_nouvel_appareil() {
        assertThat(CookieAppareil.lire(null)).isNotNull().isNotEqualTo(CookieAppareil.lire(null));
        assertThat(CookieAppareil.lire("pas-un-uuid")).isNotNull();
    }

    @Test
    void le_cookie_est_illisible_en_javascript_dure_un_jour_et_n_est_secure_qu_en_https() {
        assertThat(CookieAppareil.ecrire(APPAREIL, true))
                .startsWith("quizzard_appareil=" + APPAREIL)
                .contains("; Path=/api/public/sessions", "; Max-Age=86400", "; Secure", "; HttpOnly", "; SameSite=Lax");
        assertThat(CookieAppareil.ecrire(APPAREIL, false)).doesNotContain("Secure");
    }
}
