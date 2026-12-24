package com.pos.core.model;

import com.pos.core.model.Caja.MetodoPago;

/** Lo que se fía a los clientes: su cuenta y cada movimiento. Montos en centavos. */
public final class Fiado {

    private Fiado() {
    }

    /** Qué cambió lo que debe un cliente. Se guarda por su nombre de enum: no renombrar las constantes. */
    public enum Tipo {
        VENTA("Se llevó"), ABONO("Abonó"), DEVOLUCION("Devolvió"), AJUSTE("Corrección");

        private final String etiqueta;

        Tipo(String etiqueta) {
            this.etiqueta = etiqueta;
        }

        public String etiqueta() {
            return etiqueta;
        }
    }

    /**
     * Cuenta de un cliente.
     *
     * @param autorizado     el jefe permite fiarle
     * @param limiteCentavos hasta cuánto puede deber; null = sin límite
     * @param debeCentavos   lo que debe hoy (nunca negativo)
     * @param ultimoAbono    fecha de su último abono, o null
     */
    public record Cuenta(long clienteId, String nombre, String telefono, boolean activo, boolean autorizado,
                         Long limiteCentavos, long debeCentavos, String ultimoAbono) {

        /** ¿Se le puede fiar hoy? */
        public boolean sePuedeFiar() {
            return activo && autorizado;
        }

        /** Cuánto más se le puede fiar sin pedir permiso; null = sin límite. */
        public Long disponibleCentavos() {
            return limiteCentavos == null ? null : Math.max(0, limiteCentavos - debeCentavos);
        }
    }

    /**
     * Un renglón de la cuenta.
     *
     * @param montoCentavos con signo: positivo = debe más, negativo = debe menos
     * @param quedoCentavos lo que quedó debiendo después de este movimiento (sin contar los anulados)
     * @param folio         de la venta fiada o devuelta, o null
     * @param metodo        con qué abonó, o null
     * @param dineroId      la entrada de dinero de un abono, o null
     */
    public record Movimiento(long id, long clienteId, Tipo tipo, long montoCentavos, long quedoCentavos, Long folio,
                             MetodoPago metodo, Long dineroId, String detalle, String usuario, String fecha,
                             boolean anulado) {
    }

    /** Un abono recibido, para el aviso y su recibo. */
    public record Abono(long movimientoId, String cliente, long montoCentavos, MetodoPago metodo, long debiaCentavos,
                        long debeCentavos) {
    }

    /** Lo que se fió en una venta y cuánto de eso ya bajó por devoluciones. */
    public record DeVenta(long clienteId, String cliente, long fiadoCentavos, long devueltoCentavos) {
    }

    /** Abonos de un turno: los que entraron al cajón y los demás (tarjeta y transferencia). */
    public record AbonosTurno(long efectivoCentavos, long otrosCentavos) {
    }
}
