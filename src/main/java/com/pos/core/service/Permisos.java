package com.pos.core.service;

import com.pos.core.dao.PermisoDAO;
import com.pos.core.dao.UsuarioDAO;
import com.pos.core.model.Permiso;
import com.pos.core.model.Usuario;
import com.pos.core.session.Sesion;

/**
 * Verificación de roles en la capa de servicio.
 *
 * <p>Las pantallas ya esconden lo que un cajero no debe ver, pero la regla se valida aquí
 * también. El actor <b>siempre</b> sale de la sesión iniciada (nunca de un parámetro que
 * pudiera venir alterado) y se relee de la base de datos, porque pudo haber sido desactivado.
 * Llamar dentro de la transacción de la operación para que la comprobación y la escritura
 * vean el mismo estado.
 */
public class Permisos {

    /**
     * Ordena las revocaciones de acceso (cambiar el PIN o la contraseña, desactivar o reactivar: suben la versión de
     * sesión) con la publicación de archivos fuera de OKZO (Excel, respaldo manual). Una publicación toma el lado de
     * lectura mientras comprueba al jefe y escribe el archivo; una revocación, el de escritura mientras confirma. Así,
     * o el archivo aparece antes de que la revocación se confirme, o la publicación ve la revocación y no publica.
     * Justa (en orden de llegada): una revocación no espera más que a las publicaciones que ya estaban en curso.
     */
    private static final java.util.concurrent.locks.ReentrantReadWriteLock REVOCACIONES =
            new java.util.concurrent.locks.ReentrantReadWriteLock(true);

    private final UsuarioDAO usuarios;
    /** null solo en {@link AuthService}, que comprueba usuarios y jefes, nunca permisos de cajero. */
    private final PermisoDAO concedidos;

    public Permisos(UsuarioDAO usuarios, PermisoDAO concedidos) {
        this.usuarios = usuarios;
        this.concedidos = concedidos;
    }

    /** Solo para comprobar usuario o jefe (sin permisos de cajero). */
    Permisos(UsuarioDAO usuarios) {
        this(usuarios, null);
    }

    /**
     * Cuánto espera una revocación a que termine la publicación en curso. Una publicación normal tarda milésimas;
     * si se pasa (una memoria USB lenta), el jefe recibe un aviso en lugar de una ventana congelada.
     */
    static volatile java.time.Duration esperaRevocacion = java.time.Duration.ofSeconds(3);

    /**
     * Confirma un cambio que revoca accesos (sube {@code version_sesion}) sin cruzarse con una publicación en curso.
     * Se llama <b>fuera</b> de toda transacción (el cambio abre la suya dentro del candado; se comprueba).
     *
     * @throws ValidacionException si una publicación no terminó a tiempo (no se cambió nada)
     */
    public static <T> T revocando(com.pos.core.db.ConexionBD bd, java.util.function.Supplier<T> cambio) {
        if (bd.enTransaccionActiva()) {
            throw new IllegalStateException("revocando() debe llamarse fuera de una transacción");
        }
        boolean tomado;
        try {
            tomado = REVOCACIONES.writeLock().tryLock(esperaRevocacion.toMillis(),
                    java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ValidacionException("Se interrumpió el cambio antes de guardarlo: no se cambió nada.");
        }
        if (!tomado) {
            throw new ValidacionException("Se está guardando un archivo (Excel o respaldo). Espera a que termine y "
                    + "vuelve a intentarlo: no se cambió nada.");
        }
        try {
            return cambio.get();
        } finally {
            REVOCACIONES.writeLock().unlock();
        }
    }

    /** Para pruebas: ese hilo está formado esperando el candado de revocaciones. */
    static boolean esperandoCandado(Thread hilo) {
        return REVOCACIONES.hasQueuedThread(hilo);
    }

    /** Un paso de publicación (escribir un archivo). */
    @FunctionalInterface
    public interface Publicar {
        void hacer() throws java.io.IOException;
    }

    /**
     * Para publicar un archivo con datos de la tienda: relee al jefe de la sesión (activo y con la misma versión de
     * sesión) y, si sigue vigente, corre {@code paso} sin que ninguna revocación pueda confirmarse mientras tanto.
     * Las consultas a la base se hacen aquí, fuera del candado de {@link Sesion} (el que espera «Cerrar sesión»).
     *
     * @return false si el jefe ya no es vigente (no se corrió el paso)
     */
    public boolean siElJefeSigueVigente(Publicar paso) throws java.io.IOException {
        REVOCACIONES.readLock().lock();
        try {
            try {
                exigirJefe();
            } catch (ValidacionException e) {
                return false;
            }
            paso.hacer();
            return true;
        } finally {
            REVOCACIONES.readLock().unlock();
        }
    }

    /**
     * @return el usuario de la sesión (cajero o jefe), leído de nuevo desde la base de datos
     * @throws ValidacionException si no hay sesión o el usuario ya no está activo
     */
    public Usuario exigirUsuario() {
        Sesion.Vigente s = Sesion.vigente().orElseThrow(() -> new ValidacionException("Inicia sesión para hacer esto."));
        Usuario u = usuarios.buscarPorId(s.usuario().id())
                .filter(Usuario::activo)
                .orElseThrow(() -> new ValidacionException("Tu usuario ya no está activo. Avisa al jefe."));
        exigirSesionVigente(u, s);
        return u;
    }

    /**
     * Comprueba que el jefe de una autorización siga activo y con el mismo acceso que cuando autorizó: si después
     * se desactivó, se reactivó o cambió su contraseña (sube su versión de sesión), la autorización ya no vale.
     *
     * @throws ValidacionException si ya no es un jefe activo o su acceso cambió
     */
    public Usuario exigirJefeActivo(AuthService.Autorizacion autorizacion) {
        int jefeId = autorizacion.jefe().id();
        if (autorizacion.propia()) {
            // Confirmación sin contraseña: solo vale si quien opera es ese mismo jefe
            Sesion.Vigente s = Sesion.vigente().orElse(null);
            if (s == null || s.usuario().id() != jefeId) {
                throw new ValidacionException("La autorización ya no es válida. Pide de nuevo la contraseña del jefe.");
            }
        }
        return usuarios.buscarPorId(jefeId)
                .filter(Usuario::activo)
                .filter(Usuario::esJefe)
                .filter(j -> usuarios.versionSesion(jefeId) == autorizacion.versionJefe())
                .orElseThrow(() -> new ValidacionException("La autorización ya no es válida. Pide de nuevo la contraseña del jefe."));
    }

    /**
     * @return el jefe de la sesión, leído de nuevo desde la base de datos
     * @throws ValidacionException si no hay sesión o quien la inició no es un jefe activo
     */
    public Usuario exigirJefe() {
        Sesion.Vigente s = Sesion.vigente()
                .orElseThrow(() -> new ValidacionException("Inicia sesión como jefe para hacer esto."));
        Usuario u = usuarios.buscarPorId(s.usuario().id())
                .filter(Usuario::activo)
                .filter(Usuario::esJefe)
                .orElseThrow(() -> new ValidacionException("Solo el jefe puede hacer esto."));
        exigirSesionVigente(u, s);
        return u;
    }

    /**
     * El usuario de la sesión, si puede hacer eso: el jefe siempre; un cajero, si el jefe se lo permitió. Se lee de la
     * base en cada operación (llamar dentro de su transacción): un permiso que el jefe quita vale al instante.
     *
     * @throws ValidacionException si no hay sesión, el usuario ya no está activo o no tiene el permiso
     */
    public Usuario exigir(Permiso permiso) {
        Usuario u = exigirUsuario();
        if (u.esJefe() || concedidosA(u).contains(permiso)) {
            return u;
        }
        throw new ValidacionException("No tienes permiso para " + permiso.accion() + ". Pídeselo al jefe.");
    }

    /**
     * Lo que puede hacer quien tiene la sesión, para que la pantalla muestre solo eso (el servicio lo vuelve a exigir
     * en cada operación). El jefe, todo; sin sesión vigente, nada.
     */
    public java.util.Set<Permiso> deLaSesion() {
        try {
            Usuario u = exigirUsuario();
            return u.esJefe() ? java.util.EnumSet.allOf(Permiso.class) : concedidosA(u);
        } catch (ValidacionException e) {
            return java.util.EnumSet.noneOf(Permiso.class);
        }
    }

    /** ¿{@code u} puede hacer eso? El jefe siempre; un cajero, si el jefe se lo permitió. */
    public boolean puede(Usuario u, Permiso permiso) {
        return u.esJefe() || concedidosA(u).contains(permiso);
    }

    /**
     * Como {@link #exigir(Permiso)}, con cualquiera de varios permisos (p. ej. editar un producto: sus datos o su
     * precio). Si no tiene ninguno, el aviso nombra el primero.
     */
    public Usuario exigirAlguno(Permiso primero, Permiso... otros) {
        Usuario u = exigirUsuario();
        if (puede(u, primero) || java.util.Arrays.stream(otros).anyMatch(p -> puede(u, p))) {
            return u;
        }
        throw new ValidacionException("No tienes permiso para " + primero.accion() + ". Pídeselo al jefe.");
    }

    /** El jefe y quien puede cambiar precios y costos ven los costos; los demás cajeros, no. */
    public boolean veCostos(Usuario u) {
        return u.esJefe() || concedidosA(u).contains(Permiso.PRECIOS_Y_COSTOS);
    }

    /** El producto tal como lo puede ver {@code u}: sin costo si no le toca verlo. */
    public com.pos.core.model.Producto paraVer(com.pos.core.model.Producto p, Usuario u) {
        return veCostos(u) ? p : sinCosto(p);
    }

    /** Copia del producto con el costo en 0 (lo que ve un cajero sin «Cambiar precios y costos»). */
    public static com.pos.core.model.Producto sinCosto(com.pos.core.model.Producto p) {
        return new com.pos.core.model.Producto(p.id(), p.codigoBarras(), p.nombre(), p.categoriaId(), p.proveedorId(),
                p.unidad(), p.precioCentavos(), 0, p.existencia(), p.stockMinimo(), p.esAlcohol(), p.activo(),
                p.porAprobar(), p.mayoreoCentavos());
    }

    private java.util.Set<Permiso> concedidosA(Usuario u) {
        if (concedidos == null) {
            throw new IllegalStateException("Estos Permisos no leen permisos de cajero");
        }
        return concedidos.de(u.id());
    }

    /**
     * Usuario de la sesión aunque ya no esté activo: solo para conservar la venta en pantalla al cerrar
     * sesión (pausarla), para que una baja no la pierda ni deje a Caja sin salida.
     */
    Usuario usuarioParaSalir() {
        Sesion.Vigente s = Sesion.vigente().orElseThrow(() -> new ValidacionException("Inicia sesión para hacer esto."));
        return usuarios.buscarPorId(s.usuario().id())
                .orElseThrow(() -> new ValidacionException("Tu usuario ya no existe."));
    }

    /** Sesión que pidió el trabajo que corre en este hilo (segundo plano); null = la actual. */
    private static final ThreadLocal<String> SESION_DEL_TRABAJO = new ThreadLocal<>();

    /**
     * Corre {@code trabajo} ligado al inicio de sesión que lo pidió: si mientras tanto se cerró esa sesión (o
     * entró otra persona), toda comprobación de permisos falla y no se guarda nada a nombre de otro.
     */
    public static <T> T enSesion(String sesionId, java.util.function.Supplier<T> trabajo) {
        SESION_DEL_TRABAJO.set(sesionId);
        try {
            return trabajo.get();
        } finally {
            SESION_DEL_TRABAJO.remove();
        }
    }

    /** La sesión a la que está ligado el trabajo de este hilo, o la vigente si no hay ninguna. */
    public static String sesionDelTrabajo() {
        String s = SESION_DEL_TRABAJO.get();
        return s != null ? s : Sesion.id();
    }

    /** Si el jefe cambió el acceso del usuario (baja, alta o secreto) desde que entró, esta sesión ya no vale. */
    private void exigirSesionVigente(Usuario u, Sesion.Vigente s) {
        String delTrabajo = SESION_DEL_TRABAJO.get();
        if (delTrabajo != null && !delTrabajo.equals(s.id())) {
            throw new ValidacionException("Se cerró la sesión que pidió esto mientras se hacía: no se guardó nada.");
        }
        Integer version = s.version();
        if (version != null && version != usuarios.versionSesion(u.id())) {
            throw new ValidacionException("Tu sesión ya no es válida (el jefe cambió tu acceso). Vuelve a iniciar sesión.");
        }
    }
}
