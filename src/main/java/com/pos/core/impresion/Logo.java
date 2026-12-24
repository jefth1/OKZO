package com.pos.core.impresion;

import com.pos.core.model.AjustesTicket.Papel;
import com.pos.core.model.LogoTicket;
import com.pos.core.service.ValidacionException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

/**
 * El logo del ticket: de la imagen que elige el jefe a lo que se guarda, y de ahí a los puntos de una impresora térmica
 * (que solo sabe imprimir negro o nada).
 */
public final class Logo {

    private static final long MAX_ARCHIVO = 20L * 1024 * 1024;
    /** Lo que se guarda: de sobra para imprimirlo nítido y ligero para la base y sus respaldos. */
    private static final int MAX_ANCHO = 640;
    private static final int MAX_ALTO = 400;
    /** De aquí para arriba, un punto se ve blanco en el papel. */
    private static final int CASI_BLANCO = 245;
    /** Un dibujo muy chico se agranda hasta aquí: más se vería borroso. */
    private static final double MAX_AUMENTO = 3;

    /** Puntos negros de una térmica: 8 por byte, renglón por renglón (1 = negro). El ancho es múltiplo de 8. */
    record Puntos(int ancho, int alto, byte[] datos) {

        boolean negro(int x, int y) {
            return (datos[y * (ancho / 8) + x / 8] & (0x80 >> (x % 8))) != 0;
        }
    }

    private Logo() {
    }

    // ---------- De la imagen elegida a lo que se guarda ----------

    /**
     * Abre la imagen, le pone fondo blanco, le recorta los bordes vacíos y la reduce. Puede tardar: no llamar desde la
     * pantalla.
     *
     * @throws ValidacionException si no es una imagen que se pueda usar, con qué hacer
     */
    public static LogoTicket leer(Path archivo) {
        BufferedImage original;
        try {
            if (Files.size(archivo) > MAX_ARCHIVO) {
                throw new ValidacionException("Esa imagen pesa más de 20 MB. Elige una más ligera.");
            }
            original = abrir(archivo);
        } catch (IOException | IllegalArgumentException | IndexOutOfBoundsException e) { // archivos dañados
            throw noSePudo();
        }
        BufferedImage recortada = recortar(sobreBlanco(original));
        double escala = Math.min(1, Math.min((double) MAX_ANCHO / recortada.getWidth(), (double) MAX_ALTO / recortada.getHeight()));
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        try {
            ImageIO.write(escalar(recortada, escala), "png", png);
        } catch (IOException e) {
            throw new UncheckedIOException(e); // en memoria no pasa
        }
        return new LogoTicket(png.toByteArray());
    }

    private static ValidacionException noSePudo() {
        return new ValidacionException("No se pudo abrir esa imagen. Usa un archivo PNG o JPG.");
    }

    /** Una foto enorme se lee saltando puntos: así no se llena la memoria. */
    private static BufferedImage abrir(Path archivo) throws IOException {
        try (ImageInputStream entrada = ImageIO.createImageInputStream(archivo.toFile())) {
            Iterator<ImageReader> lectores = entrada == null ? null : ImageIO.getImageReaders(entrada);
            if (lectores == null || !lectores.hasNext()) {
                throw noSePudo();
            }
            ImageReader lector = lectores.next();
            try {
                lector.setInput(entrada, true, true);
                int mayor = Math.max(lector.getWidth(0), lector.getHeight(0));
                ImageReadParam como = lector.getDefaultReadParam();
                int salto = Math.max(1, mayor / 2000);
                como.setSourceSubsampling(salto, salto, 0, 0);
                return lector.read(0, como);
            } finally {
                lector.dispose();
            }
        }
    }

    private static BufferedImage sobreBlanco(BufferedImage imagen) {
        BufferedImage b = new BufferedImage(imagen.getWidth(), imagen.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = b.createGraphics();
        g.drawImage(imagen, 0, 0, Color.WHITE, null);
        g.dispose();
        return b;
    }

    /** Sin los bordes vacíos: el logo aprovecha el papel y queda centrado de verdad. */
    private static BufferedImage recortar(BufferedImage b) {
        int izquierda = b.getWidth();
        int arriba = b.getHeight();
        int derecha = -1;
        int abajo = -1;
        for (int y = 0; y < b.getHeight(); y++) {
            for (int x = 0; x < b.getWidth(); x++) {
                if (gris(b.getRGB(x, y)) < CASI_BLANCO) {
                    izquierda = Math.min(izquierda, x);
                    derecha = Math.max(derecha, x);
                    arriba = Math.min(arriba, y);
                    abajo = y;
                }
            }
        }
        if (derecha < 0) {
            throw new ValidacionException("Esa imagen no se vería en el papel blanco: no trae nada oscuro. Usa el logo que va "
                    + "sobre fondo claro.");
        }
        return b.getSubimage(izquierda, arriba, derecha - izquierda + 1, abajo - arriba + 1);
    }

    private static int gris(int rgb) {
        return (299 * (rgb >> 16 & 0xFF) + 587 * (rgb >> 8 & 0xFF) + 114 * (rgb & 0xFF)) / 1000;
    }

    /** Reduce a la mitad las veces que haga falta y termina con un ajuste fino: de un salto, se pierden las líneas delgadas. */
    private static BufferedImage escalar(BufferedImage b, double escala) {
        int ancho = Math.max(1, (int) Math.round(b.getWidth() * escala));
        int alto = Math.max(1, (int) Math.round(b.getHeight() * escala));
        BufferedImage actual = b;
        while (actual.getWidth() > 2 * ancho && actual.getHeight() > 2 * alto) {
            actual = dibujar(actual, actual.getWidth() / 2, actual.getHeight() / 2);
        }
        return dibujar(actual, ancho, alto);
    }

    private static BufferedImage dibujar(BufferedImage b, int ancho, int alto) {
        BufferedImage nueva = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = nueva.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(b, 0, 0, ancho, alto, null);
        g.dispose();
        return nueva;
    }

    // ---------- De lo guardado al papel ----------

    static BufferedImage imagen(LogoTicket logo) {
        try {
            return ImageIO.read(new ByteArrayInputStream(logo.png()));
        } catch (IOException e) {
            throw new UncheckedIOException(e); // la escribió leer(...)
        }
    }

    /** Hasta dos tercios del ancho del papel y unos 2.5 cm de alto (una térmica pone 8 puntos por milímetro). */
    static int anchoMaximo(Papel papel) {
        return papel.letras() * PUNTOS_POR_LETRA * 2 / 3;
    }

    static final int ALTO_MAXIMO = 200;
    /** Cada letra del ticket mide 12 puntos de ancho: 576 puntos en 80 mm, 384 en 58 mm. */
    static final int PUNTOS_POR_LETRA = 12;

    /** Los grises se imitan repartiendo puntos negros (Floyd-Steinberg): cada punto le pasa su error a los vecinos. */
    static Puntos enPuntos(LogoTicket logo, Papel papel) {
        BufferedImage b = alTamano(imagen(logo), papel);
        int ancho = (b.getWidth() + 7) / 8 * 8; // lo que falta para completar el byte queda en blanco
        int alto = b.getHeight();
        byte[] datos = new byte[ancho / 8 * alto];
        int[] este = new int[b.getWidth() + 2];
        for (int y = 0; y < alto; y++) {
            int[] siguiente = new int[este.length];
            for (int x = 0; x < b.getWidth(); x++) {
                int claro = gris(b.getRGB(x, y));
                int valor = (claro >= CASI_BLANCO ? 255 : claro) + este[x + 1] / 16;
                boolean negro = valor < 128;
                if (negro) {
                    datos[y * (ancho / 8) + x / 8] |= (byte) (0x80 >> (x % 8));
                }
                int error = Math.clamp(valor, 0, 255) - (negro ? 0 : 255);
                este[x + 2] += error * 7;
                siguiente[x] += error * 3;
                siguiente[x + 1] += error * 5;
                siguiente[x + 2] += error;
            }
            este = siguiente;
        }
        return new Puntos(ancho, alto, datos);
    }

    private static BufferedImage alTamano(BufferedImage b, Papel papel) {
        return escalar(b, Math.min(MAX_AUMENTO, Math.min((double) anchoMaximo(papel) / b.getWidth(),
                (double) ALTO_MAXIMO / b.getHeight())));
    }

    /**
     * Cómo se verá en el papel, para la vista previa.
     *
     * @param parteDelAncho qué tanto del renglón de letras ocupa (0 a 1)
     */
    public record Vista(BufferedImage imagen, double parteDelAncho) {
    }

    public static Vista vista(LogoTicket logo, Papel papel) {
        double renglon = papel.letras() * PUNTOS_POR_LETRA;
        if (papel == Papel.HOJA) {
            BufferedImage b = alTamano(imagen(logo), papel);
            return new Vista(b, b.getWidth() / renglon);
        }
        Puntos p = enPuntos(logo, papel);
        BufferedImage b = new BufferedImage(p.ancho(), p.alto(), BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < p.alto(); y++) {
            for (int x = 0; x < p.ancho(); x++) {
                b.setRGB(x, y, p.negro(x, y) ? 0 : 0xFFFFFF);
            }
        }
        return new Vista(b, p.ancho() / renglon);
    }
}
