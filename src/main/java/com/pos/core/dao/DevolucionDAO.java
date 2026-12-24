package com.pos.core.dao;

import java.util.List;

/** Devoluciones de ventas cobradas. */
public interface DevolucionDAO {

    /**
     * @param aFiado cuánto del total bajó de lo que debía el cliente (el resto se entregó en efectivo)
     * @return id de la devolución
     */
    long guardar(long ventaId, long turnoId, int usuarioId, int autorizoId, String fecha, long total, long aFiado,
                 List<LineaDevuelta> lineas);

    /** Efectivo reembolsado en el turno (resta del efectivo esperado en el corte). */
    long totalDelTurno(long turnoId);

    /** Lo que se devuelve de una línea de venta. */
    record LineaDevuelta(long ventaLineaId, long cantidad, long importeCentavos) {
    }
}
