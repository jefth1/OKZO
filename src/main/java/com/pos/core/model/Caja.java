package com.pos.core.model;

import java.util.List;

/**
 * Tipos de la operación de caja (turnos, pagos, ventas y devoluciones). Son registros
 * pequeños e inmutables; se agrupan aquí para no dispersar una docena de archivos diminutos.
 */
public final class Caja {

    private Caja() {
    }

    /**
     * Estado guardado de una venta. REANUDADA = en pantalla otra vez, pero aún guardada para no
     * perderse si la app se cierra de golpe (al volver a entrar a Caja regresa a PAUSADA).
     */
    public enum EstadoVenta { PAUSADA, REANUDADA, COBRADA }

    /** Formas de pago aceptadas; se pueden combinar en una misma venta. */
    public enum MetodoPago {
        EFECTIVO("Efectivo"),
        TARJETA("Tarjeta"),
        TRANSFERENCIA("Transferencia"),
        /** Lo queda a deber un cliente ({@link Fiado}): no entra dinero hasta que abona. */
        FIADO("Fiado");

        private final String etiqueta;

        MetodoPago(String etiqueta) {
            this.etiqueta = etiqueta;
        }

        public String etiqueta() {
            return etiqueta;
        }
    }

    /**
     * Un pago dentro del cobro.
     *
     * @param montoCentavos en efectivo, lo que entregó el cliente (el cambio se calcula aparte)
     * @param referencia    opcional: últimos 4 dígitos de la tarjeta o folio de la transferencia; en fiado, el nombre
     *                      del cliente
     */
    public record Pago(MetodoPago metodo, long montoCentavos, String referencia) {

        public Pago {
            referencia = referencia == null ? "" : referencia.trim();
        }
    }

    /**
     * Estado de un cobro mientras se agregan pagos (sin guardar nada): lo que falta y el cambio.
     * La pantalla lo usa para mostrar cifras con las mismas reglas que aplica el servicio al cobrar.
     */
    public record EstadoCobro(long totalCentavos, long pagadoCentavos, long restanteCentavos, long cambioCentavos) {

        public boolean completo() {
            return restanteCentavos == 0;
        }
    }

    /** Turno de caja. Mientras {@code cerradoEn} sea null, está abierto. */
    public record Turno(
            long id,
            int abiertoPor,
            String abiertoEn,
            long fondoCentavos,
            Integer cerradoPor,
            String cerradoEn,
            Long esperadoCentavos,
            Long contadoCentavos,
            Long diferenciaCentavos) {

        public boolean abierto() {
            return cerradoEn == null;
        }
    }

    /**
     * Renglón de un ticket con nombre, unidad y precio congelados al agregarlo.
     *
     * @param paqueteId el paquete que se vende (six, caja), o null si es el producto tal cual
     * @param piezas    cuántas piezas del producto lleva cada unidad del renglón (1 si no es paquete)
     */
    public record Renglon(
            long productoId,
            String nombre,
            Unidad unidad,
            boolean esAlcohol,
            long cantidad,
            long precioUnitarioCentavos,
            Long paqueteId,
            int piezas) {

        public boolean dePaquete() {
            return paqueteId != null || piezas > 1; // si borraron el paquete, el renglón pausado conserva sus piezas
        }

        /** Lo que sale del inventario, en milésimas del producto. */
        public long delInventario() {
            return cantidad * piezas;
        }

        public long importeCentavos() {
            return unidad.importe(precioUnitarioCentavos, cantidad);
        }
    }

    /** Venta en pausa, lista para reanudarse. */
    public record VentaPausada(long id, String nota, String creadaEn, long totalCentavos, List<Renglon> renglones) {

        public VentaPausada {
            renglones = List.copyOf(renglones);
        }
    }

    /** Resultado de un cobro exitoso. */
    public record VentaCobrada(long id, long folio, long totalCentavos, long cambioCentavos, String cobradaEn) {
    }

    /** Fila de "Ventas del día". */
    public record ResumenVenta(long id, long folio, String cobradaEn, String articulos, long totalCentavos,
                               String metodos) {
    }

    /**
     * Cifras del corte de caja.
     *
     * @param efectivoNetoCentavos efectivo que se quedó en caja por ventas (entregado − cambio)
     * @param entradasCentavos     dinero que entró al cajón sin ser venta (cambio, otro ingreso)
     * @param fiadoCentavos        lo que se vendió fiado (no entra al cajón)
     * @param abonosEfectivoCentavos lo que abonaron en efectivo los clientes que debían
     * @param abonosOtrosCentavos  abonos con tarjeta o transferencia (no entran al cajón)
     * @param salidasCentavos      dinero que salió del cajón sin ser devolución (proveedores, gastos, retiros)
     * @param esperadoCentavos     fondo + efectivo neto + abonos en efectivo − devoluciones en efectivo + entradas −
     *                             salidas
     */
    public record ResumenCorte(
            long turnoId,
            long fondoCentavos,
            int numeroVentas,
            long totalVendidoCentavos,
            long efectivoNetoCentavos,
            long tarjetaCentavos,
            long transferenciaCentavos,
            long fiadoCentavos,
            long abonosEfectivoCentavos,
            long abonosOtrosCentavos,
            long devolucionesCentavos,
            long entradasCentavos,
            long salidasCentavos,
            long esperadoCentavos) {
    }

    /** Desglose de un corte para el historial del jefe: el turno tal como está ahora y sus cifras, leídos juntos. */
    public record DetalleCorte(Turno turno, ResumenCorte resumen) {
    }

    /**
     * Línea de una venta cobrada, con lo que ya se devolvió de ella.
     *
     * @param piezas cuántas piezas del producto lleva cada unidad (un six se devuelve completo: regresan 6 al inventario)
     */
    public record LineaVendida(
            long lineaId,
            long productoId,
            String nombre,
            Unidad unidad,
            long cantidad,
            long cantidadDevuelta,
            long precioUnitarioCentavos,
            long importeCentavos,
            long importeDevueltoCentavos,
            int piezas) {

        public long cantidadDisponible() {
            return cantidad - cantidadDevuelta;
        }
    }

    /** Venta cobrada buscada por folio: quién cobró, líneas (con lo ya devuelto), pagos y cambio entregado. */
    public record VentaDetalle(long id, long folio, String cobradaEn, String cajero, long totalCentavos, long cambioCentavos,
                               List<LineaVendida> lineas, List<Pago> pagos) {

        public VentaDetalle {
            lineas = List.copyOf(lineas);
            pagos = List.copyOf(pagos);
        }
    }
}
