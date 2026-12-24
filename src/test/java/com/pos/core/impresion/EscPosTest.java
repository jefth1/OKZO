package com.pos.core.impresion;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.core.impresion.LineaTicket.Estilo;
import com.pos.core.model.AjustesTicket.Papel;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Paper;
import java.awt.print.Printable;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;
import javax.print.DocFlavor;
import javax.print.SimpleDoc;
import javax.print.StreamPrintServiceFactory;
import org.junit.jupiter.api.Test;

/** Lo que recibe la impresora: los comandos ESC/POS de una térmica y el dibujo para una impresora normal. */
class EscPosTest {

    private static final HexFormat HEX = HexFormat.ofDelimiter(" ");

    @Test
    void mandaLosComandosYLasLetrasDelEspanol() {
        byte[] b = EscPos.de(null, List.of(new LineaTicket("Ñ", Estilo.TITULO), new LineaTicket("$1", Estilo.FUERTE)), Papel.MM80,
                false, true);
        assertEquals("1b 40 1b 70 00 19 fa 1c 2e 1b 74 02 " // reinicio, cajón, sin modo chino, página 850
                + "1b 61 01 1d 21 11 1b 45 01 a5 0a 1b 45 00 1d 21 00 1b 61 00 " // título doble y centrado
                + "1b 45 01 24 31 0a 1b 45 00 " // negritas
                + "1b 64 01 1d 56 42 00", HEX.formatHex(b)); // sube y corta
        assertEquals("1b 40 1b 70 00 19 fa", HEX.formatHex(EscPos.de(null, List.of(), Papel.MM80, false, true)), "Solo el cajón");
        assertArrayEquals(new byte[] {(byte) 0xA0, (byte) 0x82, (byte) 0xA1, (byte) 0xA2, (byte) 0xA3, (byte) 0xAD},
                EscPos.texto("áéíóú¡", false));
        assertEquals("aeiouN!-\"x?", new String(EscPos.texto("áéíóúÑ!—«×漢", true), java.nio.charset.StandardCharsets.US_ASCII));
    }

    @Test
    void enUnaImpresoraNormalTodoCabeEnElPapel() throws Exception {
        List<LineaTicket> lineas = new java.util.ArrayList<>(List.of(new LineaTicket("Abarrotes Mary", Estilo.TITULO),
                new LineaTicket("-".repeat(48), Estilo.NORMAL),
                new LineaTicket("TOTAL" + " ".repeat(36) + "$122.00", Estilo.FUERTE)));
        IntStream.range(0, 100).forEach(i -> lineas.add(new LineaTicket("Renglón " + i, Estilo.NORMAL)));
        PageFormat hoja = new PageFormat();
        Paper papel = new Paper();
        papel.setSize(80 / 25.4 * 72, 300);
        papel.setImageableArea(8, 8, 80 / 25.4 * 72 - 16, 284);
        hoja.setPaper(papel);
        BufferedImage imagen = new BufferedImage(227 * 3, 900, BufferedImage.TYPE_INT_RGB);
        var g = imagen.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, imagen.getWidth(), imagen.getHeight());
        g.scale(3, 3);
        HojaTicket ticket = new HojaTicket(null, lineas, Papel.HOJA);
        assertEquals(Printable.PAGE_EXISTS, ticket.print(g, hoja, 0));
        File capturas = new File("target/capturas");
        capturas.mkdirs();
        ImageIO.write(imagen, "png", new File(capturas, "ticket-hoja.png"));
        // El margen derecho queda en blanco (la raya de 48 letras no se sale) y a su izquierda sí hay tinta
        assertTrue(IntStream.range(0, 900).allMatch(y -> imagen.getRGB(imagen.getWidth() - 20, y) == Color.WHITE.getRGB()));
        assertTrue(IntStream.range(0, 900).anyMatch(y -> imagen.getRGB(imagen.getWidth() - 40, y) != Color.WHITE.getRGB()));
        assertEquals(Printable.PAGE_EXISTS, ticket.print(g.create(), hoja, 1), "Lo que no cabe sigue en otra hoja");
        assertEquals(Printable.NO_SUCH_PAGE, ticket.print(g.create(), hoja, 9));

        // Y pasa por javax.print de verdad (a PostScript, sin impresora)
        var fabricas = StreamPrintServiceFactory.lookupStreamPrintServiceFactories(DocFlavor.SERVICE_FORMATTED.PRINTABLE,
                "application/postscript");
        ByteArrayOutputStream ps = new ByteArrayOutputStream();
        fabricas[0].getPrintService(ps).createPrintJob()
                .print(new SimpleDoc(ticket, DocFlavor.SERVICE_FORMATTED.PRINTABLE, null), null);
        assertTrue(ps.toString().startsWith("%!PS"));
    }
}
