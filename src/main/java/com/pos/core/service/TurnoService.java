package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.dao.DevolucionDAO;
import com.pos.core.dao.DineroDAO;
import com.pos.core.dao.FiadoDAO;
import com.pos.core.dao.TurnoDAO;
import com.pos.core.dao.VentaDAO;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.Caja.DetalleCorte;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.ResumenCorte;
import com.pos.core.model.Caja.Turno;
import com.pos.core.model.Evento;
import com.pos.core.model.Fiado.AbonosTurno;
import com.pos.core.model.Finanzas.TotalesDinero;
import com.pos.core.model.Usuario;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import java.time.Clock;
import java.util.Map;
import java.util.Optional;

/** Apertura y corte de caja. No se vende sin un turno abierto. */
public class TurnoService {

    /** Límite de sensatez para el fondo inicial: $100,000.00. */
    public static final long MAX_FONDO_CENTAVOS = 10_000_000;
    /**
     * Límite técnico del efectivo contado: $10,000,000.00. Es deliberadamente alto: el cajero debe
     * poder capturar lo que realmente contó, aunque el turno haya acumulado mucho efectivo.
     */
    public static final long MAX_CONTADO_CENTAVOS = 1_000_000_000;

    private final ConexionBD bd;
    private final TurnoDAO turnos;
    private final VentaDAO ventas;
    private final DevolucionDAO devoluciones;
    private final DineroDAO dinero;
    private final FiadoDAO fiado;
    private final Permisos permisos;
    private final BitacoraDAO bitacora;
    private final Clock reloj;

    public TurnoService(ConexionBD bd, TurnoDAO turnos, VentaDAO ventas, DevolucionDAO devoluciones,
                        DineroDAO dinero, FiadoDAO fiado, Permisos permisos, BitacoraDAO bitacora, Clock reloj) {
        this.bd = bd;
        this.turnos = turnos;
        this.ventas = ventas;
        this.devoluciones = devoluciones;
        this.dinero = dinero;
        this.fiado = fiado;
        this.permisos = permisos;
        this.bitacora = bitacora;
        this.reloj = reloj;
    }

    /** Turno abierto, si lo hay. Exige sesión (expone fondo y quién abrió). */
    public Optional<Turno> abierto() {
        permisos.exigirUsuario();
        return turnos.abierto();
    }

    /** @throws ValidacionException si no hay sesión o la caja no está abierta */
    public Turno exigirAbierto() {
        permisos.exigirUsuario();
        return turnos.abierto()
                .orElseThrow(SinTurnoException::new);
    }

    /**
     * Turno abierto sin volver a exigir un usuario activo. Solo para pausar la venta en pantalla al cerrar
     * sesión ({@link VentaService#pausarAlSalir}), donde quien llama ya resolvió el permiso.
     */
    Turno exigirAbiertoParaSalir() {
        return turnos.abierto().orElseThrow(SinTurnoException::new);
    }

    /** Abre la caja con el fondo inicial en efectivo. */
    public Turno abrir(long fondoCentavos) {
        validarEfectivo(fondoCentavos, "El fondo inicial", MAX_FONDO_CENTAVOS);
        long id = bd.enTransaccion(c -> {
            Usuario usuario = permisos.exigirUsuario();
            if (turnos.abierto().isPresent()) {
                throw new TurnoYaAbiertoException();
            }
            long nuevo = turnos.abrir(usuario.id(), Fechas.marca(reloj), fondoCentavos);
            bitacora.registrar(usuario.id(), Evento.TURNO_ABIERTO, "Fondo inicial " + Dinero.formato(fondoCentavos));
            return nuevo;
        });
        return turnos.buscar(id).orElseThrow();
    }

    /**
     * Cifras del corte del turno abierto (efectivo esperado, ventas por método, devoluciones),
     * leídas en una sola transacción para que sean coherentes entre sí.
     */
    public ResumenCorte resumen() {
        return bd.enTransaccion(c -> {
            permisos.exigirUsuario();
            return resumen(exigirAbierto());
        });
    }

    /**
     * Cifras de cualquier turno (abierto o cerrado) para el historial de cortes del jefe: cómo se llegó
     * al efectivo esperado y, si ya se cerró, a la diferencia.
     */
    public DetalleCorte detalle(long turnoId) {
        return bd.enLectura(c -> {
            permisos.exigirJefe();
            Turno turno = turnos.buscar(turnoId).orElseThrow(() -> new ValidacionException("Ese corte ya no existe."));
            return new DetalleCorte(turno, resumen(turno));
        });
    }

    /**
     * Cierra el turno con el efectivo contado. La diferencia (sobrante o faltante) queda guardada
     * y en la bitácora. No se puede cerrar con ventas en pausa o reanudadas: se perderían de vista.
     *
     * @param visto           el resumen completo que revisó el cajero (fondo, número de ventas, importe por método,
     *                        devoluciones y esperado); si cualquier cifra ya no coincide (hubo una venta, aunque sea
     *                        con tarjeta, o una devolución después), no se cierra y se pide revisar el actualizado
     * @param contadoCentavos efectivo que contó
     * @return el turno cerrado, con esperado, contado y diferencia
     */
    public Turno cerrar(ResumenCorte visto, long contadoCentavos) {
        long turnoId = visto.turnoId();
        validarEfectivo(contadoCentavos, "El efectivo contado", MAX_CONTADO_CENTAVOS);
        // El turno cerrado se lee en la misma transacción: si algo falla, o se cerró y se devuelve, o no se cerró
        return bd.enTransaccion(c -> {
            Usuario usuario = permisos.exigirUsuario();
            Turno turno = exigirAbierto();
            if (turno.id() != turnoId) {
                throw new ValidacionException("La caja ya no es la del corte que revisaste: abre el corte otra vez.");
            }
            int pendientes = ventas.contarPendientes(turno.id());
            if (pendientes > 0) {
                throw new ValidacionException("Hay " + pendientes + (pendientes == 1 ? " venta" : " ventas")
                        + " en pausa: cóbralas o cancélalas antes del corte.");
            }
            ResumenCorte r = resumen(turno);
            if (!r.equals(visto)) { // todas las cifras, no solo el efectivo esperado
                throw new CorteDesactualizadoException();
            }
            long diferencia = contadoCentavos - r.esperadoCentavos();
            turnos.cerrar(turno.id(), usuario.id(), Fechas.marca(reloj), r.esperadoCentavos(), contadoCentavos,
                    diferencia);
            bitacora.registrar(usuario.id(), Evento.CORTE_CAJA, "Esperado " + Dinero.formato(r.esperadoCentavos())
                    + ", contado " + Dinero.formato(contadoCentavos) + ", diferencia " + textoDiferencia(diferencia));
            return turnos.buscar(turnoId).orElseThrow();
        });
    }

    /** No hay turno abierto (p. ej. otra ventana hizo el corte): la pantalla puede ofrecer la apertura. */
    public static class SinTurnoException extends ValidacionException {

        public SinTurnoException() {
            super("Abre la caja para empezar a vender.");
        }
    }

    /** Otra ventana abrió el turno mientras se mostraba la apertura: se continúa en ese turno. */
    public static class TurnoYaAbiertoException extends ValidacionException {

        public TurnoYaAbiertoException() {
            super("La caja ya está abierta.");
        }
    }

    /** Hubo movimientos entre que el cajero vio el corte y lo confirmó: debe revisarlo otra vez. */
    public static class CorteDesactualizadoException extends ValidacionException {

        public CorteDesactualizadoException() {
            super("Hubo ventas, abonos, devoluciones o entradas y salidas de dinero desde que abriste el corte: revisa las cifras actualizadas y confirma otra vez.");
        }
    }

    private ResumenCorte resumen(Turno turno) {
        Map<MetodoPago, Long> pagos = ventas.pagosPorMetodo(turno.id());
        long efectivoNeto = pagos.get(MetodoPago.EFECTIVO) - ventas.cambioDelTurno(turno.id());
        long devuelto = devoluciones.totalDelTurno(turno.id());
        var cobradas = ventas.cobradasDelTurno(turno.id());
        long totalVendido = cobradas.stream().mapToLong(v -> v.totalCentavos()).sum();
        TotalesDinero movido = dinero.totalesDelTurno(turno.id());
        AbonosTurno abonos = fiado.abonosDelTurno(turno.id());
        return new ResumenCorte(turno.id(), turno.fondoCentavos(), cobradas.size(), totalVendido, efectivoNeto,
                pagos.get(MetodoPago.TARJETA), pagos.get(MetodoPago.TRANSFERENCIA), pagos.get(MetodoPago.FIADO),
                abonos.efectivoCentavos(), abonos.otrosCentavos(), devuelto,
                movido.entradasCentavos(), movido.salidasCentavos(), turno.fondoCentavos() + efectivoNeto
                        + abonos.efectivoCentavos() - devuelto + movido.entradasCentavos() - movido.salidasCentavos());
    }

    /** "$0.00", "sobrante de $5.00" o "faltante de $12.50". */
    public static String textoDiferencia(long diferencia) {
        if (diferencia == 0) {
            return Dinero.formato(0);
        }
        return (diferencia > 0 ? "sobrante de " : "faltante de ") + Dinero.formato(Math.abs(diferencia));
    }

    private static void validarEfectivo(long centavos, String que, long maximo) {
        if (centavos < 0) {
            throw new ValidacionException(que + " no puede ser negativo.");
        }
        if (centavos > maximo) {
            throw new ValidacionException(que + " no puede pasar de " + Dinero.formato(maximo) + ".");
        }
    }
}
