package com.pos.core.dao;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

/** Horario permitido y días de ley seca para la venta de alcohol. */
public interface ReglaAlcoholDAO {

    Horario horario();

    /** Guarda el horario y lo marca como confirmado por el jefe. */
    void guardarHorario(Horario horario);

    /**
     * ¿El jefe ya confirmó el horario (en la configuración inicial o en Configuración)? Una tienda que actualizó desde
     * la 1.0.0 empieza sin confirmar: Caja no vende alcohol hasta entonces.
     */
    boolean horarioConfirmado();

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
