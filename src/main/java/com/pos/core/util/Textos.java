package com.pos.core.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Comparación de textos tal como los escribe la gente: sin distinguir mayúsculas ni acentos. */
public final class Textos {

    private static final Pattern MARCAS = Pattern.compile("\\p{M}+");

    private Textos() {
    }

    /**
     * "Café ÁGUILA" → "cafe aguila". Se usa para buscar: el LIKE de SQLite solo ignora mayúsculas en
     * ASCII, y en abarrotes los acentos son comunes (café, jamón, piña).
     */
    public static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        String sinAcentos = MARCAS.matcher(Normalizer.normalize(texto, Normalizer.Form.NFD)).replaceAll("");
        return sinAcentos.toLowerCase(Locale.ROOT).trim();
    }

    /** ¿{@code texto} contiene lo buscado, sin distinguir mayúsculas ni acentos? */
    public static boolean contiene(String texto, String buscadoNormalizado) {
        return texto != null && normalizar(texto).contains(buscadoNormalizado);
    }
}
