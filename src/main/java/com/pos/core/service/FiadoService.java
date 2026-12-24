package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.dao.DineroDAO;
import com.pos.core.dao.FiadoDAO;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Contacto;
import com.pos.core.model.Evento;
import com.pos.core.model.Fiado.Abono;
import com.pos.core.model.Fiado.Cuenta;
import com.pos.core.model.Fiado.DeVenta;
import com.pos.core.model.Fiado.Movimiento;
import com.pos.core.model.Fiado.Tipo;
import com.pos.core.model.Finanzas.Concepto;
import com.pos.core.model.Finanzas.MovimientoDinero;
import com.pos.core.model.Permiso;
import com.pos.core.model.Usuario;
import com.pos.core.service.AuthService.Autorizacion;
import com.pos.core.service.AuthService.Autorizacion.Operacion;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Fiado: a quién se le fía, cuánto debe cada quien y lo que va abonando.
 *
 * <p>El jefe decide a qué clientes se les fía y hasta cuánto. Una venta fiada cuenta como venta el día que se hace; el
 * abono solo es dinero que entra (en el corte si fue en efectivo), no otra venta ni otra ganancia. Lo que debe un
 * cliente es la suma de sus movimientos y nunca baja de cero.
 */
public class FiadoService {

    /** Movimientos que se muestran en la cuenta de un cliente. */
    public static final int MAX_MOVIMIENTOS = 200;

    private final ConexionBD bd;
    private final FiadoDAO fiado;
    private final DineroService dinero;
    private final DineroDAO dineroDAO;
    private final TurnoService turnos;
    private final Permisos permisos;
    private final BitacoraDAO bitacora;
    private final Clock reloj;

    public FiadoService(ConexionBD bd, FiadoDAO fiado, DineroService dinero, DineroDAO dineroDAO, TurnoService turnos,
                        Permisos permisos, BitacoraDAO bitacora, Clock reloj) {
        this.bd = bd;
        this.fiado = fiado;
        this.dinero = dinero;
        this.dineroDAO = dineroDAO;
        this.turnos = turnos;
        this.permisos = permisos;
        this.bitacora = bitacora;
        this.reloj = reloj;
    }

    // ---------- Cuentas ----------

    /** Clientes a los que se les fía y los que todavía deben, por nombre. */
    public List<Cuenta> cuentas() {
        return bd.enLectura(c -> {
            permisos.exigir(Permiso.FIADO);
            return fiado.cuentas();
        });
    }

    public Cuenta cuenta(long clienteId) {
        return bd.enLectura(c -> {
            permisos.exigir(Permiso.FIADO);
            return exigirCuenta(clienteId);
        });
    }

    /** Lo que se llevó, abonó y devolvió, del más reciente al más antiguo. */
    public List<Movimiento> movimientos(long clienteId) {
        return bd.enLectura(c -> {
            permisos.exigir(Permiso.FIADO);
            return fiado.movimientos(clienteId, MAX_MOVIMIENTOS);
        });
    }

    private Cuenta exigirCuenta(long clienteId) {
        return fiado.cuenta(clienteId)
                .orElseThrow(() -> new ValidacionException("Ese cliente ya no existe. Vuelve a abrir la lista."));
    }

    /**
     * Guarda los datos de un cliente (alta o edición) junto con si se le fía y hasta cuánto. Todo o nada.
     *
     * @param datos          el alta o la edición en el directorio de clientes
     * @param limiteCentavos hasta cuánto puede deber; null = sin límite
     */
    public Contacto guardarCliente(Supplier<Contacto> datos, boolean seLeFia, Long limiteCentavos) {
        if (seLeFia && limiteCentavos != null) {
            DineroService.validarMonto(limiteCentavos, "El límite");
        }
        return bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            Contacto cliente = datos.get();
            Cuenta antes = exigirCuenta(cliente.id());
            Long limite = seLeFia ? limiteCentavos : null;
            if (antes.autorizado() != seLeFia || !java.util.Objects.equals(antes.limiteCentavos(), limite)) {
                fiado.autorizar(cliente.id(), seLeFia, limite);
                bitacora.registrar(jefe.id(), Evento.CAMBIO_CONFIGURACION, cliente.nombre() + ": " + (!seLeFia
                        ? "ya no se le fía" : "se le fía " + (limite == null ? "sin límite" : "hasta " + Dinero.formato(limite))));
            }
            return cliente;
        });
    }

    /** Un cliente que debe no se desactiva: su deuda se perdería de vista. Lo llama el directorio al desactivar. */
    public void exigirSinDeuda(long clienteId) {
        long debe = debe(clienteId);
        if (debe > 0) {
            throw new ValidacionException("Todavía debe " + Dinero.formato(debe) + ": desactívalo cuando no deba. Para no "
                    + "fiarle más, edítalo y quita «Se le puede fiar».");
        }
    }

    // ---------- Vender fiado ----------

    /** Pasa del límite del cliente: hace falta la autorización del jefe. */
    public static class LimiteFiadoException extends ValidacionException {

        public LimiteFiadoException(Cuenta c, long monto) {
            super(c.nombre() + " debe " + Dinero.formato(c.debeCentavos()) + " y se le fía hasta "
                    + Dinero.formato(c.limiteCentavos()) + ". Con estos " + Dinero.formato(monto) + " debería "
                    + Dinero.formato(c.debeCentavos() + monto) + ".");
        }
    }

    /** Permiso ya comprobado para fiar un monto a un cliente en la venta que se está cobrando. */
    record Fiar(Cuenta cuenta, long montoCentavos, Usuario quien, Usuario autorizo, String nota) {
    }

    /** Se llama dentro de la transacción del cobro, justo antes de guardar la venta (aquí se gasta la autorización). */
    Fiar exigirQueSePueda(Usuario u, long clienteId, long monto, Autorizacion sobreLimite) {
        permisos.exigir(Permiso.FIADO);
        Cuenta c = exigirCuenta(clienteId);
        if (!c.sePuedeFiar()) {
            throw new ValidacionException("El jefe no ha autorizado fiarle a " + c.nombre() + ".");
        }
        if (c.limiteCentavos() == null || c.debeCentavos() + monto <= c.limiteCentavos()) {
            return new Fiar(c, monto, u, null, "");
        }
        if (sobreLimite == null) {
            throw new LimiteFiadoException(c, monto);
        }
        permisos.exigirJefeActivo(sobreLimite);
        Usuario jefe = sobreLimite.consumir(Operacion.FIAR_DE_MAS, reloj.instant());
        return new Fiar(c, monto, u, jefe, sobreLimite.notaBitacora());
    }

    /** Anota lo fiado en la cuenta, dentro de la transacción del cobro. */
    void cargar(Fiar f, long ventaId, long folio, long turnoId, String fecha) {
        fiado.insertar(f.cuenta().clienteId(), Tipo.VENTA, f.montoCentavos(), ventaId, null, turnoId, null, "",
                f.quien().id(), fecha);
        if (f.autorizo() != null) {
            bitacora.registrar(f.quien().id(), f.autorizo().id(), Evento.FIADO_SOBRE_LIMITE, "Folio " + folio + ": "
                    + Dinero.formato(f.montoCentavos()) + " a " + f.cuenta().nombre() + ", que se le fía hasta "
                    + Dinero.formato(f.cuenta().limiteCentavos()) + f.nota());
        }
    }

    // ---------- Devolver algo fiado ----------

    /** Lo que se fió en esa venta (sin comprobar permisos: es parte de la devolución). */
    Optional<DeVenta> deVenta(long ventaId) {
        return fiado.deVenta(ventaId);
    }

    long debe(long clienteId) {
        return fiado.cuenta(clienteId).map(Cuenta::debeCentavos).orElse(0L);
    }

    /** Baja la deuda por una devolución, dentro de su transacción. */
    void descontar(long ventaId, long monto, long folio, Usuario u, long turnoId, String fecha) {
        DeVenta v = fiado.deVenta(ventaId).orElseThrow();
        fiado.insertar(v.clienteId(), Tipo.DEVOLUCION, -monto, ventaId, null, turnoId, null, "", u.id(), fecha);
    }

    // ---------- Abonos ----------

    /**
     * Recibe un abono. En efectivo entra al cajón (hace falta la caja abierta) y cuenta en el corte; con tarjeta o
     * transferencia queda anotado aparte.
     *
     * @throws ValidacionException si es más de lo que debe, o si es en efectivo y la caja está cerrada
     */
    public Abono abonar(long clienteId, long montoCentavos, MetodoPago metodo) {
        if (metodo == null || metodo == MetodoPago.FIADO) {
            throw new ValidacionException("Elige con qué está pagando.");
        }
        DineroService.validarMonto(montoCentavos, "El abono");
        return bd.enTransaccion(c -> {
            Usuario u = permisos.exigir(Permiso.FIADO);
            Cuenta cuenta = exigirCuenta(clienteId);
            if (cuenta.debeCentavos() == 0) {
                throw new ValidacionException(cuenta.nombre() + " no debe nada.");
            }
            if (montoCentavos > cuenta.debeCentavos()) {
                throw new ValidacionException(cuenta.nombre() + " debe " + Dinero.formato(cuenta.debeCentavos())
                        + ": el abono no puede ser mayor. Si pagó con más, anota solo lo que se queda en la caja.");
            }
            boolean efectivo = metodo == MetodoPago.EFECTIVO;
            Long turnoId = efectivo ? Long.valueOf(turnos.exigirAbierto().id())
                    : turnos.abierto().map(t -> t.id()).orElse(null);
            String fecha = Fechas.marca(reloj);
            MovimientoDinero entrada = dinero.mover(u, Concepto.ABONO, montoCentavos, cuenta.nombre()
                    + (efectivo ? "" : " (" + metodo.etiqueta().toLowerCase() + ")"), null, efectivo, fecha);
            long id = fiado.insertar(clienteId, Tipo.ABONO, -montoCentavos, null, entrada.id(), turnoId, metodo, "",
                    u.id(), fecha);
            return new Abono(id, cuenta.nombre(), montoCentavos, metodo, cuenta.debeCentavos(),
                    cuenta.debeCentavos() - montoCentavos);
        });
    }

    /**
     * Anula un abono mal capturado: el cliente vuelve a deber y, si fue en efectivo, sale de la cuenta del corte.
     *
     * @param dineroId la entrada de dinero del abono
     * @throws ValidacionException si ya se hizo el corte de ese turno
     */
    public void anularAbono(long dineroId, Autorizacion autorizacion) {
        bd.enTransaccion(c -> {
            Usuario quien = permisos.exigirUsuario();
            MovimientoDinero m = dineroDAO.buscar(dineroId)
                    .orElseThrow(() -> new ValidacionException("Ese abono ya no existe."));
            Movimiento abono = fiado.abonoDe(dineroId).orElseThrow();
            dinero.exigirAnulable(m);
            if (fiado.conCorte(abono.id())) {
                throw new ValidacionException("El corte de ese turno ya se hizo y no se cambia. El jefe puede corregir lo "
                        + "que debe el cliente en su cuenta.");
            }
            permisos.exigirJefeActivo(autorizacion);
            Usuario jefe = autorizacion.consumir(Operacion.ANULAR_DINERO, reloj.instant());
            dinero.anular(m, quien, jefe, autorizacion.notaBitacora());
            fiado.anular(abono.id(), Fechas.marca(reloj));
            return null;
        });
    }

    /**
     * El jefe corrige lo que debe un cliente: lo que ya debía en la libreta de papel, un error o una parte que perdona.
     * No es dinero que entre o salga, ni cambia ventas o ganancia.
     *
     * @param vistoCentavos lo que decía la pantalla; si cambió mientras tanto, no se guarda
     * @param debeCentavos  lo que debe en realidad
     */
    public Cuenta ajustar(long clienteId, long vistoCentavos, long debeCentavos, String motivo) {
        if (debeCentavos < 0 || debeCentavos > DineroService.MAX_MONTO_CENTAVOS) {
            throw new ValidacionException("Lo que debe va de $0.00 a " + Dinero.formato(DineroService.MAX_MONTO_CENTAVOS) + ".");
        }
        String m = DineroService.limpiar(motivo);
        if (m.isEmpty()) {
            throw new ValidacionException("Escribe por qué cambia (por ejemplo: lo que debía en la libreta).");
        }
        return bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            Cuenta antes = exigirCuenta(clienteId);
            if (antes.debeCentavos() != vistoCentavos) {
                throw new ValidacionException("Mientras tanto cambió lo que debe " + antes.nombre() + ": ahora son "
                        + Dinero.formato(antes.debeCentavos()) + ". Revísalo y vuelve a intentarlo.");
            }
            if (debeCentavos == antes.debeCentavos()) {
                throw new ValidacionException("Ya debe " + Dinero.formato(debeCentavos) + ": no hay nada que corregir.");
            }
            fiado.insertar(clienteId, Tipo.AJUSTE, debeCentavos - antes.debeCentavos(), null, null, null, null, m,
                    jefe.id(), Fechas.marca(reloj));
            bitacora.registrar(jefe.id(), Evento.FIADO_AJUSTADO, antes.nombre() + ": "
                    + Dinero.formato(antes.debeCentavos()) + " → " + Dinero.formato(debeCentavos) + " (" + m + ")");
            return exigirCuenta(clienteId);
        });
    }
}
