package fr.iutmontreuil.quizzard.features.administration.domain;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** Fichiers orphelins du stockage (UC19, règles 8 et 9), relus par l'UC20 avant une suppression. */
public final class RegleOrphelins {

    /**
     * Une image envoyée dans l'éditeur reste sans question jusqu'à l'enregistrement, et un import écrit son fichier
     * avant sa ligne en base : un fichier plus récent n'est jamais orphelin.
     */
    static final Duration DELAI = Duration.ofHours(24);

    private RegleOrphelins() {
    }

    /**
     * Garde ce qui n'est relié à rien depuis au moins 24 h, du plus volumineux au plus léger. Un fichier resté dans
     * {@code temporaire/} après un import interrompu n'est jamais connu de la base : il n'a pas de cas à part.
     *
     * @param connus chemins enregistrés en base, y compris ceux des images libres : une image n'est listée qu'une fois
     */
    public static List<FichierOrphelin> orphelins(List<FichierDisque> fichiers, Set<String> connus,
                                                  List<ImageLibre> images, Instant maintenant) {
        Instant limite = maintenant.minus(DELAI);
        Stream<FichierOrphelin> inconnus = fichiers.stream()
                .filter(f -> !connus.contains(f.chemin()))
                .map(f -> new FichierOrphelin("f-" + base64Url(f.chemin()), nom(f.chemin()), f.tailleOctets(),
                        f.dateModification()));
        Stream<FichierOrphelin> libres = images.stream()
                .map(i -> new FichierOrphelin("i-" + i.idImage(), nom(i.chemin()), i.tailleOctets(), i.dateAjout()));
        return Stream.concat(inconnus, libres)
                .filter(o -> !o.date().isAfter(limite))
                .sorted(Comparator.comparingLong(FichierOrphelin::tailleOctets).reversed()
                        .thenComparing(FichierOrphelin::nom))
                .toList();
    }

    private static String base64Url(String chemin) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(chemin.getBytes(StandardCharsets.UTF_8));
    }

    private static String nom(String chemin) {
        return chemin.substring(chemin.lastIndexOf('/') + 1);
    }
}
