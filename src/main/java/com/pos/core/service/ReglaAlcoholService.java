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
        if (!reglas.horarioConfirmado()) {
            throw new ValidacionException("Todavía no se puede vender " + nombre + ": falta que el jefe confirme el "
                    + "horario de alcohol en Configuración.");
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

    /** Horario que sugiere la configuración inicial; el jefe lo confirma con el reglamento de su municipio. */
    public static final Horario SUGERIDO = new Horario(LocalTime.of(10, 0), LocalTime.of(22, 0));

    /**
     * Valida un horario escrito por el jefe y lo deja con la precisión con que se guarda (minutos).
     *
     * @throws ValidacionException si falta una hora o inicio y fin son iguales (Caja lo leería como «sin venta»)
     */
    public static Horario validarHorario(LocalTime inicio, LocalTime fin) {
        if (inicio == null || fin == null) {
            throw new ValidacionException("Escribe la hora de inicio y la de fin, por ejemplo 10:00 y 22:00.");
        }
        Horario nuevo = new Horario(inicio.truncatedTo(java.time.temporal.ChronoUnit.MINUTES),
                fin.truncatedTo(java.time.temporal.ChronoUnit.MINUTES));
        if (nuevo.inicio().equals(nuevo.fin())) {
            // Para Caja, inicio igual a fin significa "sin venta": se evita por error; un día sin venta es ley seca
            throw new ValidacionException("La hora de inicio y la de fin son iguales: así no se vendería alcohol "
                    + "en todo el día. Para un día sin venta, agrega un día de ley seca.");
        }
        return nuevo;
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
