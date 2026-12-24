package com.pos.core.dao;

import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Fiado.AbonosTurno;
import com.pos.core.model.Fiado.Cuenta;
import com.pos.core.model.Fiado.DeVenta;
import com.pos.core.model.Fiado.Movimiento;
import com.pos.core.model.Fiado.Tipo;
import java.util.List;
import java.util.Optional;

/** La libreta de fiado: a quién se le fía, cuánto debe y cada movimiento de su cuenta. */
public interface FiadoDAO {

    /** Clientes a los que se les puede fiar y los que todavía deben (aunque ya no se les fíe), por nombre. */
    List<Cuenta> cuentas();

    Optional<Cuenta> cuenta(long clienteId);

    /** @param limiteCentavos null = sin límite */
    void autorizar(long clienteId, boolean autorizado, Long limiteCentavos);

    /**
     * @param montoCentavos con signo: positivo = debe más, negativo = debe menos
     * @param ventaId       venta fiada o devuelta, o null
     * @param dineroId      entrada de dinero de un abono, o null
     * @param turnoId       turno abierto en ese momento, o null
     * @param metodo        con qué se abonó, o null
     * @return id
     */
    long insertar(long clienteId, Tipo tipo, long montoCentavos, Long ventaId, Long dineroId, Long turnoId,
                  MetodoPago metodo, String detalle, int usuarioId, String fecha);

    /** Del más reciente al más antiguo, con lo que quedó debiendo después de cada uno; incluye los anulados. */
    List<Movimiento> movimientos(long clienteId, int limite);

    /** El abono de esa entrada de dinero. */
    Optional<Movimiento> abonoDe(long dineroId);

    Optional<Movimiento> movimiento(long id);

    /** Lo que se cargó a la cuenta por esa venta, con lo que quedó debiendo. */
    Optional<Movimiento> cargoDeVenta(long ventaId);

    /** ¿Ya se hizo el corte del turno en que se registró ese movimiento? */
    boolean conCorte(long movimientoId);

    void anular(long movimientoId, String fecha);

    /** Lo que se fió en esa venta, si se fió algo. */
    Optional<DeVenta> deVenta(long ventaId);

    /** Abonos del turno, sin los anulados. */
    AbonosTurno abonosDelTurno(long turnoId);

    /** Lo que deben hoy todos los clientes. */
    long totalPorCobrar();
}
