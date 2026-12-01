package com.pos.core.service;

import com.pos.core.dao.TiendaDAO;
import com.pos.core.dao.UsuarioDAO;
import com.pos.core.db.ConexionBD;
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

    public ConfiguracionService(ConexionBD bd, TiendaDAO tienda, UsuarioDAO usuarios, UsuarioService usuarioService) {
        this.bd = bd;
        this.tienda = tienda;
        this.usuarios = usuarios;
        this.usuarioService = usuarioService;
    }

    /** La app abre la configuración inicial mientras no haya un jefe registrado. */
    public boolean requiereConfiguracionInicial() {
        return !usuarios.existeAdministrador();
    }

    public String nombreTienda() {
        return tienda.obtenerNombre().orElse(NOMBRE_TIENDA_PREDETERMINADO);
    }

    /**
     * Guarda la tienda, el jefe y los cajeros en una sola transacción:
     * si cualquier dato es inválido, no se guarda nada.
     */
    public void completar(DatosConfiguracionInicial datos) {
        if (!requiereConfiguracionInicial()) {
            throw new ValidacionException("La tienda ya está configurada.");
        }
        String nombreTienda = UsuarioService.validarNombre(datos.nombreTienda());
        validarNombresDistintos(datos);

        bd.enTransaccion(c -> {
            tienda.guardarNombre(nombreTienda);
            usuarioService.crearJefe(datos.nombreJefe(), datos.contrasena(), datos.confirmacion());
            for (CajeroNuevo cajero : datos.cajeros()) {
                usuarioService.crearCajero(cajero.nombre(), cajero.pin());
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
