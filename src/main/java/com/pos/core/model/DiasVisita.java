package com.pos.core.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Días de la semana en que viene un proveedor. Se guardan en un entero, un bit por día (lunes = 1, martes = 2,
 * miércoles = 4 … domingo = 64); 0 = sin día fijo.
 */
public final class DiasVisita {

    public static final int NINGUNO = 0;
    public static final int TODOS = 127;

    private static final List<String> CORTOS = List.of("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom");

    private DiasVisita() {
    }

    public static int de(Collection<DayOfWeek> dias) {
        return dias.stream().mapToInt(DiasVisita::bit).reduce(0, (a, b) -> a | b);
    }

    public static Set<DayOfWeek> dias(int valor) {
        EnumSet<DayOfWeek> s = EnumSet.noneOf(DayOfWeek.class);
        for (DayOfWeek d : DayOfWeek.values()) {
            if ((valor & bit(d)) != 0) {
                s.add(d);
            }
        }
        return s;
    }

    /** "Lun", "Mar"… */
    public static String corto(DayOfWeek dia) {
        return CORTOS.get(dia.getValue() - 1);
    }

    /** "Lun, Jue", "Todos los días" o "Sin día fijo". */
    public static String texto(int valor) {
        if (valor == NINGUNO) {
            return "Sin día fijo";
        }
        return valor == TODOS ? "Todos los días"
                : dias(valor).stream().map(DiasVisita::corto).collect(Collectors.joining(", "));
    }

    public static boolean viene(int valor, LocalDate dia) {
        return (valor & bit(dia.getDayOfWeek())) != 0;
    }

    /** La próxima visita desde {@code hoy} (incluido), o null si no tiene día fijo. */
    public static LocalDate proxima(int valor, LocalDate hoy) {
        for (int i = 0; i < 7; i++) {
            if (viene(valor, hoy.plusDays(i))) {
                return hoy.plusDays(i);
            }
        }
        return null;
    }

    private static int bit(DayOfWeek dia) {
        return 1 << (dia.getValue() - 1);
    }
}
