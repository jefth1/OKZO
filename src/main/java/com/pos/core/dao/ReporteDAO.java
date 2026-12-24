package com.pos.core.dao;

import com.pos.core.model.Caja.Turno;
import com.pos.core.model.Unidad;
import java.util.List;

/**
 * Lecturas para los reportes del jefe. Solo consulta: nunca escribe. Los rangos son de texto
 * {@code "yyyy-MM-dd HH:mm:ss"} (hora local, como se guardan las fechas) y van de {@code desde}
 * incluido a {@code hasta} excluido.
 */
public interface ReporteDAO {

    /** Venta cobrada en el rango (por fecha de cobro). */
    record VentaFila(long id, int usuarioId, String usuario, String cobradaEn, long totalCentavos, long cambioCentavos) {
    }

    /**
     * Devolución hecha en el rango (por fecha de la devolución).
     *
     * @param aFiadoCentavos cuánto del total bajó de lo que debía el cliente (el resto salió del cajón)
     */
    record DevolucionFila(int usuarioId, String usuario, String creadaEn, long totalCentavos, long aFiadoCentavos) {
    }

    /** Suma de los pagos de un método en las ventas cobradas en el rango (efectivo: lo entregado). */
    record PagoFila(String metodo, long montoCentavos) {
    }

    /**
     * Línea vendida o devuelta, en piezas o kilos del producto (un six vendido son 6 piezas). {@code costoUnitarioCentavos} es el congelado al cobrar o, en ventas
     * anteriores a V6, el costo actual del producto. En una devolución, {@code cantidadLinea} es lo que se
     * vendió en esa línea y {@code cantidadPrevia} lo que ya se había devuelto de ella antes (en cualquier
     * fecha): con eso el costo se redondea sobre lo acumulado, como el reembolso de Caja. En una venta,
     * {@code cantidadLinea} = {@code cantidad} y {@code cantidadPrevia} = 0.
     */
    record LineaFila(long productoId, String nombre, Unidad unidad, long cantidad, long importeCentavos,
                     long costoUnitarioCentavos, long cantidadLinea, long cantidadPrevia) {
    }

    /** Turno abierto en el rango, con nombres y lo vendido en él. */
    record TurnoFila(Turno turno, String abrio, String cerro, int ventas, long vendidoCentavos) {
    }

    /** Ticket cobrado en el rango, para exportar: folio, quién, total, cambio y formas de pago ("Efectivo, Tarjeta"). */
    record TicketFila(long folio, String cobradaEn, String cajero, long totalCentavos, long cambioCentavos,
                      String formasPago) {
    }

    /** Renglón de un ticket cobrado en el rango (nombre y precio congelados al venderse). */
    record RenglonTicketFila(long folio, String producto, Unidad unidad, long cantidad, long precioUnitarioCentavos,
                             long importeCentavos) {
    }

    List<TicketFila> tickets(String desde, String hasta);

    List<RenglonTicketFila> renglonesDeTickets(String desde, String hasta);

    List<VentaFila> ventas(String desde, String hasta);

    List<DevolucionFila> devoluciones(String desde, String hasta);

    List<PagoFila> pagos(String desde, String hasta);

    List<LineaFila> lineasVendidas(String desde, String hasta);

    List<LineaFila> lineasDevueltas(String desde, String hasta);

    /** Turnos abiertos en el rango, del más reciente al más antiguo. */
    List<TurnoFila> turnos(String desde, String hasta);
}
