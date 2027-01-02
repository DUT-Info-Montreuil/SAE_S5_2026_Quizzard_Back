package fr.iutmontreuil.quizzard.features.seance.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.iutmontreuil.quizzard.features.seance.application.DoublesSeance.DiffuseurEnregistreur;
import fr.iutmontreuil.quizzard.features.seance.application.DoublesSeance.GenerateurFixe;
import fr.iutmontreuil.quizzard.features.seance.application.DoublesSeance.JournalEnregistreur;
import fr.iutmontreuil.quizzard.features.seance.application.DoublesSeance.LimiteurEnregistreur;
import fr.iutmontreuil.quizzard.features.seance.application.DoublesSeance.ParticipantsEnMemoire;
import fr.iutmontreuil.quizzard.features.seance.application.DoublesSeance.SessionsEnMemoire;
import fr.iutmontreuil.quizzard.features.seance.application.dto.AuthentifierEtudiantDto;
import fr.iutmontreuil.quizzard.features.seance.application.dto.CompteAnnuaire;
import fr.iutmontreuil.quizzard.features.seance.application.dto.EntrerNonVerifieDto;
import fr.iutmontreuil.quizzard.features.seance.application.dto.ParticipantRejoint;
import fr.iutmontreuil.quizzard.features.seance.application.port.AnnuaireInjoignableException;
import fr.iutmontreuil.quizzard.features.seance.application.port.AnnuaireLdap;
import fr.iutmontreuil.quizzard.features.seance.application.port.LimiteurTentatives;
import fr.iutmontreuil.quizzard.features.seance.domain.CompteInutileException;
import fr.iutmontreuil.quizzard.features.seance.domain.ConnexionIutRequiseException;
import fr.iutmontreuil.quizzard.features.seance.domain.EtatSession;
import fr.iutmontreuil.quizzard.features.seance.domain.IdentifiantDejaPresentException;
import fr.iutmontreuil.quizzard.features.seance.domain.IdentifiantIut;
import fr.iutmontreuil.quizzard.features.seance.domain.IdentifiantsRefusesException;
import fr.iutmontreuil.quizzard.features.seance.domain.IdentiteInvalideException;
import fr.iutmontreuil.quizzard.features.seance.domain.ParticipantEntrant;
import fr.iutmontreuil.quizzard.features.seance.domain.PseudonymeDejaPrisException;
import fr.iutmontreuil.quizzard.features.seance.domain.PseudonymeInvalideException;
import fr.iutmontreuil.quizzard.features.seance.domain.SessionCloseException;
import fr.iutmontreuil.quizzard.features.seance.domain.SessionIntrouvableException;
import fr.iutmontreuil.quizzard.features.seance.domain.SessionQuiz;
import fr.iutmontreuil.quizzard.features.seance.domain.TropDEntreesException;
import fr.iutmontreuil.quizzard.features.seance.domain.TropDeTentativesException;

/** UC15 : connexion avec le compte de l'IUT et entrée de secours, sans Spring, ni base, ni annuaire. */
class EntreeQuizNoteUseCaseTest {

    private static final String CODE = "code-de-la-seance";
    private static final Long ID_SESSION = 5L;
    private static final UUID APPAREIL = UUID.randomUUID();
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2027-01-04T09:00:00Z"), ZoneId.of("Europe/Paris"));

    private final SessionsEnMemoire sessions = new SessionsEnMemoire();
    private final ParticipantsEnMemoire participants = new ParticipantsEnMemoire();
    private final DiffuseurEnregistreur diffuseur = new DiffuseurEnregistreur();
    private final JournalEnregistreur journal = new JournalEnregistreur();
    private final Annuaire annuaire = new Annuaire();
    private final Limiteur limiteur = new Limiteur();
    private final LimiteurEnregistreur entrees = new LimiteurEnregistreur();
    private final EnregistrementEntreeNotee enregistrement = new EnregistrementEntreeNotee(sessions, participants,
            entrees, new GenerateurFixe(), diffuseur, journal, HORLOGE);
    private final AuthentifierEtudiantUseCase authentifier = new AuthentifierEtudiantUseCase(sessions, limiteur,
            annuaire, enregistrement, journal);
    private final EntrerNonVerifieUseCase entrerNonVerifie = new EntrerNonVerifieUseCase(sessions, annuaire,
            enregistrement, journal);

    @BeforeEach
    void preparer() {
        seance(EtatSession.EN_COURS, true, false);
    }

    // ---- Connexion avec le compte de l'IUT ----

    @Test
    void un_etudiant_se_connecte_et_recoit_un_jeton() {
        ParticipantRejoint resultat = connecter(" ADupont ", "Capybara");

        assertThat(resultat.jeton()).isEqualTo(GenerateurFixe.VALEUR);
        assertThat(resultat.pseudonyme()).isEqualTo("Capybara");
        ParticipantEntrant participant = participants.enregistres.getFirst();
        assertThat(participant.identite().identifiant()).isEqualTo(IdentifiantIut.de("adupont"));
        assertThat(participant.identite().nom()).isEqualTo("Dupont");
        assertThat(participant.identiteVerifiee()).isTrue();
        assertThat(participant.empreinteJeton()).isEqualTo(GenerateurFixe.EMPREINTE);
        assertThat(diffuseur.envois).containsExactly(new DiffuseurEnregistreur.Envoi(CODE, 1));
        assertThat(limiteur.appels).containsExactly("verifier", "succes");
    }

    @Test
    void l_entree_est_une_action_sensible_dont_l_identifiant_est_seulement_l_acteur() {
        ParticipantRejoint resultat = connecter("adupont", null);

        assertThat(journal.acteurs).containsExactly("adupont");
        JournalEnregistreur.Ligne ligne = journal.actionsSensibles.getFirst();
        assertThat(ligne.nom()).isEqualTo("etudiant_connecte");
        assertThat(ligne.champs()).containsOnly(Map.entry("cible", ID_SESSION),
                Map.entry("idParticipant", resultat.idParticipant()), Map.entry("reprise", false));
    }

    @Test
    void sans_pseudonyme_le_serveur_donne_le_premier_nom_joueur_libre() {
        participants.avecPseudonyme(ID_SESSION, "Joueur1");

        assertThat(connecter("adupont", "  ").pseudonyme()).isEqualTo("Joueur2");
    }

    @Test
    void le_meme_compte_reprend_sa_place_avec_un_nouveau_jeton_et_son_ancien_pseudonyme() {
        ParticipantRejoint premier = connecter("adupont", "Capybara");
        diffuseur.envois.clear();

        ParticipantRejoint second = connecter("ADUPONT", "Autre");

        assertThat(second.idParticipant()).isEqualTo(premier.idParticipant());
        assertThat(second.pseudonyme()).isEqualTo("Capybara");
        assertThat(participants.enregistres).hasSize(1);
        assertThat(diffuseur.envois).isEmpty();
        assertThat(journal.actionsSensibles.getLast().champs()).containsEntry("reprise", true);
    }

    @Test
    void un_appareil_qui_a_atteint_la_limite_est_refuse_mais_un_compte_deja_entre_reprend_sa_place() {
        connecter("adupont", "Capybara");
        assertThat(entrees.comptes).containsExactly(APPAREIL);
        entrees.bloque = true;

        assertThat(connecter("adupont", null).pseudonyme()).isEqualTo("Capybara");
        annuaire.compte = new CompteAnnuaire(IdentifiantIut.de("bmartin"), "Martin", "Bob", true);
        assertThatThrownBy(() -> connecter("bmartin", null)).isInstanceOf(TropDEntreesException.class);

        assertThat(participants.enregistres).hasSize(1);
        refusTrace("connexion_refusee_appareil");
    }

    @Test
    void un_pseudonyme_deja_pris_est_refuse_avec_une_proposition() {
        participants.avecPseudonyme(ID_SESSION, "Capybara");

        assertThatThrownBy(() -> connecter("adupont", "Capybara")).isInstanceOfSatisfying(
                PseudonymeDejaPrisException.class, e -> assertThat(e.suggestion()).isEqualTo("Capybara2"));
        refusTrace("connexion_refusee_pseudonyme_pris");
    }

    @Test
    void un_compte_inconnu_ou_un_mot_de_passe_faux_compte_comme_un_echec() {
        annuaire.compte = null;

        assertThatThrownBy(() -> connecter("adupont", null)).isInstanceOf(IdentifiantsRefusesException.class);
        assertThat(limiteur.appels).containsExactly("verifier", "echec");
        refusTrace("connexion_refusee_identifiants");
    }

    @Test
    void un_compte_sans_role_etudiant_recoit_le_meme_refus_et_compte_aussi_comme_un_echec() {
        annuaire.compte = new CompteAnnuaire(IdentifiantIut.de("prof"), "Prof", null, false);

        assertThatThrownBy(() -> connecter("prof", null)).isInstanceOf(IdentifiantsRefusesException.class)
                .hasMessage(new IdentifiantsRefusesException().getMessage());
        assertThat(limiteur.appels).containsExactly("verifier", "echec");
        refusTrace("connexion_refusee_role");
    }

    @Test
    void un_identifiant_bloque_n_atteint_pas_l_annuaire() {
        limiteur.bloque = true;

        assertThatThrownBy(() -> connecter("adupont", null)).isInstanceOf(TropDeTentativesException.class);
        assertThat(annuaire.appels).isZero();
        refusTrace("connexion_refusee_trop_de_tentatives");
    }

    @Test
    void un_annuaire_injoignable_ne_compte_pas_comme_un_echec() {
        annuaire.enPanne = true;

        assertThatThrownBy(() -> connecter("adupont", null)).isInstanceOfSatisfying(
                ConnexionIutImpossibleException.class,
                e -> assertThat(e.code()).isEqualTo("ANNUAIRE_INDISPONIBLE"));
        assertThat(limiteur.appels).containsExactly("verifier", "annuler");
        refusTrace("connexion_refusee_annuaire_indisponible");
    }

    @Test
    void un_annuaire_injoignable_renvoie_vers_le_formulaire_de_secours_si_l_enseignant_l_autorise() {
        seance(EtatSession.EN_COURS, true, true);
        annuaire.enPanne = true;

        assertThatThrownBy(() -> connecter("adupont", null)).isInstanceOfSatisfying(
                ConnexionIutImpossibleException.class, e -> {
                    assertThat(e.code()).isEqualTo("ENTREE_NON_VERIFIEE");
                    assertThat(e).hasMessage(
                            "L'annuaire de l'IUT ne répond pas. Entre avec ton nom et ton identifiant.");
                });
    }

    @Test
    void les_controles_de_la_seance_et_des_saisies_passent_avant_l_annuaire() {
        assertThatThrownBy(() -> connecter("a dupont", null)).isInstanceOf(IdentiteInvalideException.class);
        assertThatThrownBy(() -> connecter("adupont", "12345")).isInstanceOf(PseudonymeInvalideException.class);
        assertThatThrownBy(() -> authentifier.executer(
                new AuthentifierEtudiantDto("inconnu", "adupont", "secret", null, APPAREIL)))
                .isInstanceOf(SessionIntrouvableException.class);
        seance(EtatSession.CLOTUREE, true, false);
        assertThatThrownBy(() -> connecter("adupont", null)).isInstanceOf(SessionCloseException.class);
        seance(EtatSession.EN_COURS, false, false);
        assertThatThrownBy(() -> connecter("adupont", null)).isInstanceOf(CompteInutileException.class);

        assertThat(annuaire.appels).isZero();
        assertThat(limiteur.appels).isEmpty();
    }

    @Test
    void une_seance_close_pendant_l_appel_a_l_annuaire_refuse_l_entree() {
        annuaire.pendantLAppel = () -> seance(EtatSession.CLOTUREE, true, false);

        assertThatThrownBy(() -> connecter("adupont", null)).isInstanceOf(SessionCloseException.class);
        assertThat(participants.enregistres).isEmpty();
        refusTrace("connexion_refusee_session_close");
    }

    // ---- Entrée de secours ----

    @Test
    void l_entree_de_secours_cree_un_participant_signale() {
        seance(EtatSession.EN_COURS, true, true);
        annuaire.enPanne = true;

        ParticipantRejoint resultat = secourir("ADupont", null);

        assertThat(resultat.pseudonyme()).isEqualTo("Joueur1");
        assertThat(participants.enregistres.getFirst().identiteVerifiee()).isFalse();
        assertThat(participants.enregistres.getFirst().identite().nom()).isEqualTo("Dupont");
        assertThat(journal.actionsSensibles.getFirst().nom()).isEqualTo("etudiant_entre_non_verifie");
        assertThat(journal.acteurs).containsExactly("adupont");
    }

    @Test
    void l_entree_de_secours_demande_l_autorisation_et_une_panne_de_l_annuaire() {
        annuaire.enPanne = true;
        assertThatThrownBy(() -> secourir("adupont", null)).isInstanceOf(ConnexionIutRequiseException.class);
        refusTrace("connexion_refusee_non_autorisee");

        seance(EtatSession.EN_COURS, true, true);
        annuaire.enPanne = false;
        assertThatThrownBy(() -> secourir("adupont", null)).isInstanceOf(ConnexionIutRequiseException.class);
        refusTrace("connexion_refusee_annuaire_disponible");
        assertThat(participants.enregistres).isEmpty();
    }

    @Test
    void une_autorisation_retiree_pendant_l_appel_a_l_annuaire_refuse_l_entree_de_secours() {
        seance(EtatSession.EN_COURS, true, true);
        annuaire.enPanne = true;
        annuaire.pendantLAppel = () -> seance(EtatSession.EN_COURS, true, false);

        assertThatThrownBy(() -> secourir("adupont", null)).isInstanceOf(ConnexionIutRequiseException.class);
        assertThat(participants.enregistres).isEmpty();
    }

    @Test
    void l_entree_de_secours_ne_prend_jamais_la_place_d_un_participant() {
        connecter("adupont", "Capybara");
        seance(EtatSession.EN_COURS, true, true);
        annuaire.enPanne = true;

        assertThatThrownBy(() -> secourir("adupont", null)).isInstanceOf(IdentifiantDejaPresentException.class);
        assertThat(participants.enregistres).hasSize(1);
        refusTrace("connexion_refusee_deja_present");
    }

    @Test
    void un_etudiant_entre_par_secours_reprend_sa_place_avec_son_mot_de_passe_mais_reste_signale() {
        seance(EtatSession.EN_COURS, true, true);
        annuaire.enPanne = true;
        ParticipantRejoint secours = secourir("adupont", "Capybara");
        annuaire.enPanne = false;

        ParticipantRejoint connexion = connecter("adupont", null);

        assertThat(connexion.idParticipant()).isEqualTo(secours.idParticipant());
        assertThat(participants.enregistres).hasSize(1);
        assertThat(participants.enregistres.getFirst().identiteVerifiee()).isFalse();
    }

    private ParticipantRejoint connecter(String identifiant, String pseudonyme) {
        return authentifier.executer(new AuthentifierEtudiantDto(CODE, identifiant, "secret", pseudonyme, APPAREIL));
    }

    private ParticipantRejoint secourir(String identifiant, String pseudonyme) {
        return entrerNonVerifie.executer(new EntrerNonVerifieDto(CODE, identifiant, "Dupont", null, pseudonyme,
                APPAREIL));
    }

    private void seance(EtatSession etat, boolean notee, boolean nonVerifiesAutorises) {
        sessions.avec(new SessionQuiz(ID_SESSION, CODE, etat, notee, 0, null, null, nonVerifiesAutorises));
    }

    /** Le dernier refus porte ce nom et seulement l'identifiant de la séance. */
    private void refusTrace(String nom) {
        assertThat(journal.refus.getLast())
                .isEqualTo(new JournalEnregistreur.Ligne(nom, Map.of("idSession", ID_SESSION)));
    }

    private static final class Annuaire implements AnnuaireLdap {

        CompteAnnuaire compte = new CompteAnnuaire(IdentifiantIut.de("adupont"), "Dupont", "Alice", true);
        boolean enPanne;
        int appels;
        Runnable pendantLAppel = () -> { };

        @Override
        public boolean estDisponible() {
            pendantLAppel.run();
            return !enPanne;
        }

        @Override
        public Optional<CompteAnnuaire> authentifier(IdentifiantIut identifiant, String motDePasse) {
            appels++;
            pendantLAppel.run();
            if (enPanne) {
                throw new AnnuaireInjoignableException();
            }
            return Optional.ofNullable(compte);
        }
    }

    private static final class Limiteur implements LimiteurTentatives {

        final List<String> appels = new ArrayList<>();
        boolean bloque;

        @Override
        public void verifier(Long idSession, IdentifiantIut identifiant) {
            if (bloque) {
                throw new TropDeTentativesException();
            }
            appels.add("verifier");
        }

        @Override
        public void echec(Long idSession, IdentifiantIut identifiant) {
            appels.add("echec");
        }

        @Override
        public void succes(Long idSession, IdentifiantIut identifiant) {
            appels.add("succes");
        }

        @Override
        public void annuler(Long idSession, IdentifiantIut identifiant) {
            appels.add("annuler");
        }
    }
}
