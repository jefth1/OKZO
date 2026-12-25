package com.pos.core.dao;

import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.Pago;
import com.pos.core.model.Caja.Renglon;
import com.pos.core.model.Caja.ResumenVenta;
import com.pos.core.model.Caja.VentaDetalle;
import com.pos.core.model.Caja.VentaPausada;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Ventas pausadas y cobradas. */
public interface VentaDAO {

    /** @return id de la venta pausada */
    long guardarPausada(long turnoId, int usuarioId, String nota, String fecha, long total, List<Renglon> renglones);

    /** Pausadas del turno (estado PAUSADA), de la más antigua a la más reciente, con sus renglones. */
    List<VentaPausada> pausadas(long turnoId);

    /** Una venta en estado PAUSADA del turno. */
    Optional<VentaPausada> pausada(long ventaId, long turnoId);

    /**
     * Pasa una venta de PAUSADA a REANUDADA con la toma indicada (sigue guardada mientras está en pantalla).
     *
     * @return false si ya no estaba en pausa (p. ej. otra ventana la tomó)
     */
    boolean marcarReanudada(long ventaId, String toma);

    /**
     * Regresa a PAUSADA las ventas REANUDADA del turno, salvo la de {@code tomaEnPantalla} (puede ser
     * null: entonces todas). @return cuántas
     */
    int liberarReanudadas(long turnoId, String tomaEnPantalla);

    /** true si la venta sigue REANUDADA con esa toma (nadie más la recuperó, cobró ni canceló). */
    boolean tomaVigente(long ventaId, String toma);

    /** Elimina una venta PAUSADA. */
    void eliminarPausada(long ventaId);

    /**
     * Elimina una venta REANUDADA solo si la toma sigue siendo la indicada.
     *
     * @return false si la toma ya no es suya (la venta se liberó o la tomó otra ventana)
     */
    boolean eliminarReanudada(long ventaId, String toma);

    /** Ventas pendientes del turno: en pausa o reanudadas (impiden el corte). */
    int contarPendientes(long turnoId);

    /** Siguiente folio consecutivo. Llamar dentro de la transacción del cobro. */
    long siguienteFolio();

    /** @return id de la venta cobrada */
    long guardarCobrada(long folio, long turnoId, int usuarioId, String fecha, long total, long cambio,
                        List<Renglon> renglones, List<Pago> pagos);

    /** Nota de una venta cobrada (se imprime al final del ticket). */
    void anotar(long ventaId, String nota);

    /** Nota de la venta cobrada, o vacío. */
    String nota(long ventaId);

    /** Ventas cobradas del turno, de la más reciente a la más antigua. */
    List<ResumenVenta> cobradasDelTurno(long turnoId);

    /** Suma de pagos por método en las ventas cobradas del turno (efectivo = lo entregado). */
    Map<MetodoPago, Long> pagosPorMetodo(long turnoId);

    /** Cambio total entregado en el turno. */
    long cambioDelTurno(long turnoId);

    /** Venta cobrada con sus líneas y lo ya devuelto de cada una. */
    Optional<VentaDetalle> buscarPorFolio(long folio);
}
