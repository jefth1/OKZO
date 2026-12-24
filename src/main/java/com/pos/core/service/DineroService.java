package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.dao.DineroDAO;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.Caja.Turno;
import com.pos.core.model.Evento;
import com.pos.core.model.Finanzas.Concepto;
import com.pos.core.model.Finanzas.MovimientoDinero;
import com.pos.core.model.Finanzas.TipoDinero;
import com.pos.core.model.Permiso;
import com.pos.core.model.Usuario;
import com.pos.core.service.AuthService.Autorizacion;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import com.pos.core.util.Textos;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

/**
 * Entradas y salidas de dinero que no son ventas ni devoluciones: gastos, retiros del jefe, cambio que entra y otros
 * ingresos. Los pagos a proveedores pasan por {@link CompraService}, que los anota aquí.
 *
 * <p>Lo que entra o sale <b>de la caja</b> es del turno abierto y cambia el efectivo esperado del corte. El jefe también
 * puede anotar lo que paga con otro dinero (la renta por transferencia): cuenta como gasto, pero en ningún corte.
 */
public class DineroService {

    public static final int MAX_DETALLE = 80;
    /** Límite de sensatez por movimiento: $1,000,000.00. */
    public static final long MAX_MONTO_CENTAVOS = 100_000_000;

    /** Para que la tienda no empiece con la lista vacía; después se ofrecen primero los que ya usó. */
    private static final List<String> GASTOS_COMUNES = List.of("Luz", "Agua", "Renta", "Internet y teléfono", "Sueldos",
            "Bolsas y limpieza", "Gasolina", "Mantenimiento");

    private final ConexionBD bd;
    private final DineroDAO dinero;
    private final TurnoService turnos;
    private final Permisos permisos;
    private final BitacoraDAO bitacora;
    private final Clock reloj;

    public DineroService(ConexionBD bd, DineroDAO dinero, TurnoService turnos, Permisos permisos, BitacoraDAO bitacora,
                         Clock reloj) {
        this.bd = bd;
        this.dinero = dinero;
        this.turnos = turnos;
        this.permisos = permisos;
        this.bitacora = bitacora;
        this.reloj = reloj;
    }

    /**
     * Anota una entrada o salida.
     *
     * @param deLaCaja true = del cajón (turno abierto); false = con otro dinero, solo el jefe
     * @throws ValidacionException si no alcanza el efectivo de la caja, falta decir en qué fue o no hay permiso
     */
    public MovimientoDinero registrar(Concepto concepto, long montoCentavos, String detalle, boolean deLaCaja) {
        if (concepto == null) {
            throw new ValidacionException("Elige el motivo.");
        }
        if (concepto == Concepto.PROVEEDOR) {
            throw new IllegalArgumentException("El pago a un proveedor se registra con CompraService");
        }
        if (concepto == Concepto.ABONO) {
            throw new IllegalArgumentException("Un abono de fiado se registra con FiadoService");
        }
        validarMonto(montoCentavos, "El monto");
        String d = limpiar(detalle);
        if (concepto.exigeDetalle() && d.isEmpty()) {
            throw new ValidacionException(concepto == Concepto.GASTO ? "Escribe en qué se gastó (por ejemplo: luz)."
                    : "Escribe de qué es el dinero que entró.");
        }
        return bd.enTransaccion(c -> {
            Usuario u = permisos.exigir(Permiso.MOVER_DINERO);
            if (!deLaCaja && !u.esJefe()) {
                throw new ValidacionException("Solo el jefe registra dinero que no pasa por la caja.");
            }
            return mover(u, concepto, montoCentavos, d, null, deLaCaja, Fechas.marca(reloj));
        });
    }

    /** Escribe el movimiento dentro de la transacción de quien llama, que ya comprobó el permiso. */
    MovimientoDinero mover(Usuario u, Concepto concepto, long monto, String detalle, Long compraId, boolean deLaCaja,
                           String fecha) {
        Long turnoId = null;
        if (deLaCaja) {
            Turno turno = turnos.exigirAbierto();
            if (concepto.tipo() == TipoDinero.SALIDA) {
                exigirQueAlcance(monto);
            }
            turnoId = turno.id();
        }
        MovimientoDinero m = dinero.buscar(dinero.insertar(turnoId, concepto, monto, detalle, compraId, u.id(), fecha))
                .orElseThrow();
        bitacora.registrar(u.id(), Evento.MOVIMIENTO_DINERO, describir(m));
        return m;
    }

    /** Del cajón no puede salir más de lo que hay: casi siempre es un cero de más o falta anotar una entrada. */
    private void exigirQueAlcance(long monto) {
        long hay = turnos.resumen().esperadoCentavos();
        if (monto > hay) {
            throw new ValidacionException("En la caja hay " + Dinero.formato(Math.max(0, hay)) + " según lo registrado: no "
                    + "alcanza para " + Dinero.formato(monto) + ". Revisa el monto; si metieron más dinero, registra "
                    + "primero la entrada.");
        }
    }

    /** Efectivo que debe haber en la caja ahora mismo. */
    public long efectivoEnCaja() {
        return bd.enLectura(c -> {
            permisos.exigir(Permiso.MOVER_DINERO);
            return turnos.resumen().esperadoCentavos();
        });
    }

    /** Entradas y salidas del turno abierto, de la más reciente a la más antigua. */
    public List<MovimientoDinero> delTurno() {
        return bd.enLectura(c -> {
            permisos.exigir(Permiso.MOVER_DINERO);
            return dinero.delTurno(turnos.exigirAbierto().id());
        });
    }

    /** En qué se gasta: lo que la tienda ya usó primero y después lo más común. */
    public List<String> gastosSugeridos() {
        return bd.enLectura(c -> {
            permisos.exigir(Permiso.MOVER_DINERO);
            List<String> lista = new ArrayList<>(dinero.detallesUsados(Concepto.GASTO, 12));
            GASTOS_COMUNES.stream().filter(g -> lista.stream()
                    .noneMatch(x -> Textos.normalizar(x).equals(Textos.normalizar(g)))).forEach(lista::add);
            return lista;
        });
    }

    /**
     * Anula una entrada o salida que se capturó mal. Sigue en la lista, marcada, y deja de contar.
     *
     * @throws ValidacionException si ya se anuló, si el corte de su turno ya se hizo o si es el pago de una compra
     */
    public void anular(long id, Autorizacion autorizacion) {
        bd.enTransaccion(c -> {
            Usuario quien = permisos.exigirUsuario();
            MovimientoDinero m = dinero.buscar(id).orElseThrow(() -> new ValidacionException("Ese movimiento ya no existe."));
            if (m.compraId() != null) {
                throw new IllegalArgumentException("El pago de una compra se anula con CompraService");
            }
            if (m.concepto() == Concepto.ABONO) {
                throw new IllegalArgumentException("Un abono de fiado se anula con FiadoService");
            }
            exigirAnulable(m);
            permisos.exigirJefeActivo(autorizacion);
            Usuario jefe = autorizacion.consumir(Autorizacion.Operacion.ANULAR_DINERO, reloj.instant());
            anular(m, quien, jefe, autorizacion.notaBitacora());
            return null;
        });
    }

    /** Se puede anular mientras no se haya hecho el corte de su turno y, si era una entrada, siga en la caja. */
    void exigirAnulable(MovimientoDinero m) {
        if (m.anulado()) {
            throw new ValidacionException("Ese movimiento ya estaba anulado.");
        }
        if (!m.turnoAbierto()) {
            throw new ValidacionException("El corte de ese turno ya se hizo y no se cambia. Si el dinero volvió a la caja, "
                    + "regístralo como una entrada.");
        }
        if (m.deCaja() && m.concepto().tipo() == TipoDinero.ENTRADA) {
            exigirQueAlcance(m.montoCentavos());
        }
    }

    void anular(MovimientoDinero m, Usuario quien, Usuario jefe, String nota) {
        dinero.anular(m.id(), jefe.id(), Fechas.marca(reloj));
        bitacora.registrar(quien.id(), jefe.id(), Evento.DINERO_ANULADO, describir(m) + nota);
    }

    static String describir(MovimientoDinero m) {
        return (m.concepto().tipo() == TipoDinero.ENTRADA ? "Entrada" : "Salida") + " de " + Dinero.formato(m.montoCentavos())
                + " · " + m.concepto().etiqueta() + (m.descripcion().isBlank() ? "" : ": " + m.descripcion())
                + (m.deCaja() ? "" : " (no pasó por la caja)");
    }

    static void validarMonto(long centavos, String que) {
        if (centavos <= 0) {
            throw new ValidacionException(que + " debe ser mayor que cero.");
        }
        if (centavos > MAX_MONTO_CENTAVOS) {
            throw new ValidacionException(que + " no puede pasar de " + Dinero.formato(MAX_MONTO_CENTAVOS) + ".");
        }
    }

    static String limpiar(String texto) {
        String limpio = texto == null ? "" : texto.trim().replaceAll("\\s+", " ");
        if (limpio.length() > MAX_DETALLE) {
            throw new ValidacionException("La descripción puede tener hasta " + MAX_DETALLE + " letras.");
        }
        return limpio;
    }
}
