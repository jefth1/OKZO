package com.pos.core.util;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Formatos de fecha y hora en español de México. */
public final class Fechas {

    public static final Locale ES_MX = Locale.forLanguageTag("es-MX");
    private static final DateTimeFormatter FECHA_LARGA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES_MX);
    private static final DateTimeFormatter MARCA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private Fechas() {
    }

    /** Marca de tiempo para la base de datos, en hora local: "2026-12-01 18:42:07". */
    public static String marca(Clock reloj) {
        return marca(LocalDateTime.now(reloj));
    }

    /** Marca de tiempo de un momento dado. */
    public static String marca(LocalDateTime momento) {
        return momento.format(MARCA);
    }

    /** El día de una marca guardada, igual en todas las listas y avisos: "01/12/26"; sin marca, "—". */
    public static String dia(String marca) {
        return marca == null ? "—" : marca.substring(8, 10) + "/" + marca.substring(5, 7) + "/" + marca.substring(2, 4);
    }

    /** "18:42". */
    public static String hora(String marca) {
        return marca.substring(11, 16);
    }

    /** "01/12/26 18:42". */
    public static String diaYHora(String marca) {
        return dia(marca) + " " + hora(marca);
    }

    /** "Buenos días" hasta las 12, "Buenas tardes" hasta las 19, después "Buenas noches". */
    public static String saludo(LocalTime hora) {
        if (hora.isBefore(LocalTime.NOON)) {
            return "Buenos días";
        }
        return hora.isBefore(LocalTime.of(19, 0)) ? "Buenas tardes" : "Buenas noches";
    }

    /** "Lunes 30 de noviembre". */
    public static String fechaLarga(LocalDate fecha) {
        String texto = FECHA_LARGA.format(fecha);
        return texto.substring(0, 1).toUpperCase(ES_MX) + texto.substring(1);
    }
}
