package com.pos.core.util;

import java.time.LocalTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Horas escritas a mano (horario de alcohol): «10», «9:30», «22:00». */
public final class Horas {

    private static final Pattern HORA = Pattern.compile("(\\d{1,2})(?::(\\d{2}))?");

    private Horas() {
    }

    /** La hora escrita, o null si no tiene la forma H, HH, H:mm o HH:mm (o no existe, como 25:00). */
    public static LocalTime leer(String texto) {
        if (texto == null) {
            return null;
        }
        Matcher m = HORA.matcher(texto.trim());
        if (!m.matches()) {
            return null;
        }
        int h = Integer.parseInt(m.group(1));
        int min = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
        return h < 24 && min < 60 ? LocalTime.of(h, min) : null;
    }
}
