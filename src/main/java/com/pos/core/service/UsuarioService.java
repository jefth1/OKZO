package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.dao.PermisoDAO;
import com.pos.core.dao.UsuarioDAO;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.Evento;
import com.pos.core.model.Permiso;
import com.pos.core.model.Rol;
import com.pos.core.model.Usuario;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Alta y consulta de usuarios con sus reglas de negocio. */
public class UsuarioService {

    public static final int MAX_NOMBRE = 40;

    private final ConexionBD bd;
    private final UsuarioDAO usuarios;
    private final Permisos permisos;
    private final BitacoraDAO bitacora;
    private final PermisoDAO concedidos;

    public UsuarioService(ConexionBD bd, UsuarioDAO usuarios, Permisos permisos, BitacoraDAO bitacora,
                          PermisoDAO concedidos) {
        this.bd = bd;
        this.usuarios = usuarios;
        this.permisos = permisos;
        this.bitacora = bitacora;
        this.concedidos = concedidos;
    }

    /**
     * Otro jefe cambió los permisos mientras se editaban: no se guardó nada. Trae los permisos actuales para que la
     * pantalla los muestre y el jefe decida sobre lo que de verdad hay.
     */
    public static class PermisosCambiados extends ValidacionException {

        private final transient Set<Permiso> actuales;

        PermisosCambiados(String nombre, Set<Permiso> actuales) {
            super("Otro jefe cambió los permisos de " + nombre + " mientras los editabas: ya ves los actuales. "
                    + "Revisa y guarda otra vez.");
            this.actuales = Set.copyOf(actuales);
        }

        public Set<Permiso> actuales() {
            return actuales;
        }
    }

    /** Permisos de cada cajero por id (para la lista de Usuarios del jefe). Un cajero sin permisos no aparece. */
    public Map<Integer, Set<Permiso>> permisosDeCajeros() {
        return bd.enLectura(c -> {
            permisos.exigirJefe();
            return concedidos.deTodos();
        });
    }

    /**
     * El jefe cambia los permisos de un cajero. {@code vistos} son los que tenía la pantalla al abrir: si otro jefe los
     * cambió mientras tanto, no se guarda (se avisa con los actuales). Quitar un permiso vale al instante: cada
     * servicio lo vuelve a leer en su operación.
     *
     * @return los permisos guardados
     * @throws PermisosCambiados si los permisos ya no eran los vistos
     */
    public Set<Permiso> cambiarPermisos(int id, Set<Permiso> vistos, Set<Permiso> nuevos) {
        Set<Permiso> pedidos = nuevos.isEmpty() ? EnumSet.noneOf(Permiso.class) : EnumSet.copyOf(nuevos);
        if (!pedidos.contains(Permiso.VER_INVENTARIO)) {
            pedidos.stream().filter(Permiso::necesitaVer).findFirst().ifPresent(p -> {
                throw new ValidacionException("«" + p.etiqueta() + "» necesita «" + Permiso.VER_INVENTARIO.etiqueta()
                        + "»: marca también esa casilla.");
            });
        }
        return bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            Usuario u = exigir(id);
            if (u.esJefe()) {
                throw new ValidacionException(u.nombre() + " es jefe: ya puede hacer todo.");
            }
            Set<Permiso> actuales = concedidos.de(id);
            if (!actuales.equals(vistos)) {
                throw new PermisosCambiados(u.nombre(), actuales);
            }
            if (actuales.equals(pedidos)) {
                return actuales;
            }
            concedidos.guardar(id, pedidos);
            bitacora.registrar(jefe.id(), Evento.CAMBIO_PERMISOS, "Permisos de " + u.nombre() + ": "
                    + describir(pedidos));
            return concedidos.de(id);
        });
    }

    /** «Ver productos e inventario, Proveedores» o «ninguno», en el orden de las casillas. */
    public static String describir(Set<Permiso> permisos) {
        String lista = Arrays.stream(Permiso.values()).filter(permisos::contains).map(Permiso::etiqueta)
                .collect(Collectors.joining(", "));
        return lista.isEmpty() ? "ninguno" : lista;
    }

    public List<Usuario> listarActivos() {
        return usuarios.listarActivos();
    }

    /** Todos los usuarios, activos y desactivados (sección Usuarios del jefe). */
    public List<Usuario> listarTodos() {
        permisos.exigirJefe();
        return usuarios.listarTodos();
    }

    /** El jefe cambia el PIN de un cajero (p. ej. lo olvidó). Limpia sus intentos fallidos y su bloqueo. */
    public void cambiarPin(int id, String pin) {
        Secretos.validarPin(pin);
        // Sube la versión de sesión: se ordena con las publicaciones de archivos en curso (Permisos.revocando)
        Permisos.revocando(bd, () -> bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            Usuario u = exigir(id);
            if (u.esJefe()) {
                throw new ValidacionException(u.nombre() + " es jefe: entra con contraseña, no con PIN.");
            }
            usuarios.cambiarSecreto(id, Secretos.hashear(pin));
            bitacora.registrar(jefe.id(), Evento.CAMBIO_SECRETO, "PIN de " + u.nombre());
            return null;
        }));
    }

    /** El jefe cambia la contraseña de un jefe (la suya o la de otro). Limpia sus intentos fallidos y su bloqueo. */
    public void cambiarContrasena(int id, String contrasena, String confirmacion) {
        Secretos.validarContrasena(contrasena, confirmacion);
        // Sube la versión de sesión: se ordena con las publicaciones de archivos en curso (Permisos.revocando)
        Permisos.revocando(bd, () -> bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            Usuario u = exigir(id);
            if (!u.esJefe()) {
                throw new ValidacionException(u.nombre() + " es cajero: entra con PIN, no con contraseña.");
            }
            usuarios.cambiarSecreto(id, Secretos.hashear(contrasena));
            bitacora.registrar(jefe.id(), Evento.CAMBIO_SECRETO, "Contraseña de " + u.nombre());
            return null;
        }));
    }

    /**
     * Desactivado, ya no aparece en el login ni puede hacer nada (los permisos se releen en cada
     * operación). No se puede desactivar uno mismo ni al último jefe activo (se revisa en la
     * transacción: dos jefes desactivándose a la vez no dejan la tienda sin ninguno).
     */
    public Usuario cambiarActivo(int id, boolean activo) {
        return Permisos.revocando(bd, () -> bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            Usuario u = exigir(id);
            if (u.activo() == activo) {
                return u;
            }
            if (!activo) {
                if (u.id() == jefe.id()) {
                    throw new ValidacionException("No puedes desactivar tu propio usuario.");
                }
                if (u.esJefe() && usuarios.contarJefesActivos() <= 1) {
                    throw new ValidacionException(u.nombre() + " es el único jefe activo: la tienda no puede quedarse sin jefe.");
                }
            }
            usuarios.cambiarActivo(id, activo);
            bitacora.registrar(jefe.id(), activo ? Evento.USUARIO_REACTIVADO : Evento.USUARIO_DESACTIVADO,
                    (u.esJefe() ? "Jefe: " : "Cajero: ") + u.nombre());
            return exigir(id);
        }));
    }

    private Usuario exigir(int id) {
        return usuarios.buscarPorId(id)
                .orElseThrow(() -> new ValidacionException("Ese usuario ya no existe. Vuelve a abrir la lista."));
    }

    /** El jefe (el de la sesión) registra un cajero que entrará con PIN. */
    public int crearCajero(String nombre, String pin) {
        // Permiso, alta y bitácora en la misma transacción: o se guardan todas, o ninguna
        return bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            int id = registrarCajero(nombre, pin);
            bitacora.registrar(jefe.id(), Evento.ALTA_USUARIO, "Cajero: " + validarNombre(nombre));
            return id;
        });
    }

    /** El jefe (el de la sesión) registra a otro jefe, que entrará con su contraseña. */
    public int crearJefe(String nombre, String contrasena, String confirmacion) {
        return bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            int id = registrarJefe(nombre, contrasena, confirmacion);
            bitacora.registrar(jefe.id(), Evento.ALTA_USUARIO, "Jefe: " + validarNombre(nombre));
            return id;
        });
    }

    /**
     * Alta sin sesión. Solo la usa {@link ConfiguracionService} durante la configuración inicial,
     * que ya verificó que aún no existe un jefe (por eso no es pública).
     */
    int registrarCajero(String nombre, String pin) {
        String limpio = validarNombreNuevo(nombre);
        Secretos.validarPin(pin);
        int id = usuarios.insertar(limpio, Rol.TRABAJADOR, Secretos.hashear(pin));
        // Un cajero nuevo puede cuidar los productos desde el primer día (el jefe ajusta después)
        concedidos.guardar(id, Permiso.porOmision());
        return id;
    }

    /** Igual que {@link #registrarCajero}, para el jefe. */
    int registrarJefe(String nombre, String contrasena, String confirmacion) {
        String limpio = validarNombreNuevo(nombre);
        Secretos.validarContrasena(contrasena, confirmacion);
        return usuarios.insertar(limpio, Rol.ADMINISTRADOR, Secretos.hashear(contrasena));
    }

    /** Valida forma del nombre (sin consultar la BD). Devuelve el nombre sin espacios sobrantes. */
    public static String validarNombre(String nombre) {
        String limpio = nombre == null ? "" : nombre.trim().replaceAll("\\s+", " ");
        if (limpio.isEmpty()) {
            throw new ValidacionException("Escribe un nombre.");
        }
        if (limpio.length() > MAX_NOMBRE) {
            throw new ValidacionException("El nombre no puede pasar de " + MAX_NOMBRE + " caracteres.");
        }
        return limpio;
    }

    private String validarNombreNuevo(String nombre) {
        String limpio = validarNombre(nombre);
        if (usuarios.existeNombre(limpio)) {
            throw new ValidacionException("Ya existe un usuario llamado \"" + limpio + "\".");
        }
        return limpio;
    }
}
