package com.pos;

import com.pos.core.dao.CategoriaDAOSQLite;
import com.pos.core.dao.CompraDAOSQLite;
import com.pos.core.dao.DevolucionDAOSQLite;
import com.pos.core.dao.DineroDAOSQLite;
import com.pos.core.dao.DirectorioDAOSQLite;
import com.pos.core.dao.TiendaDAOSQLite;
import com.pos.core.dao.FiadoDAOSQLite;
import com.pos.core.dao.PaqueteDAOSQLite;
import com.pos.core.dao.ProductoDAO;
import com.pos.core.dao.ProductoDAOSQLite;
import com.pos.core.dao.ProveedorDAOSQLite;
import com.pos.core.dao.ReglaAlcoholDAOSQLite;
import com.pos.core.dao.ReporteDAOSQLite;
import com.pos.core.dao.TurnoDAOSQLite;
import com.pos.core.dao.VentaDAOSQLite;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.model.Usuario;
import com.pos.core.service.AuthService;
import com.pos.core.service.AuthService.Autorizacion;
import com.pos.core.service.CatalogoService;
import com.pos.core.service.CategoriaService;
import com.pos.core.service.InventarioService;
import com.pos.core.service.ProductoService;
import com.pos.core.service.CompraService;
import com.pos.core.service.DevolucionService;
import com.pos.core.service.DineroService;
import com.pos.core.service.FiadoService;
import com.pos.core.service.PaqueteService;
import com.pos.core.service.TicketService;
import com.pos.core.service.DirectorioService;
import com.pos.core.service.ReporteService;
import com.pos.core.service.TiendaService;
import com.pos.core.service.ReglaAlcoholService;
import com.pos.core.service.TurnoService;
import com.pos.core.service.VentaService;
import com.pos.core.session.Sesion;
import com.pos.core.util.Fechas;
import java.nio.file.Path;
import java.time.LocalDateTime;

/**
 * Escenario de caja para pruebas: base temporal, una cajera (Ana) y un jefe (Don Beto) con sesión
 * de Ana, tres productos de ejemplo y todos los servicios armados con un reloj manual
 * (por defecto lunes 1 de diciembre de 2026, 12:00).
 */
public final class CajaPrueba {

    public static final String CONTRASENA_JEFE = "tortillas2026";

    public final BaseDatosPrueba datos;
    public final RelojManual reloj = new RelojManual(LocalDateTime.of(2026, 12, 1, 12, 0));
    public final ProductoDAOSQLite productos;
    public final AuthService auth;
    public final CatalogoService catalogo;
    public final TurnoService turnos;
    public final VentaService ventas;
    public final DevolucionService devoluciones;
    public final DineroService dinero;
    public final CompraService compras;
    public final PaqueteDAOSQLite paqueteDAO;
    public final FiadoDAOSQLite fiadoDAO;
    public final FiadoService fiado;
    public final PaqueteService paquetes;
    public final TicketService tickets;
    /** Lo que se mandó a la impresora de mentira. */
    public final ImpresoraPrueba impresora = new ImpresoraPrueba();
    // Jefe (Módulo 3)
    public final CategoriaService categorias;
    public final ProductoService productosJefe;
    public final InventarioService inventario;
    public final DirectorioService proveedoresJefe;
    public final DirectorioService clientes;
    public final TiendaService tienda;
    public final ReporteService reportes;
    public final com.pos.core.service.ExcelService excel;
    public final com.pos.core.service.ImportacionService importacion;
    public final Usuario ana;
    public final Usuario jefe;
    public final Producto leche;
    public final Producto queso;
    public final Producto cerveza;

    public CajaPrueba(Path carpeta) {
        datos = new BaseDatosPrueba(carpeta);
        productos = new ProductoDAOSQLite(datos.bd);
        VentaDAOSQLite ventaDAO = new VentaDAOSQLite(datos.bd);
        DevolucionDAOSQLite devolucionDAO = new DevolucionDAOSQLite(datos.bd);
        DineroDAOSQLite dineroDAO = new DineroDAOSQLite(datos.bd);
        CompraDAOSQLite compraDAO = new CompraDAOSQLite(datos.bd);
        paqueteDAO = new PaqueteDAOSQLite(datos.bd);
        fiadoDAO = new FiadoDAOSQLite(datos.bd);
        auth = new AuthService(datos.bd, datos.usuarios, datos.bitacora, reloj);
        catalogo = new CatalogoService(productos, paqueteDAO);
        ReglaAlcoholService alcohol = new ReglaAlcoholService(new ReglaAlcoholDAOSQLite(datos.bd), reloj);
        turnos = new TurnoService(datos.bd, new TurnoDAOSQLite(datos.bd), ventaDAO, devolucionDAO, dineroDAO, fiadoDAO,
                datos.permisos, datos.bitacora, reloj);
        dinero = new DineroService(datos.bd, dineroDAO, turnos, datos.permisos, datos.bitacora, reloj);
        fiado = new FiadoService(datos.bd, fiadoDAO, dinero, dineroDAO, turnos, datos.permisos, datos.bitacora, reloj);
        ventas = new VentaService(datos.bd, productos, paqueteDAO, ventaDAO, turnos, fiado, alcohol, datos.permisos, datos.bitacora, reloj);
        devoluciones = new DevolucionService(datos.bd, ventaDAO, devolucionDAO, productos, turnos, fiado, datos.permisos,
                datos.bitacora, reloj);
        tickets = new TicketService(datos.bd, new TiendaDAOSQLite(datos.bd), ventaDAO, fiadoDAO, datos.permisos,
                datos.bitacora, impresora, reloj);

        CategoriaDAOSQLite categoriaDAO = new CategoriaDAOSQLite(datos.bd);
        ProveedorDAOSQLite proveedorDAO = new ProveedorDAOSQLite(datos.bd);
        categorias = new CategoriaService(datos.bd, categoriaDAO, datos.permisos);
        productosJefe = new ProductoService(datos.bd, productos, paqueteDAO, categoriaDAO, proveedorDAO, datos.permisos,
                datos.bitacora, reloj);
        paquetes = new PaqueteService(datos.bd, paqueteDAO, productos, datos.permisos, datos.bitacora);
        inventario = new InventarioService(datos.bd, productos, proveedorDAO, datos.permisos, datos.bitacora, reloj);
        compras = new CompraService(datos.bd, compraDAO, dineroDAO, proveedorDAO, inventario, dinero, datos.permisos,
                datos.bitacora, reloj);
        proveedoresJefe = new DirectorioService(datos.bd, DirectorioDAOSQLite.proveedores(datos.bd), datos.permisos, "proveedor",
                com.pos.core.model.Permiso.PROVEEDORES, id -> { });
        clientes = new DirectorioService(datos.bd, DirectorioDAOSQLite.clientes(datos.bd), datos.permisos, "cliente", null,
                fiado::exigirSinDeuda);
        tienda = new TiendaService(datos.bd, new TiendaDAOSQLite(datos.bd), new ReglaAlcoholDAOSQLite(datos.bd),
                datos.permisos, datos.bitacora, reloj);
        reportes = new ReporteService(datos.bd, new ReporteDAOSQLite(datos.bd), compraDAO, dineroDAO, fiadoDAO,
                datos.permisos, reloj);
        excel = new com.pos.core.service.ExcelService(datos.bd, productos, categoriaDAO, proveedorDAO, paqueteDAO, reportes,
                datos.permisos, datos.bitacora);
        importacion = new com.pos.core.service.ImportacionService(datos.bd, productos, categoriaDAO, productosJefe,
                inventario, categorias, datos.permisos, datos.bitacora);

        ana = datos.cajero("Ana López", "4821");
        jefe = datos.jefe("Don Beto", CONTRASENA_JEFE);
        leche = producto("7501000000011", "Leche entera 1 L", Unidad.PIEZA, 2950, 20, false);
        queso = producto(null, "Queso fresco", Unidad.KG, 18000, 5, false);
        cerveza = producto("7501000000028", "Cerveza lata 355 ml", Unidad.PIEZA, 2200, 48, true);
        Sesion.iniciar(ana, null);
    }

    /**
     * Crea un producto activo; {@code existencia} en unidades completas (piezas o kg), registrada
     * como ENTRADA de inventario (todo cambio de existencias deja su movimiento).
     */
    public Producto producto(String codigo, String nombre, Unidad unidad, long precio, long existencia,
                             boolean alcohol) {
        long id = productos.insertar(new Producto(0, codigo, nombre, null, null, unidad, precio, precio / 2,
                0, 0, alcohol, true));
        if (existencia != 0) {
            productos.moverExistencia(id, existencia * Unidad.MIL, ProductoDAO.TipoMovimiento.ENTRADA,
                    "Inventario inicial", jefe.id(), Fechas.marca(reloj));
        }
        return productos.buscarPorId(id).orElseThrow();
    }

    /** Pide la contraseña del jefe para una operación. */
    public Autorizacion autorizar(Autorizacion.Operacion operacion) {
        return auth.autorizarJefe(CONTRASENA_JEFE, operacion);
    }

    /** Cierra la caja confirmando el resumen actual, con el efectivo contado indicado. */
    public com.pos.core.model.Caja.Turno cerrarCaja(long contadoCentavos) {
        var resumen = turnos.resumen();
        return turnos.cerrar(resumen, contadoCentavos);
    }

    /** Existencia actual en milésimas. */
    public long existencia(Producto p) {
        return productos.buscarPorId(p.id()).orElseThrow().existencia();
    }

    /** Otra ejecución de la app (o otra ventana) sobre la misma base: un VentaService nuevo. */
    public VentaService otraEjecucion() {
        return new VentaService(datos.bd, productos, paqueteDAO, new VentaDAOSQLite(datos.bd), turnos, fiado,
                new ReglaAlcoholService(new ReglaAlcoholDAOSQLite(datos.bd), reloj), datos.permisos, datos.bitacora, reloj);
    }

    public void abrirCaja(long fondoCentavos) {
        turnos.abrir(fondoCentavos);
    }
}
