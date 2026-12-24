package com.pos.core.impresion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.LogoPrueba;
import com.pos.core.impresion.LineaTicket.Estilo;
import com.pos.core.model.AjustesTicket.Papel;
import com.pos.core.model.LogoTicket;
import com.pos.core.service.ValidacionException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Paper;
import java.awt.print.Printable;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** El logo del ticket (1.2.1): qué imágenes acepta y qué puntos recibe la impresora. */
class LogoTest {

    @TempDir
    Path carpeta;

    private Path imagen(String nombre, String formato, int ancho, int alto, int tipo, java.util.function.Consumer<Graphics2D> dibujo)
            throws Exception {
        BufferedImage b = new BufferedImage(ancho, alto, tipo);
        Graphics2D g = b.createGraphics();
        dibujo.accept(g);
        g.dispose();
        Path p = carpeta.resolve(nombre);
        assertTrue(ImageIO.write(b, formato, p.toFile()));
        return p;
    }

    @Test
    void recortaLosBordesYCabeEnCadaPapel() throws Exception {
        LogoTicket logo = Logo.leer(LogoPrueba.escribir(carpeta.resolve("logo.png")));
        BufferedImage guardado = Logo.imagen(logo);
        assertTrue(guardado.getWidth() <= 640 && guardado.getHeight() <= 400, guardado.toString());
        assertTrue(IntStream.range(0, guardado.getWidth()).anyMatch(x -> guardado.getRGB(x, 0) != Color.WHITE.getRGB()),
                "Sin borde vacío arriba");
        assertTrue(logo.png().length < 400_000, "Ligero para la base: " + logo.png().length);
        for (Papel papel : new Papel[] {Papel.MM80, Papel.MM58}) {
            Logo.Puntos p = Logo.enPuntos(logo, papel);
            assertEquals(0, p.ancho() % 8);
            assertTrue(p.ancho() <= papel.letras() * 12 * 2 / 3 && p.alto() <= 200, p.ancho() + "x" + p.alto());
            assertEquals(p.ancho() / 8 * p.alto(), p.datos().length);
        }
        // Una foto enorme y un dibujo diminuto también sirven
        LogoTicket foto = Logo.leer(imagen("foto.jpg", "jpg", 6000, 4000, BufferedImage.TYPE_INT_RGB, g -> {
            g.setColor(Color.DARK_GRAY);
            g.fillRect(0, 0, 6000, 4000);
        }));
        assertEquals(200, Logo.enPuntos(foto, Papel.MM80).alto());
        LogoTicket chico = Logo.leer(imagen("chico.png", "png", 20, 20, BufferedImage.TYPE_INT_RGB, g -> { }));
        assertEquals(60, Logo.enPuntos(chico, Papel.MM80).alto(), "Se agranda hasta el triple");
    }

    @Test
    void explicaPorQueUnaImagenNoSirve() throws Exception {
        Path texto = Files.writeString(carpeta.resolve("falsa.png"), "no soy una imagen");
        assertTrue(assertThrows(ValidacionException.class, () -> Logo.leer(texto)).getMessage().contains("PNG o JPG"));
        Path buena = LogoPrueba.escribir(carpeta.resolve("logo.png"));
        Path cortada = carpeta.resolve("cortada.png");
        Files.write(cortada, Arrays.copyOf(Files.readAllBytes(buena), 900));
        assertThrows(ValidacionException.class, () -> Logo.leer(cortada));
        assertThrows(ValidacionException.class, () -> Logo.leer(carpeta.resolve("no-existe.png")));
        Path blanca = imagen("blanca.png", "png", 300, 100, BufferedImage.TYPE_INT_ARGB, g -> {
            g.setColor(Color.WHITE);
            g.fillOval(10, 10, 80, 80);
        });
        assertTrue(assertThrows(ValidacionException.class, () -> Logo.leer(blanca)).getMessage().contains("fondo claro"));
    }

    @Test
    void laTermicaRecibeLosPuntosAntesDeLasLetras() throws Exception {
        // Mitad izquierda negra y derecha con apenas un marco: se ve en los bytes
        LogoTicket logo = Logo.leer(imagen("mitad.png", "png", 384, 16, BufferedImage.TYPE_INT_RGB, g -> {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, 384, 16);
            g.setColor(Color.BLACK);
            g.fillRect(0, 0, 192, 16);
            g.fillRect(383, 0, 1, 16);
        }));
        List<LineaTicket> lineas = List.of(new LineaTicket("A", Estilo.NORMAL));
        String hex = HexFormat.of().formatHex(EscPos.de(logo, lineas, Papel.MM80, false, false));
        String renglon = "ff".repeat(24) + "00".repeat(23) + "01";
        assertEquals("1b401c2e1b7402" + "1b6101" + "1d763000" + "3000" + "1000" + renglon.repeat(16) + "1b4a10" + "1b6100"
                + "410a" + "1b64011d564200", hex);
        assertEquals("1b401b700019fa", HexFormat.of().formatHex(EscPos.de(logo, List.of(), Papel.MM80, false, true)),
                "Al abrir solo el cajón no sale el logo");
    }

    @Test
    void enUnaImpresoraNormalSaleArribaCentradoYSoloUnaVez() throws Exception {
        LogoTicket logo = Logo.leer(LogoPrueba.escribir(carpeta.resolve("logo.png")));
        List<LineaTicket> lineas = IntStream.range(0, 60).mapToObj(i -> new LineaTicket("Renglón " + i, Estilo.NORMAL)).toList();
        PageFormat hoja = new PageFormat();
        Paper papel = new Paper();
        papel.setSize(80 / 25.4 * 72, 300);
        papel.setImageableArea(8, 8, 80 / 25.4 * 72 - 16, 284);
        hoja.setPaper(papel);
        HojaTicket ticket = new HojaTicket(logo, lineas, Papel.HOJA);
        BufferedImage[] hojas = new BufferedImage[2];
        for (int i = 0; i < 2; i++) {
            hojas[i] = new BufferedImage(227 * 3, 900, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = hojas[i].createGraphics();
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, 681, 900);
            g.scale(3, 3);
            assertEquals(Printable.PAGE_EXISTS, ticket.print(g, hoja, i));
        }
        File capturas = new File("target/capturas");
        capturas.mkdirs();
        ImageIO.write(hojas[0], "png", new File(capturas, "ticket-hoja-logo.png"));
        assertTrue(conColor(hojas[0]) && !conColor(hojas[1]), "El logo solo va en la primera hoja");
        int[] conTinta = IntStream.range(0, 681).filter(x -> IntStream.range(24, 160)
                .anyMatch(y -> hojas[0].getRGB(x, y) != Color.WHITE.getRGB())).toArray();
        assertEquals(681, conTinta[0] + conTinta[conTinta.length - 1], 6, "Centrado");
    }

    private static boolean conColor(BufferedImage b) {
        return IntStream.range(0, b.getHeight()).anyMatch(y -> IntStream.range(0, b.getWidth()).anyMatch(x -> {
            Color c = new Color(b.getRGB(x, y));
            return c.getRed() - c.getBlue() > 60;
        }));
    }
}
