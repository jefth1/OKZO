package com.pos.core.dao;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

/** Horario permitido y días de ley seca para la venta de alcohol. */
public interface ReglaAlcoholDAO {

    Horario horario();

    /** Motivo si la fecha es día de ley seca. */
    Optional<String> leySeca(LocalDate fecha);

    /** Horario permitido; si {@code fin} es antes que {@code inicio}, cruza la medianoche. */
    record Horario(LocalTime inicio, LocalTime fin) {
    }
}
