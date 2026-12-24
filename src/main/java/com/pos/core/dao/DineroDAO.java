package com.pos.core.dao;

import com.pos.core.model.Finanzas.Concepto;
import com.pos.core.model.Finanzas.MovimientoDinero;
import com.pos.core.model.Finanzas.TotalesDinero;
import java.util.List;
import java.util.Optional;

/** Entradas y salidas de dinero que no son ventas ni devoluciones. */
public interface DineroDAO {

    /** @param turnoId null si no pasó por el cajón; @param compraId la compra que se paga, o null. @return id */
    long insertar(Long turnoId, Concepto concepto, long montoCentavos, String detalle, Long compraId, int usuarioId,
                  String fecha);

    Optional<MovimientoDinero> buscar(long id);

    /** El pago vigente (sin anular) de una compra, si lo hay. */
    Optional<MovimientoDinero> pagoDeCompra(long compraId);

    void anular(long id, int jefeId, String fecha);

    /** Lo que entró y salió del cajón en ese turno, sin lo anulado ni los abonos de fiado (esos los da {@link FiadoDAO}). */
    TotalesDinero totalesDelTurno(long turnoId);

    /** Del más reciente al más antiguo; incluye lo anulado (con su marca). */
    List<MovimientoDinero> delTurno(long turnoId);

    /** Como {@link #delTurno}, de un periodo: {@code desde} incluido, {@code hasta} excluido. */
    List<MovimientoDinero> entre(String desde, String hasta);

    /** Detalles ya usados en ese concepto, del más usado al menos, para no volver a escribirlos. */
    List<String> detallesUsados(Concepto concepto, int limite);
}
