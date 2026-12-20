package com.pos.app;

import com.pos.core.dao.AparienciaDAOSQLite;
import com.pos.core.dao.BitacoraDAOSQLite;
import com.pos.core.dao.CategoriaDAOSQLite;
import com.pos.core.dao.PermisoDAOSQLite;
import com.pos.core.dao.CompraDAOSQLite;
import com.pos.core.dao.DevolucionDAOSQLite;
import com.pos.core.dao.DineroDAOSQLite;
import com.pos.core.dao.DirectorioDAOSQLite;
import com.pos.core.dao.ProductoDAOSQLite;
import com.pos.core.dao.ProveedorDAOSQLite;
import com.pos.core.dao.ReglaAlcoholDAOSQLite;
import com.pos.core.dao.ReporteDAOSQLite;
import com.pos.core.dao.TurnoDAOSQLite;
import com.pos.core.dao.VentaDAOSQLite;
import com.pos.core.dao.TiendaDAOSQLite;
import com.pos.core.dao.UsuarioDAOSQLite;
import com.pos.core.db.ConexionBD;
import com.pos.core.db.Migraciones;
import com.pos.core.service.AparienciaService;
import com.pos.core.service.AuthService;
import com.pos.core.service.CatalogoService;
import com.pos.core.service.CategoriaService;
import com.pos.core.service.InventarioService;
import com.pos.core.service.ProductoService;
import com.pos.core.service.ConfiguracionService;
import com.pos.core.service.CompraService;
import com.pos.core.service.DevolucionService;
import com.pos.core.service.DineroService;
import com.pos.core.service.DirectorioService;
import com.pos.core.service.ExcelService;
import com.pos.core.service.ImportacionService;
import com.pos.core.service.ReporteService;
import com.pos.core.service.TiendaService;
import com.pos.core.service.ReglaAlcoholService;
import com.pos.core.service.TurnoService;
import com.pos.core.service.VentaService;
import com.pos.core.service.Permisos;
import com.pos.core.service.UsuarioService;
import com.pos.core.service.RespaldoService;
import com.pos.core.service.RestauracionService;
import java.nio.file.Path;
import java.time.Clock;

/**
 * Arma las piezas de la aplicación (base de datos → DAO → servicios) en un solo lugar.
 *
 * <p>Los controladores piden aquí sus servicios. Es el único sitio que sabe que se usa
 * SQLite: para pasar a un servidor bastará con cambiar las implementaciones de DAO aquí.
 */
public final class Contenedor {

    private static Permisos permisos;
    private static AuthService auth;
    /** El reloj de la tienda: el del sistema; las pruebas de pantallas usan uno con fecha fija. */
    private static Clock reloj = Clock.systemDefaultZone();
    private static Clock relojDePrueba;
    private static UsuarioService usuarios;
    private static AparienciaService apariencia;
    private static ConfiguracionService configuracion;
    private static CatalogoService catalogo;
    private static TurnoService turnos;
    private static CategoriaService categorias;
    private static ProductoService productos;
    private static InventarioService inventario;
    private static DirectorioService proveedores;
    private static DirectorioService clientes;
    private static TiendaService tienda;
    private static ReporteService reportes;
    private static ExcelService excel;
    private static ImportacionService importacion;
    private static VentaService ventas;
    private static DevolucionService devoluciones;
    private static DineroService dinero;
    private static CompraService compras;
    private static ReglaAlcoholService alcohol;
    private static RespaldoService respaldos;
    private static RestauracionService restauracion;
    /** Al arrancar se encontró otra base con datos de una versión anterior (aviso al jefe en Inicio). */
    private static boolean otraBaseAnterior;

    private Contenedor() {
    }

    /** Como {@link #inicializar(ConexionBD, Path)}, con los respaldos junto a la base (pruebas). */
    /**
     * Solo para pruebas: el reloj que usarán los servicios en el siguiente {@link #inicializar} (null = el del sistema).
     * Así las capturas de pantalla no dependen del día en que corren.
     */
    public static void usarRelojDePrueba(Clock relojFijo) {
        relojDePrueba = relojFijo;
        if (relojFijo == null) {
            reloj = Clock.systemDefaultZone(); // al terminar la prueba, nadie hereda su fecha
        }
    }

    /** El reloj con el que se crearon los servicios (para fechas que muestra la pantalla). */
    public static Clock reloj() {
        return reloj;
    }

    public static void inicializar(ConexionBD bd) {
        inicializar(bd, bd.archivo().getParent().resolve("respaldos"));
    }

    /**
     * Aplica las migraciones pendientes y crea los servicios. Se llama una vez al arrancar (el respaldo previo a
     * migrar ya lo hizo el arranque).
     *
     * @param carpetaRespaldos dónde van los respaldos automáticos y los manuales sin carpeta elegida
     */
    public static void inicializar(ConexionBD bd, Path carpetaRespaldos) {
        Migraciones.aplicar(bd);

        reloj = relojDePrueba != null ? relojDePrueba : Clock.systemDefaultZone();
        UsuarioDAOSQLite usuarioDAO = new UsuarioDAOSQLite(bd);
        BitacoraDAOSQLite bitacoraDAO = new BitacoraDAOSQLite(bd);
        PermisoDAOSQLite permisoDAO = new PermisoDAOSQLite(bd);
        permisos = new Permisos(usuarioDAO, permisoDAO);
        usuarios = new UsuarioService(bd, usuarioDAO, permisos, bitacoraDAO, permisoDAO);
        auth = new AuthService(bd, usuarioDAO, bitacoraDAO, reloj);
        apariencia = new AparienciaService(new AparienciaDAOSQLite(bd));
        configuracion = new ConfiguracionService(bd, new TiendaDAOSQLite(bd), usuarioDAO, usuarios, bitacoraDAO,
                new ReglaAlcoholDAOSQLite(bd));

        // Caja (Módulo 2)
        ProductoDAOSQLite productoDAO = new ProductoDAOSQLite(bd);
        VentaDAOSQLite ventaDAO = new VentaDAOSQLite(bd);
        DevolucionDAOSQLite devolucionDAO = new DevolucionDAOSQLite(bd);
        DineroDAOSQLite dineroDAO = new DineroDAOSQLite(bd);
        CompraDAOSQLite compraDAO = new CompraDAOSQLite(bd);
        catalogo = new CatalogoService(productoDAO);
        alcohol = new ReglaAlcoholService(new ReglaAlcoholDAOSQLite(bd), reloj);
        turnos = new TurnoService(bd, new TurnoDAOSQLite(bd), ventaDAO, devolucionDAO, dineroDAO, permisos,
                bitacoraDAO, reloj);
        ventas = new VentaService(bd, productoDAO, ventaDAO, turnos, alcohol, permisos, bitacoraDAO, reloj);
        devoluciones = new DevolucionService(bd, ventaDAO, devolucionDAO, productoDAO, turnos, permisos,
                bitacoraDAO, reloj);

        dinero = new DineroService(bd, dineroDAO, turnos, permisos, bitacoraDAO, reloj);

        // Jefe (Módulo 3)
        CategoriaDAOSQLite categoriaDAO = new CategoriaDAOSQLite(bd);
        ProveedorDAOSQLite proveedorDAO = new ProveedorDAOSQLite(bd);
        categorias = new CategoriaService(bd, categoriaDAO, permisos);
        productos = new ProductoService(bd, productoDAO, categoriaDAO, proveedorDAO, permisos, bitacoraDAO, reloj);
        inventario = new InventarioService(bd, productoDAO, proveedorDAO, permisos, bitacoraDAO, reloj);
        compras = new CompraService(bd, compraDAO, dineroDAO, proveedorDAO, inventario, dinero, permisos, bitacoraDAO, reloj);
        proveedores = new DirectorioService(bd, DirectorioDAOSQLite.proveedores(bd), permisos, "proveedor",
                com.pos.core.model.Permiso.PROVEEDORES);
        clientes = new DirectorioService(bd, DirectorioDAOSQLite.clientes(bd), permisos, "cliente", null);
        respaldos = new RespaldoService(bd, carpetaRespaldos, permisos, bitacoraDAO, reloj);
        restauracion = new RestauracionService(bd, permisos, auth, new TurnoDAOSQLite(bd), respaldos, bitacoraDAO);
        tienda = new TiendaService(bd, new TiendaDAOSQLite(bd), new ReglaAlcoholDAOSQLite(bd), permisos, bitacoraDAO, reloj);
        reportes = new ReporteService(bd, new ReporteDAOSQLite(bd), compraDAO, dineroDAO, permisos, reloj);
        excel = new ExcelService(bd, productoDAO, categoriaDAO, proveedorDAO, reportes, permisos, bitacoraDAO);
        importacion = new ImportacionService(bd, productoDAO, categoriaDAO, productos, inventario, categorias,
                permisos, bitacoraDAO);
    }

    /** Lo anota el arranque: en la ruta de la 1.0.0 hay otra base con datos que OKZO no tocó. */
    public static void anotarOtraBaseAnterior(boolean hay) {
        otraBaseAnterior = hay;
    }

    public static boolean otraBaseAnterior() {
        return otraBaseAnterior;
    }

    public static RespaldoService respaldos() {
        return requerir(respaldos);
    }

    public static RestauracionService restauracion() {
        return requerir(restauracion);
    }

    public static ExcelService excel() {
        return requerir(excel);
    }

    public static ImportacionService importacion() {
        return requerir(importacion);
    }

    public static ReporteService reportes() {
        return requerir(reportes);
    }

    public static DirectorioService proveedores() {
        return requerir(proveedores);
    }

    public static DirectorioService clientes() {
        return requerir(clientes);
    }

    public static TiendaService tienda() {
        return requerir(tienda);
    }

    public static CategoriaService categorias() {
        return requerir(categorias);
    }

    public static ProductoService productos() {
        return requerir(productos);
    }

    public static InventarioService inventario() {
        return requerir(inventario);
    }

    public static CatalogoService catalogo() {
        return requerir(catalogo);
    }

    public static TurnoService turnos() {
        return requerir(turnos);
    }

    public static VentaService ventas() {
        return requerir(ventas);
    }

    public static DevolucionService devoluciones() {
        return requerir(devoluciones);
    }

    public static DineroService dinero() {
        return requerir(dinero);
    }

    public static CompraService compras() {
        return requerir(compras);
    }

    public static ReglaAlcoholService alcohol() {
        return requerir(alcohol);
    }

    public static Permisos permisos() {
        return requerir(permisos);
    }

    public static AuthService auth() {
        return requerir(auth);
    }

    public static UsuarioService usuarios() {
        return requerir(usuarios);
    }

    public static AparienciaService apariencia() {
        return requerir(apariencia);
    }

    public static ConfiguracionService configuracion() {
        return requerir(configuracion);
    }

    private static <T> T requerir(T servicio) {
        if (servicio == null) {
            throw new IllegalStateException("Contenedor.inicializar() no se ha llamado.");
        }
        return servicio;
    }
}
