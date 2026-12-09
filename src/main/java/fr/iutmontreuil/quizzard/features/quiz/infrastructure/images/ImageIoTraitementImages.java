package fr.iutmontreuil.quizzard.features.quiz.infrastructure.images;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Iterator;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.springframework.stereotype.Component;

import fr.iutmontreuil.quizzard.features.cours.application.dto.FichierTemporaire;
import fr.iutmontreuil.quizzard.features.quiz.application.dto.ImagePreparee;
import fr.iutmontreuil.quizzard.features.quiz.application.port.TraitementImages;
import fr.iutmontreuil.quizzard.features.quiz.domain.Image;
import fr.iutmontreuil.quizzard.features.quiz.domain.ImageIllisibleException;
import fr.iutmontreuil.quizzard.features.quiz.domain.ImageTypeInvalideException;

/**
 * Images lues avec Java ImageIO (PNG, JPEG) et le greffon WebP de TwelveMonkeys, sans service externe.
 * <ul>
 *   <li>le type réel vient des premiers octets du fichier (signature), jamais de l'extension ni du type annoncé ;</li>
 *   <li>les dimensions sont lues dans l'en-tête avant de décoder : une image de plus de {@value #PIXELS_MAX} pixels
 *   est refusée, pour qu'un petit fichier très compressé ne sature pas la mémoire ;</li>
 *   <li>une image de plus de 1 920 px de large est réduite en gardant ses proportions et réenregistrée : en JPEG si
 *   elle l'était, sinon en PNG (ImageIO ne sait pas écrire le WebP) ; une image plus étroite est gardée telle
 *   quelle.</li>
 * </ul>
 */
@Component
class ImageIoTraitementImages implements TraitementImages {

    /** 25 millions de pixels : une photo de téléphone courante, environ 100 Mo une fois décodée. */
    static final long PIXELS_MAX = 25_000_000L;

    private static final byte[] SIGNATURE_PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] SIGNATURE_JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};

    /** Type réel reconnu, avec le nom de format d'ImageIO. */
    private enum Format {
        PNG("image/png", "png"),
        JPEG("image/jpeg", "jpeg"),
        WEBP("image/webp", "webp");

        final String typeMime;
        final String nomImageIo;

        Format(String typeMime, String nomImageIo) {
            this.typeMime = typeMime;
            this.nomImageIo = nomImageIo;
        }
    }

    @Override
    public ImagePreparee preparer(FichierTemporaire fichier) {
        Format format = format(entete(fichier.chemin()));
        try (ImageInputStream entree = ImageIO.createImageInputStream(fichier.chemin().toFile())) {
            ImageReader lecteur = lecteur(format);
            try {
                lecteur.setInput(entree, true, true);
                int largeur = lecteur.getWidth(0);
                int hauteur = lecteur.getHeight(0);
                if (largeur <= 0 || hauteur <= 0 || (long) largeur * hauteur > PIXELS_MAX) {
                    throw new ImageIllisibleException();
                }
                ImageReadParam parametres = lecteur.getDefaultReadParam();
                // Lecture d'un pixel sur n quand l'image sera réduite : moins de mémoire pour le même résultat.
                int pas = Math.max(1, largeur / Image.LARGEUR_MAX);
                if (pas > 1) {
                    parametres.setSourceSubsampling(pas, pas, 0, 0);
                }
                BufferedImage image = lecteur.read(0, parametres);
                if (image == null) {
                    throw new ImageIllisibleException();
                }
                if (largeur <= Image.LARGEUR_MAX) {
                    return new ImagePreparee(fichier.chemin(), format.typeMime, largeur, hauteur,
                            fichier.tailleOctets(), fichier.empreinte());
                }
                return reduire(image, format, largeur, hauteur, fichier.chemin());
            } finally {
                lecteur.dispose();
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof ImageIllisibleException illisible) {
                throw illisible;
            }
            throw new ImageIllisibleException();
        }
    }

    private static byte[] entete(Path chemin) {
        try (InputStream entree = Files.newInputStream(chemin)) {
            return entree.readNBytes(12);
        } catch (IOException e) {
            throw new ImageIllisibleException();
        }
    }

    /** @throws ImageTypeInvalideException si la signature n'est ni PNG, ni JPEG, ni WebP */
    private static Format format(byte[] entete) {
        if (commencePar(entete, SIGNATURE_PNG)) {
            return Format.PNG;
        }
        if (commencePar(entete, SIGNATURE_JPEG)) {
            return Format.JPEG;
        }
        if (entete.length >= 12 && entete[0] == 'R' && entete[1] == 'I' && entete[2] == 'F' && entete[3] == 'F'
                && entete[8] == 'W' && entete[9] == 'E' && entete[10] == 'B' && entete[11] == 'P') {
            return Format.WEBP;
        }
        throw new ImageTypeInvalideException();
    }

    private static boolean commencePar(byte[] octets, byte[] signature) {
        return octets.length >= signature.length
                && Arrays.equals(Arrays.copyOf(octets, signature.length), signature);
    }

    private static ImageReader lecteur(Format format) {
        Iterator<ImageReader> lecteurs = ImageIO.getImageReadersByFormatName(format.nomImageIo);
        if (!lecteurs.hasNext()) {
            throw new IllegalStateException("aucun lecteur ImageIO pour " + format.nomImageIo);
        }
        return lecteurs.next();
    }

    /** Réduit à 1 920 px de large et écrit l'image dans un nouveau fichier temporaire, à côté du fichier reçu. */
    private static ImagePreparee reduire(BufferedImage source, Format format, int largeur, int hauteur,
                                         Path recu) throws IOException {
        int nouvelleHauteur = Math.max(1, (int) Math.round((double) hauteur * Image.LARGEUR_MAX / largeur));
        boolean jpeg = format == Format.JPEG;
        BufferedImage reduite = new BufferedImage(Image.LARGEUR_MAX, nouvelleHauteur,
                jpeg ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB);
        Graphics2D dessin = reduite.createGraphics();
        try {
            dessin.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            dessin.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            dessin.drawImage(source, 0, 0, Image.LARGEUR_MAX, nouvelleHauteur, null);
        } finally {
            dessin.dispose();
        }

        Format sortie = jpeg ? Format.JPEG : Format.PNG;
        Path fichier = Files.createTempFile(recu.getParent(), "image-", jpeg ? ".jpg" : ".png");
        MessageDigest empreinte = sha256();
        try (OutputStream flux = new DigestOutputStream(Files.newOutputStream(fichier), empreinte)) {
            if (!ImageIO.write(reduite, sortie.nomImageIo, flux)) {
                throw new IOException("aucun écrivain ImageIO pour " + sortie.nomImageIo);
            }
        } catch (IOException | RuntimeException e) {
            Files.deleteIfExists(fichier);
            throw e;
        }
        return new ImagePreparee(fichier, sortie.typeMime, Image.LARGEUR_MAX, nouvelleHauteur, Files.size(fichier),
                HexFormat.of().formatHex(empreinte.digest()));
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 est fourni par tout JDK", e);
        }
    }
}
