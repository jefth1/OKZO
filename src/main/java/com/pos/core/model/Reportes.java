package com.pos.core.model;

import com.pos.core.model.Caja.Turno;
import java.time.LocalDate;
import java.util.List;

/**
 * Tipos de los reportes del jefe (Inicio, Reportes y Cortes de caja). Registros inmutables; todas las
 * cifras de dinero en centavos y las cantidades en milésimas, como en el resto del sistema.
 *
 * <p>Criterio de fechas: una venta cuenta el día que se <b>cobró</b>; una devolución, el día que se
 * <b>hizo</b>. Así el neto de un día es lo que realmente entró y salió ese día.
 */
public final class Reportes {

    private Reportes() {
    }

    /** Promedio en centavos redondeado a la mitad hacia arriba, solo con enteros (sin {@code double}). */
    public static long promedio(long totalCentavos, int tickets) {
        return tickets <= 0 ? 0 : Math.floorDiv(2 * totalCentavos + tickets, 2L * tickets);
    }

    /**
     * Periodo de días completos, de {@code desde} a {@code hasta} (ambos incluidos).
     *
     * @param nombre cómo se le dice en pantalla: "Hoy", "Esta semana", "Este mes" o "Rango"
     */
    public record Periodo(LocalDate desde, LocalDate hasta, String nombre) {

        public long dias() {
            return hasta.toEpochDay() - desde.toEpochDay() + 1;
        }
    }

    /** Ventas y devoluciones de un día. */
    public record TotalDia(LocalDate dia, int tickets, long vendidoCentavos, long devueltoCentavos) {

        public long netoCentavos() {
            return vendidoCentavos - devueltoCentavos;
        }
    }

    /** Lo que cobró y devolvió cada trabajador en el periodo. */
    public record TotalTrabajador(int usuarioId, String nombre, int tickets, long vendidoCentavos,
                                  long devueltoCentavos) {

        public long netoCentavos() {
            return vendidoCentavos - devueltoCentavos;
        }
    }

    /**
     * Dinero por forma de pago. El efectivo ya descuenta el cambio entregado; las devoluciones (siempre en
     * efectivo) van en su propio renglón con signo negativo.
     */
    public record TotalMetodo(String metodo, long montoCentavos) {
    }

    /**
     * Un producto en "Más vendidos": lo vendido menos lo devuelto en el periodo.
     *
     * @param sinCosto true si algún movimiento del periodo (venta o devolución) no tenía costo registrado
     * @param conCosto true si alguno sí lo tenía: junto con {@code sinCosto}, costo parcial
     */
    public record ProductoVendido(long productoId, String nombre, Unidad unidad, long cantidad, long importeCentavos,
                                  long costoCentavos, boolean sinCosto, boolean conCosto) {

        public long gananciaCentavos() {
            return importeCentavos - costoCentavos;
        }
    }

    /** Reporte completo de un periodo, leído de una sola vez para que todas las cifras cuadren entre sí. */
    public record Reporte(
            Periodo periodo,
            int tickets,
            long vendidoCentavos,
            long devueltoCentavos,
            long gananciaCentavos,
            int productosSinCosto,
            List<TotalDia> porDia,
            List<TotalTrabajador> porTrabajador,
            List<TotalMetodo> porMetodo,
            List<ProductoVendido> masVendidos) {

        public Reporte {
            porDia = List.copyOf(porDia);
            porTrabajador = List.copyOf(porTrabajador);
            porMetodo = List.copyOf(porMetodo);
            masVendidos = List.copyOf(masVendidos);
        }

        public long netoCentavos() {
            return vendidoCentavos - devueltoCentavos;
        }

        /** Ticket promedio (lo cobrado entre el número de tickets); 0 si no hubo ventas. */
        public long promedioCentavos() {
            return promedio(vendidoCentavos, tickets);
        }
    }

    /** Lo que muestra Inicio: el día de hoy y la semana en curso (lunes a hoy), día por día. */
    public record ResumenInicio(TotalDia hoy, List<TotalDia> semana) {

        public ResumenInicio {
            semana = List.copyOf(semana);
        }

        public long vendidoSemanaCentavos() {
            return semana.stream().mapToLong(TotalDia::vendidoCentavos).sum();
        }

        public long netoSemanaCentavos() {
            return semana.stream().mapToLong(TotalDia::netoCentavos).sum();
        }

        public int ticketsSemana() {
            return semana.stream().mapToInt(TotalDia::tickets).sum();
        }
    }

    /** Tickets cobrados en un periodo con sus renglones (para exportar las ventas a Excel). */
    public record VentasDetalladas(Periodo periodo, List<com.pos.core.dao.ReporteDAO.TicketFila> tickets,
                                   List<com.pos.core.dao.ReporteDAO.RenglonTicketFila> renglones) {

        public VentasDetalladas {
            tickets = List.copyOf(tickets);
            renglones = List.copyOf(renglones);
        }
    }

    /** Un renglón del historial de cortes: el turno, quién abrió y cerró, y cuánto se vendió en él. */
    public record CorteHistorial(Turno turno, String abrio, String cerro, int ventas, long vendidoCentavos) {
    }
}
