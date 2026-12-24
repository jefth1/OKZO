package com.pos.core.impresion;

import com.pos.core.impresion.LineaTicket.Estilo;
import com.pos.core.model.AjustesTicket.Papel;
import com.pos.core.model.LogoTicket;
import java.io.ByteArrayOutputStream;
import java.text.Normalizer;
import java.util.List;
import java.util.Map;

/**
 * Convierte un ticket a ESC/POS, el idioma que entienden casi todas las impresoras térmicas (Epson, Star en modo ESC/POS,
 * y las genéricas de 58 y 80 mm). Se manda directo, sin controlador que lo dibuje: imprime rápido y corta el papel.
 */
final class EscPos {

    private static final int ESC = 0x1B;
    private static final int GS = 0x1D;
    private static final int FS = 0x1C;

    /** Letras del español en la página de códigos 850. Se escriben a mano: Java no la trae en el módulo base. */
    private static final Map<Character, Integer> CP850 = Map.ofEntries(
            Map.entry('á', 0xA0), Map.entry('é', 0x82), Map.entry('í', 0xA1), Map.entry('ó', 0xA2), Map.entry('ú', 0xA3),
            Map.entry('Á', 0xB5), Map.entry('É', 0x90), Map.entry('Í', 0xD6), Map.entry('Ó', 0xE0), Map.entry('Ú', 0xE9),
            Map.entry('ü', 0x81), Map.entry('Ü', 0x9A), Map.entry('ñ', 0xA4), Map.entry('Ñ', 0xA5),
            Map.entry('¿', 0xA8), Map.entry('¡', 0xAD), Map.entry('«', 0xAE), Map.entry('»', 0xAF),
            Map.entry('°', 0xF8), Map.entry('·', 0xFA));

    private EscPos() {
    }

    /** @param logo va hasta arriba, centrado; null = sin logo */
    static byte[] de(LogoTicket logo, List<LineaTicket> lineas, Papel papel, boolean sinAcentos, boolean abrirCajon) {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        poner(b, ESC, '@'); // borra lo que haya dejado otro programa
        if (abrirCajon) {
            poner(b, ESC, 'p', 0, 25, 250); // primero: el cajero no espera a que termine de imprimir
        }
        if (lineas.isEmpty()) {
            return b.toByteArray();
        }
        poner(b, FS, '.'); // las genéricas arrancan en modo chino y ahí los acentos salen como ideogramas
        poner(b, ESC, 't', 2); // página de códigos 850
        if (logo != null) {
            Logo.Puntos p = Logo.enPuntos(logo, papel);
            int bytes = p.ancho() / 8;
            poner(b, ESC, 'a', 1, GS, 'v', '0', 0, bytes % 256, bytes / 256, p.alto() % 256, p.alto() / 256);
            b.writeBytes(p.datos());
            poner(b, ESC, 'J', 16, ESC, 'a', 0); // 2 mm de aire antes de las letras
        }
        for (LineaTicket l : lineas) {
            boolean titulo = l.estilo() == Estilo.TITULO;
            if (titulo) {
                poner(b, ESC, 'a', 1, GS, '!', 0x11);
            }
            if (l.estilo() != Estilo.NORMAL) {
                poner(b, ESC, 'E', 1);
            }
            b.writeBytes(texto(l.texto(), sinAcentos));
            b.write('\n');
            if (l.estilo() != Estilo.NORMAL) {
                poner(b, ESC, 'E', 0);
            }
            if (titulo) {
                poner(b, GS, '!', 0, ESC, 'a', 0);
            }
        }
        // Las de 58 mm no suelen tener cuchilla: el papel sube lo necesario para arrancarlo. GS V 66 sube y corta
        poner(b, ESC, 'd', papel == Papel.MM58 ? 4 : 1, GS, 'V', 66, 0);
        return b.toByteArray();
    }

    /** Un byte por letra, para que las columnas no se muevan; lo que la impresora no tiene se cambia por algo parecido. */
    static byte[] texto(String s, boolean sinAcentos) {
        ByteArrayOutputStream b = new ByteArrayOutputStream(s.length());
        for (char ch : s.toCharArray()) {
            Integer codigo = CP850.get(ch);
            if (ch >= ' ' && ch < 127) {
                b.write(ch);
            } else if (codigo != null && !sinAcentos) {
                b.write(codigo);
            } else {
                b.write(parecido(ch));
            }
        }
        return b.toByteArray();
    }

    private static char parecido(char ch) {
        return switch (ch) {
            case '·', '–', '—' -> '-';
            case '«', '»', '“', '”' -> '"';
            case '‘', '’' -> '\'';
            case '¡' -> '!';
            case '×' -> 'x';
            case '¿', '°' -> ' ';
            default -> {
                char base = Normalizer.normalize(String.valueOf(ch), Normalizer.Form.NFD).charAt(0);
                yield base >= ' ' && base < 127 ? base : '?';
            }
        };
    }

    private static void poner(ByteArrayOutputStream b, int... bytes) {
        for (int x : bytes) {
            b.write(x);
        }
    }
}
