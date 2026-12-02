package com.pos.core.dao;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

/** Horario permitido y días de ley seca para la venta de alcohol. */
public interface ReglaAlcoholDAO {

    Horario horario();

    void guardarHorario(Horario horario);

    /** Días de ley seca desde {@code desde} (inclusive), por fecha. */
    java.util.List<DiaLeySeca> diasLeySeca(LocalDate desde);

    /** Agrega o reemplaza el motivo del día. */
    void guardarLeySeca(LocalDate fecha, String motivo);

    /** @return true si existía */
    boolean quitarLeySeca(LocalDate fecha);

    /**
     * @param revision cambia cada vez que el día se agrega o se edita (aunque quede con el mismo motivo): sirve
     *                 para saber si lo que el jefe confirmó sigue siendo lo vigente
     */
    record DiaLeySeca(LocalDate fecha, String motivo, String revision) {
    }

    /** Motivo si la fecha es día de ley seca. */
    Optional<String> leySeca(LocalDate fecha);

    /** Horario permitido; si {@code fin} es antes que {@code inicio}, cruza la medianoche. */
    record Horario(LocalTime inicio, LocalTime fin) {
    }
}
