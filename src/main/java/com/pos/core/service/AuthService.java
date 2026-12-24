package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.dao.UsuarioDAO;
import com.pos.core.dao.UsuarioDAO.EstadoAcceso;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.Evento;
import com.pos.core.model.Usuario;
import com.pos.core.session.Sesion;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Autenticación (login) y autorización del jefe para operaciones delicadas.
 *
 * <p>Protección contra adivinar: tras {@value #MAX_INTENTOS} fallos seguidos, la cuenta queda
 * bloqueada {@link #BLOQUEO}. El conteo se guarda en la base de datos, así que reiniciar la
 * app no lo borra. Un PIN de 4 dígitos tiene solo 10,000 combinaciones: este freno es indispensable.
 *
 * <p>Cada intento (comprobar bloqueo, verificar, sumar el fallo, bloquear y registrar en
 * bitácora) se decide en una sola transacción IMMEDIATE: queda serializado aunque hubiera dos
 * ventanas abiertas, nadie puede borrar un bloqueo vigente y el bloqueo nunca se guarda sin su
 * evento. El rechazo se comunica después de confirmar la escritura.
 */
public class AuthService {

    public static final int MAX_INTENTOS = 5;
    public static final Duration BLOQUEO = Duration.ofSeconds(30);

    private final ConexionBD bd;
    private final UsuarioDAO usuarios;
    private final BitacoraDAO bitacora;
    private final Clock reloj;

    public AuthService(ConexionBD bd, UsuarioDAO usuarios, BitacoraDAO bitacora, Clock reloj) {
        this.bd = bd;
        this.usuarios = usuarios;
        this.bitacora = bitacora;
        this.reloj = reloj;
    }

    /**
     * Usuario autenticado y su versión de sesión, leídas en la misma transacción que verificó la credencial:
     * si el jefe lo desactiva y reactiva justo después, la sesión que nace con esta versión ya no vale.
     */
    public record Acceso(Usuario usuario, int versionSesion) {
    }

    /**
     * Verifica el PIN o la contraseña del usuario elegido en el login.
     *
     * @return el usuario autenticado
     * @throws ValidacionException con un mensaje listo para mostrar
     */
    public Usuario autenticar(int usuarioId, String secreto) {
        return entrar(usuarioId, secreto).usuario();
    }

    /**
     * Como {@link #autenticar}, pero devuelve también la versión de sesión para {@code Sesion.iniciar}.
     * Es lo que usa el login.
     */
    public Acceso entrar(int usuarioId, String secreto) {
        Usuario usuario = usuarios.buscarPorId(usuarioId)
                .filter(Usuario::activo)
                .orElseThrow(() -> new ValidacionException("Este usuario no está disponible."));

        // Un PIN incompleto es un error de captura, no un intento: no se cuenta
        if (!usuario.esJefe() && !Secretos.esPinBienFormado(secreto)) {
            throw new ValidacionException("Escribe los " + Secretos.LONGITUD_PIN + " dígitos del PIN.");
        }
        if (usuario.esJefe() && (secreto == null || secreto.isEmpty())) {
            throw new ValidacionException("Escribe la contraseña.");
        }
        // Decisión completa en UNA transacción IMMEDIATE: comprobar bloqueo, verificar y
        // registrar el resultado. Así otra ventana no puede borrar un bloqueo recién puesto.
        Decision d = bd.enTransaccion(c -> {
            // Se relee dentro de la transacción: pudo desactivarse, o cambiar su PIN o contraseña, justo antes
            Usuario vigente = usuarios.buscarPorId(usuarioId).filter(Usuario::activo).orElse(null);
            if (vigente == null) {
                return Decision.NO_DISPONIBLE;
            }
            Duration restante = restanteBloqueo(vigente);
            if (restante != null) {
                return Decision.bloqueado(restante);
            }
            if (coincide(vigente, secreto)) {
                usuarios.guardarEstadoAcceso(vigente.id(), EstadoAcceso.LIMPIO);
                return Decision.aceptado(vigente, usuarios.versionSesion(vigente.id()));
            }
            return registrarFallo(vigente) ? Decision.bloqueado(BLOQUEO) : Decision.RECHAZADO;
        });
        // El rechazo se comunica después de confirmar la escritura
        return switch (d.resultado()) {
            case ACEPTADO -> new Acceso(d.usuario(), d.version());
            case BLOQUEADO -> throw new ValidacionException(mensajeBloqueo(d.restante()));
            case RECHAZADO -> throw new ValidacionException(usuario.esJefe() ? "Contraseña incorrecta." : "PIN incorrecto.");
            case NO_DISPONIBLE -> throw new ValidacionException("Este usuario no está disponible.");
        };
    }

    /**
     * Autoriza una operación delicada (cancelar venta, devolución…) con la contraseña de
     * cualquier jefe activo. Comparte el bloqueo por intentos con el login de cada jefe.
     *
     * <p><b>Contrato:</b> llamar <i>antes</i> de abrir la transacción de la operación, nunca dentro.
     * Si se llamara dentro, un fallo revertiría también el intento registrado y se podría
     * adivinar sin freno. La operación guarda luego en su bitácora el id del jefe que autorizó.
     *
     * <p>Un fallo cuenta para todos los jefes activos: así nadie puede adivinar sin límite. Como
     * consecuencia aceptada (una sola caja, bloqueo de 30 s), cinco fallos seguidos desde Caja
     * bloquean también el login del jefe; cada fallo queda en la bitácora.
     *
     * @param operacion la operación concreta que se autoriza (no sirve para otra)
     * @return autorización de un solo uso (vence en {@link Autorizacion#VIGENCIA}) con el jefe que autorizó
     */
    public Autorizacion autorizarJefe(String contrasena, Autorizacion.Operacion operacion) {
        if (bd.enTransaccionActiva()) {
            throw new IllegalStateException("autorizarJefe() debe llamarse fuera de una transacción");
        }
        if (!Sesion.activa()) {
            throw new ValidacionException("Inicia sesión para pedir la autorización del jefe.");
        }
        if (contrasena == null || contrasena.isEmpty()) {
            throw new ValidacionException("Escribe la contraseña del jefe.");
        }
        Decision d = bd.enTransaccion(c -> {
            // Quien pide la autorización debe seguir activo y con su sesión vigente: una sesión revocada no puede
            // gastar intentos (ni bloquear a los jefes). Se comprueba antes de tocar los contadores.
            new Permisos(usuarios).exigirUsuario();
            List<Usuario> disponibles = usuarios.listarJefesActivos().stream()
                    .filter(j -> restanteBloqueo(j) == null)
                    .toList();
            if (disponibles.isEmpty()) {
                return Decision.bloqueado(null);
            }
            for (Usuario jefe : disponibles) {
                if (coincide(jefe, contrasena)) {
                    usuarios.guardarEstadoAcceso(jefe.id(), EstadoAcceso.LIMPIO);
                    // La autorización guarda la versión de acceso del jefe: si cambia su contraseña o lo desactivan
                    // antes de usarla, ya no vale
                    return Decision.aceptado(jefe, usuarios.versionSesion(jefe.id()));
                }
            }
            // Nadie coincide: cuenta como fallo para cada jefe y queda registrado
            boolean alguno = false;
            for (Usuario jefe : disponibles) {
                alguno |= registrarFallo(jefe);
            }
            Integer quien = Sesion.activa() ? Sesion.usuario().id() : null;
            bitacora.registrar(quien, Evento.AUTORIZACION_FALLIDA, "Contraseña del jefe incorrecta");
            return alguno ? Decision.bloqueado(BLOQUEO) : Decision.RECHAZADO;
        });
        return switch (d.resultado()) {
            case ACEPTADO -> new Autorizacion(d.usuario(), d.version(), operacion, Sesion.id(), reloj.instant(), false);
            case BLOQUEADO -> throw new ValidacionException(d.restante() == null
                    ? "Autorización bloqueada por intentos fallidos. Espera unos segundos."
                    : mensajeBloqueo(d.restante()));
            case RECHAZADO -> throw new ValidacionException("Contraseña del jefe incorrecta.");
            case NO_DISPONIBLE -> throw new IllegalStateException("No aplica a la autorización");
        };
    }

    /**
     * Cuando quien está en sesión ya es un jefe activo (vende en su caja), la autorización es una confirmación: no
     * se vuelve a pedir su contraseña. El servicio relee al jefe (activo, jefe y la misma versión de sesión) y la
     * autorización sale a su nombre, marcada como propia para la bitácora. Mismo contrato que {@link #autorizarJefe}:
     * fuera de la transacción de la operación, de un solo uso, para esa operación y esa sesión.
     *
     * Solo para cancelar (una venta en curso o en pausa): una devolución saca efectivo y sigue pidiendo la
     * contraseña del jefe aunque sea él quien la hace.
     *
     * @throws ValidacionException si la sesión no es de un jefe activo
     * @throws IllegalArgumentException si la operación no es una cancelación
     */
    public Autorizacion confirmarComoJefe(Autorizacion.Operacion operacion) {
        if (!operacion.confirmablePorElJefe()) {
            throw new IllegalArgumentException(operacion + " pide la contraseña del jefe");
        }
        if (bd.enTransaccionActiva()) {
            throw new IllegalStateException("confirmarComoJefe() debe llamarse fuera de una transacción");
        }
        Decision d = bd.enLectura(c -> {
            Usuario jefe = new Permisos(usuarios).exigirJefe();
            return Decision.aceptado(jefe, usuarios.versionSesion(jefe.id()));
        });
        return new Autorizacion(d.usuario(), d.version(), operacion, Sesion.id(), reloj.instant(), true);
    }

    /**
     * Permiso del jefe para <b>una</b> operación delicada.
     *
     * <ul>
     *   <li>Solo {@link AuthService} puede crearla (constructor privado de esta clase anidada).</li>
     *   <li>Es para una operación concreta y para el <b>inicio de sesión</b> que la pidió (si el mismo
     *       usuario cierra sesión y vuelve a entrar, ya no vale).</li>
     *   <li>Es de un solo uso y vence a los {@link #VIGENCIA} (desde ese instante ya no vale).</li>
     *   <li>Guarda la versión de acceso del jefe: si después cambia su contraseña o lo desactivan, ya no vale.</li>
     * </ul>
     */
    public static final class Autorizacion {

        public static final Duration VIGENCIA = Duration.ofMinutes(2);

        /** Operaciones que requieren la contraseña del jefe. */
        public enum Operacion {
            CANCELAR_VENTA, CANCELAR_PAUSADA, DEVOLUCION,
            /** Anular una entrada o salida de dinero, o una compra, que se capturó mal. */
            ANULAR_DINERO,
            /** Fiar aunque el cliente pase de su límite. */
            FIAR_DE_MAS;

            /** El jefe en sesión puede confirmarla sin contraseña (lo que solo deshace algo: no sale efectivo). */
            public boolean confirmablePorElJefe() {
                return this != DEVOLUCION;
            }
        }

        private final Usuario jefe;
        private final int versionJefe;
        private final Operacion operacion;
        private final String sesionId;
        private final Instant emitida;
        /** El jefe en sesión confirmó su propia operación (sin contraseña). */
        private final boolean propia;
        private boolean usada;

        private Autorizacion(Usuario jefe, int versionJefe, Operacion operacion, String sesionId, Instant emitida,
                             boolean propia) {
            this.jefe = jefe;
            this.versionJefe = versionJefe;
            this.propia = propia;
            this.operacion = operacion;
            this.sesionId = sesionId;
            this.emitida = emitida;
        }

        /** Jefe que autorizó (para mostrarlo). */
        public Usuario jefe() {
            return jefe;
        }

        public Operacion operacion() {
            return operacion;
        }

        /** Versión de acceso del jefe al autorizar ({@link Permisos#exigirJefeActivo} la compara al usarla). */
        int versionJefe() {
            return versionJefe;
        }

        /** @return true si la confirmó el propio jefe en sesión (sin contraseña) */
        public boolean propia() {
            return propia;
        }

        /** Lo que la bitácora agrega al detalle para distinguir cómo se autorizó. */
        String notaBitacora() {
            return propia ? " · confirmó el jefe en sesión" : "";
        }

        /**
         * La marca como usada. La llaman los servicios de caja como <b>último paso antes de escribir</b>,
         * después de validar todo (así un error corregible no obliga a pedir otra vez la contraseña).
         *
         * @return el jefe que autorizó
         * @throws ValidacionException si es para otra operación u otra sesión, ya se usó o ya venció
         */
        Usuario consumir(Operacion paraQue, Instant ahora) {
            if (paraQue != operacion) {
                throw new ValidacionException("Esta autorización es para otra operación. Pide de nuevo la contraseña del jefe.");
            }
            if (sesionId == null || !Objects.equals(Sesion.id(), sesionId)) {
                throw new ValidacionException("La autorización era para otra sesión. Pide de nuevo la contraseña del jefe.");
            }
            if (usada) {
                throw new ValidacionException("Esta autorización ya se usó. Pide de nuevo la contraseña del jefe.");
            }
            if (!ahora.isBefore(emitida.plus(VIGENCIA))) {
                throw new ValidacionException("La autorización venció. Pide de nuevo la contraseña del jefe.");
            }
            usada = true;
            return jefe;
        }
    }

    /** Resultado de un intento, decidido dentro de la transacción y comunicado después. */
    private record Decision(Resultado resultado, Usuario usuario, int version, Duration restante) {

        static final Decision RECHAZADO = new Decision(Resultado.RECHAZADO, null, 0, null);
        static final Decision NO_DISPONIBLE = new Decision(Resultado.NO_DISPONIBLE, null, 0, null);

        static Decision aceptado(Usuario u, int version) {
            return new Decision(Resultado.ACEPTADO, u, version, null);
        }

        static Decision bloqueado(Duration restante) {
            return new Decision(Resultado.BLOQUEADO, null, 0, restante);
        }
    }

    private enum Resultado { ACEPTADO, RECHAZADO, BLOQUEADO, NO_DISPONIBLE }

    /** Tiempo que falta para desbloquear, o null si no está bloqueado. */
    private Duration restanteBloqueo(Usuario usuario) {
        Instant hasta = usuarios.obtenerEstadoAcceso(usuario.id()).bloqueadoHasta();
        Instant ahora = reloj.instant();
        return hasta != null && ahora.isBefore(hasta) ? Duration.between(ahora, hasta) : null;
    }

    /**
     * Suma un fallo y, al llegar al máximo, bloquea y lo registra. Debe ejecutarse dentro de la
     * misma transacción que comprobó que la cuenta no estaba bloqueada (la abre quien llama), para
     * que comprobación, lectura, escritura y bitácora sean atómicas.
     *
     * @return true si con este fallo la cuenta quedó bloqueada
     */
    private boolean registrarFallo(Usuario usuario) {
        int intentos = usuarios.obtenerEstadoAcceso(usuario.id()).intentos() + 1;
        if (intentos >= MAX_INTENTOS) {
            usuarios.guardarEstadoAcceso(usuario.id(), new EstadoAcceso(0, reloj.instant().plus(BLOQUEO)));
            bitacora.registrar(usuario.id(), Evento.ACCESO_BLOQUEADO,
                    MAX_INTENTOS + " intentos fallidos de " + usuario.nombre());
            return true;
        }
        usuarios.guardarEstadoAcceso(usuario.id(), new EstadoAcceso(intentos, null));
        return false;
    }

    private boolean coincide(Usuario usuario, String secreto) {
        return Secretos.coincide(secreto, usuarios.obtenerHashSecreto(usuario.id()).orElse(null));
    }

    /** Redondea hacia arriba: con 29.2 s restantes dice "30 segundos", nunca "31". */
    private static String mensajeBloqueo(Duration restante) {
        long segundos = (restante.toMillis() + 999) / 1000;
        return "Demasiados intentos. Espera " + segundos + " segundos.";
    }
}
