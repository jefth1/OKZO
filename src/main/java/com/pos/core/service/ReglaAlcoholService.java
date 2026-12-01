package com.pos.core.service;

import com.pos.core.dao.ReglaAlcoholDAO;
import com.pos.core.dao.ReglaAlcoholDAO.Horario;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * Regla de venta de alcohol: solo dentro del horario permitido y nunca en días de ley seca.
 * Se valida al agregar el producto y otra vez al cobrar (una venta pausada pudo cruzar el horario).
 */
public class ReglaAlcoholService {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final ReglaAlcoholDAO reglas;
    private final Clock reloj;

    public ReglaAlcoholService(ReglaAlcoholDAO reglas, Clock reloj) {
        this.reglas = reglas;
        this.reloj = reloj;
    }

    /**
     * @param esAlcohol si el producto es bebida alcohólica (si no, no hace nada)
     * @param nombre    nombre del producto, para el mensaje
     * @throws ValidacionException si ahora no se permite su venta, explicando por qué
     */
    public void validar(boolean esAlcohol, String nombre) {
        validar(esAlcohol, nombre, LocalDateTime.now(reloj));
    }

    /**
     * Igual que {@link #validar(boolean, String)} pero en un momento dado: el cobro usa una sola
     * lectura del reloj para validar toda la venta y para fecharla.
     */
    public void validar(boolean esAlcohol, String nombre, LocalDateTime ahora) {
        if (!esAlcohol) {
            return;
        }
        Horario horario = reglas.horario();
        // Ley seca del día de calendario y, si el horario cruza la medianoche y aún no termina,
        // también la del día en que empezó la jornada (lo más restrictivo de los dos)
        Optional<String> leySeca = reglas.leySeca(ahora.toLocalDate());
        if (leySeca.isEmpty() && cruzaMedianoche(horario) && ahora.toLocalTime().isBefore(horario.fin())) {
            leySeca = reglas.leySeca(ahora.toLocalDate().minusDays(1));
        }
        if (leySeca.isPresent()) {
            String motivo = leySeca.get().isBlank() ? "" : " (" + leySeca.get() + ")";
            throw new ValidacionException("Hoy es día de ley seca" + motivo + ": no se puede vender " + nombre + ".");
        }
        if (!dentroDelHorario(horario, ahora.toLocalTime())) {
            throw new ValidacionException("Ahora no se puede vender " + nombre + ": la venta de alcohol es "
                    + descripcion(horario) + ".");
        }
    }

    /** "de 10:00 a 22:00". */
    public static String descripcion(Horario h) {
        return "de " + h.inicio().format(HORA) + " a " + h.fin().format(HORA);
    }

    private static boolean cruzaMedianoche(Horario h) {
        return h.fin().isBefore(h.inicio());
    }

    /**
     * Inicio incluido, fin excluido. Si el fin es antes que el inicio, el horario cruza la
     * medianoche (p. ej. 18:00 a 02:00). Inicio igual a fin significa "sin venta" (lo seguro).
     */
    static boolean dentroDelHorario(Horario h, LocalTime hora) {
        if (h.inicio().equals(h.fin())) {
            return false;
        }
        if (h.inicio().isBefore(h.fin())) {
            return !hora.isBefore(h.inicio()) && hora.isBefore(h.fin());
        }
        return !hora.isBefore(h.inicio()) || hora.isBefore(h.fin());
    }
}
