package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.dao.TiendaDAO;
import com.pos.core.dao.UsuarioDAO;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.Evento;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Configuración inicial de la tienda: se ejecuta una sola vez, cuando aún no existe un jefe. */
public class ConfiguracionService {

    public static final String NOMBRE_TIENDA_PREDETERMINADO = "OKZO";

    private final ConexionBD bd;
    private final TiendaDAO tienda;
    private final UsuarioDAO usuarios;
    private final UsuarioService usuarioService;
    private final BitacoraDAO bitacora;

    public ConfiguracionService(ConexionBD bd, TiendaDAO tienda, UsuarioDAO usuarios,
                                UsuarioService usuarioService, BitacoraDAO bitacora) {
        this.bd = bd;
        this.tienda = tienda;
        this.usuarios = usuarios;
        this.usuarioService = usuarioService;
        this.bitacora = bitacora;
    }

    /**
     * La configuración inicial solo procede en una tienda <b>nueva</b> (sin datos de tienda ni
     * jefes registrados, activos o no). Una tienda ya configurada nunca vuelve a este paso sin
     * sesión, aunque se quedara sin jefes activos (el Módulo 3 impide desactivar al último).
     */
    public boolean requiereConfiguracionInicial() {
        return tienda.obtenerNombre().isEmpty() && !usuarios.existeAdministradorRegistrado();
    }

    public String nombreTienda() {
        return tienda.obtenerNombre().orElse(NOMBRE_TIENDA_PREDETERMINADO);
    }

    /**
     * Guarda la tienda, el jefe y los cajeros en una sola transacción: si cualquier dato es
     * inválido, no se guarda nada. La comprobación "aún no hay jefe" se repite dentro de la
     * transacción (que toma el candado de escritura al empezar), así dos ventanas abiertas a la
     * vez no pueden registrar dos jefes.
     */
    public void completar(DatosConfiguracionInicial datos) {
        String nombreTienda = UsuarioService.validarNombre(datos.nombreTienda());
        validarNombresDistintos(datos);

        bd.enTransaccion(c -> {
            if (!requiereConfiguracionInicial()) {
                throw new ValidacionException("La tienda ya está configurada.");
            }
            tienda.guardarNombre(nombreTienda);
            usuarioService.registrarJefe(datos.nombreJefe(), datos.contrasena(), datos.confirmacion());
            bitacora.registrar(null, Evento.CONFIGURACION_INICIAL, "Tienda: " + nombreTienda);
            bitacora.registrar(null, Evento.ALTA_USUARIO,
                    "Jefe: " + UsuarioService.validarNombre(datos.nombreJefe()) + " (configuración inicial)");
            for (CajeroNuevo cajero : datos.cajeros()) {
                usuarioService.registrarCajero(cajero.nombre(), cajero.pin());
                bitacora.registrar(null, Evento.ALTA_USUARIO,
                        "Cajero: " + UsuarioService.validarNombre(cajero.nombre()) + " (configuración inicial)");
            }
            return null;
        });
    }

    /** Detecta nombres repetidos dentro del formulario antes de tocar la base de datos. */
    private static void validarNombresDistintos(DatosConfiguracionInicial datos) {
        Set<String> vistos = new HashSet<>();
        vistos.add(clave(datos.nombreJefe()));
        for (CajeroNuevo cajero : datos.cajeros()) {
            if (!vistos.add(clave(cajero.nombre()))) {
                throw new ValidacionException("El nombre \"" + cajero.nombre().trim() + "\" está repetido.");
            }
        }
    }

    private static String clave(String nombre) {
        return nombre == null ? "" : nombre.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    /** Lo capturado en la pantalla de configuración inicial. */
    public record DatosConfiguracionInicial(
            String nombreTienda,
            String nombreJefe,
            String contrasena,
            String confirmacion,
            List<CajeroNuevo> cajeros) {

        public DatosConfiguracionInicial {
            cajeros = List.copyOf(cajeros);
        }
    }

    /** Cajero agregado durante la configuración inicial. */
    public record CajeroNuevo(String nombre, String pin) {
    }
}
