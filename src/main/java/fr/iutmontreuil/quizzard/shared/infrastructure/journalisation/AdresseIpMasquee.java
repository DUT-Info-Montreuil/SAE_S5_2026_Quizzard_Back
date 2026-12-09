package fr.iutmontreuil.quizzard.shared.infrastructure.journalisation;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;

/**
 * Adresse IP tronquée avant d'être journalisée (QUIZZARD-83, RGPD) : l'adresse complète identifie un poste, donc une
 * personne. On garde le réseau, assez pour repérer des abus, pas l'appareil : les 3 premiers octets d'une IPv4
 * ({@code 192.168.1.0}), les 48 premiers bits d'une IPv6.
 */
final class AdresseIpMasquee {

    private static final int OCTETS_GARDES_IPV4 = 3;
    private static final int OCTETS_GARDES_IPV6 = 6;

    private AdresseIpMasquee() {
    }

    /**
     * @param adresse adresse littérale, telle que {@code getRemoteAddr()} la donne
     * @return l'adresse tronquée, ou {@code null} si elle est absente ou illisible : rien plutôt qu'une donnée brute
     */
    static String masquer(String adresse) {
        if (adresse == null || adresse.isBlank()) {
            return null;
        }
        try {
            // ofLiteral ne lit qu'une adresse écrite en chiffres : jamais de résolution DNS.
            byte[] octets = InetAddress.ofLiteral(adresse.strip()).getAddress();
            int gardes = octets.length == 4 ? OCTETS_GARDES_IPV4 : OCTETS_GARDES_IPV6;
            Arrays.fill(octets, gardes, octets.length, (byte) 0);
            return InetAddress.getByAddress(octets).getHostAddress();
        } catch (IllegalArgumentException | UnknownHostException e) {
            return null;
        }
    }
}
