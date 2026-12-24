package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.dao.CategoriaDAO;
import com.pos.core.dao.PaqueteDAO;
import com.pos.core.dao.ProductoDAO;
import com.pos.core.dao.ProveedorDAO;
import com.pos.core.dao.ReporteDAO.RenglonTicketFila;
import com.pos.core.dao.ReporteDAO.TicketFila;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.Turno;
import com.pos.core.model.Evento;
import com.pos.core.model.Finanzas.MovimientoDinero;
import com.pos.core.model.Finanzas.ResumenDinero;
import com.pos.core.model.Finanzas.TotalPorNombre;
import com.pos.core.model.Inventario.Categoria;
import com.pos.core.model.Inventario.FiltroProductos;
import com.pos.core.model.Inventario.Movimiento;
import com.pos.core.model.Inventario.Proveedor;
import com.pos.core.model.Paquete;
import com.pos.core.model.Producto;
import com.pos.core.model.Reportes.CorteHistorial;
import com.pos.core.model.Reportes.Periodo;
import com.pos.core.model.Reportes.ProductoVendido;
import com.pos.core.model.Reportes.Reporte;
import com.pos.core.model.Reportes.TotalDia;
import com.pos.core.model.Reportes.TotalMetodo;
import com.pos.core.model.Reportes.TotalTrabajador;
import com.pos.core.model.Reportes.VentasDetalladas;
import com.pos.core.model.Usuario;
import com.pos.core.session.Sesion;
import com.pos.core.util.LibroExcel;
import com.pos.core.util.LibroExcel.Cantidad;
import com.pos.core.util.LibroExcel.Destino;
import com.pos.core.util.LibroExcel.Momento;
import com.pos.core.util.LibroExcel.Pesos;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Exportar a Excel (.xlsx): productos, inventario, ventas de un periodo, el reporte que se está viendo y el
 * historial de cortes. Solo el jefe; los datos se leen juntos (una foto coherente) y cada exportación queda en
 * la bitácora con qué se exportó y a qué archivo (los datos de la tienda salen de la computadora).
 */
public class ExcelService {

    /**
     * Resultado de una exportación.
     *
     * @param archivo            dónde quedó (puede ser «nombre (2).xlsx»)
     * @param registros          cuántos renglones principales llevó (productos, tickets, turnos…)
     * @param constanciaCompleta false si el archivo quedó pero no se pudo anotar el final en la bitácora
     */
    public record Exportacion(Path archivo, int registros, boolean constanciaCompleta) {

        Exportacion conRegistros(int n) {
            return new Exportacion(archivo, n, constanciaCompleta);
        }
    }

    /** Cuántos movimientos de inventario (los más recientes) entran en la exportación. */
    public static final int MAX_MOVIMIENTOS = 20_000;

    private final ConexionBD bd;
    private final ProductoDAO productos;
    private final CategoriaDAO categorias;
    private final ProveedorDAO proveedores;
    private final PaqueteDAO paquetes;
    private final ReporteService reportes;
    private final Permisos permisos;
    private final BitacoraDAO bitacora;

    public ExcelService(ConexionBD bd, ProductoDAO productos, CategoriaDAO categorias, ProveedorDAO proveedores,
                        PaqueteDAO paquetes, ReporteService reportes, Permisos permisos, BitacoraDAO bitacora) {
        this.bd = bd;
        this.productos = productos;
        this.categorias = categorias;
        this.proveedores = proveedores;
        this.paquetes = paquetes;
        this.reportes = reportes;
        this.permisos = permisos;
        this.bitacora = bitacora;
    }

    // ---------- Productos e inventario ----------

    private record Catalogo(List<Producto> productos, List<Paquete> paquetes, Map<Long, String> categorias,
                            Map<Long, String> proveedores) {
    }

    private Catalogo catalogo() {
        return bd.enLectura(c -> {
            permisos.exigirJefe();
            return new Catalogo(productos.listar(new FiltroProductos("", null, true, false)), paquetes.todos(),
                    categorias.listar(true).stream().collect(Collectors.toMap(Categoria::id, Categoria::nombre)),
                    proveedores.listar(true).stream().collect(Collectors.toMap(Proveedor::id, Proveedor::nombre)));
        });
    }

    /** Todos los productos (activos y desactivados) con sus datos. @return cuántos se exportaron */
    public Exportacion exportarProductos(Destino destino) {
        Catalogo cat = catalogo();
        Exportacion hecha = exportar(destino, "Productos (" + cat.productos().size() + ")", libro -> {
            libro.hoja("Productos", "Código de barras", "Nombre", "Categoría", "Unidad", "Precio", "Costo",
                    "Existencia", "Stock mínimo", "Alcohol", "Proveedor", "Activo");
            for (Producto p : cat.productos()) {
                libro.fila(p.codigoBarras(), p.nombre(), nombre(cat.categorias(), p.categoriaId()), p.unidad().etiqueta(),
                        new Pesos(p.precioCentavos()), p.costoCentavos() == 0 ? null : new Pesos(p.costoCentavos()),
                        new Cantidad(p.existencia(), p.unidad()), new Cantidad(p.stockMinimo(), p.unidad()),
                        p.esAlcohol(), nombre(cat.proveedores(), p.proveedorId()), p.activo());
            }
            if (!cat.paquetes().isEmpty()) {
                Map<Long, String> nombres = cat.productos().stream()
                        .collect(Collectors.toMap(Producto::id, Producto::nombre));
                libro.hoja("Paquetes", "Producto", "Paquete", "Piezas", "Precio", "Código de barras");
                for (Paquete k : cat.paquetes()) {
                    libro.fila(nombres.get(k.productoId()), k.nombre(), k.piezas(), new Pesos(k.precioCentavos()),
                            k.codigoBarras());
                }
            }
        });
        return hecha.conRegistros(cat.productos().size());
    }

    /** Existencias con su estado y valor, y los movimientos más recientes. @return cuántos productos */
    public Exportacion exportarInventario(Destino destino) {
        record Datos(List<Producto> productos, List<Movimiento> movimientos) {
        }
        Datos d = bd.enLectura(c -> {
            permisos.exigirJefe();
            return new Datos(productos.listar(new FiltroProductos("", null, false, false)),
                    productos.movimientos(null, MAX_MOVIMIENTOS, null));
        });
        Exportacion hecha = exportar(destino, "Inventario (" + d.productos().size() + " productos, " + d.movimientos().size() + " movimientos)", libro -> {
            libro.hoja("Existencias", "Producto", "Unidad", "Existencia", "Stock mínimo", "Estado", "Costo",
                    "Valor al costo");
            for (Producto p : d.productos()) {
                String estado = p.porAprobar() ? "Por aprobar" : p.requiereResurtir() ? p.marcaResurtir() : "Bien";
                libro.fila(p.nombre(), p.unidad().etiqueta(), new Cantidad(p.existencia(), p.unidad()),
                        new Cantidad(p.stockMinimo(), p.unidad()), estado,
                        p.costoCentavos() == 0 ? null : new Pesos(p.costoCentavos()),
                        p.costoCentavos() == 0 || p.existencia() <= 0 ? null
                                : new Pesos(p.unidad().importe(p.costoCentavos(), p.existencia())));
            }
            libro.hoja("Movimientos", "Fecha", "Producto", "Tipo", "Cantidad", "Detalle", "Costo", "Proveedor", "Quién");
            for (Movimiento m : d.movimientos()) {
                libro.fila(new Momento(m.fecha()), m.producto(), m.tipo().name(), new Cantidad(m.cantidad(), m.unidad()),
                        m.referencia(), m.costoUnitario() == null ? null : new Pesos(m.costoUnitario()), m.proveedor(),
                        m.usuario());
            }
        });
        return hecha.conRegistros(d.productos().size());
    }

    // ---------- Ventas, reporte y cortes ----------

    /** Tickets del periodo y sus renglones, en dos hojas. @return cuántos tickets */
    public Exportacion exportarVentas(Periodo periodo, Destino destino) {
        VentasDetalladas v = reportes.ventasDetalladas(periodo);
        Exportacion hecha = exportar(destino, "Ventas " + rango(periodo) + " (" + v.tickets().size() + " tickets)", libro -> {
            libro.hoja("Tickets", "Folio", "Fecha", "Cajero", "Total", "Cambio", "Formas de pago");
            for (TicketFila t : v.tickets()) {
                libro.fila(t.folio(), new Momento(t.cobradaEn()), t.cajero(), new Pesos(t.totalCentavos()),
                        new Pesos(t.cambioCentavos()), formasDePago(t.formasPago()));
            }
            libro.hoja("Renglones", "Folio", "Producto", "Cantidad", "Unidad", "Precio", "Importe");
            for (RenglonTicketFila r : v.renglones()) {
                libro.fila(r.folio(), r.producto(), new Cantidad(r.cantidad(), r.unidad()), r.unidad().etiqueta(),
                        new Pesos(r.precioUnitarioCentavos()), new Pesos(r.importeCentavos()));
            }
        });
        return hecha.conRegistros(v.tickets().size());
    }

    /** El reporte que el jefe está viendo, una hoja por lista. */
    public Exportacion exportarReporte(Reporte r, Destino destino) {
        Exportacion hecha = exportar(destino, "Reporte " + rango(r.periodo()), libro -> {
            libro.hoja("Resumen", "Concepto", "Valor");
            libro.fila("Periodo", rango(r.periodo()));
            libro.fila("Vendido", new Pesos(r.vendidoCentavos()));
            libro.fila("Tickets", r.tickets());
            libro.fila("Ticket promedio", new Pesos(r.promedioCentavos()));
            libro.fila("Devoluciones", new Pesos(r.devueltoCentavos()));
            libro.fila("Neto", new Pesos(r.netoCentavos()));
            libro.fila("Ganancia estimada", new Pesos(r.gananciaCentavos()));
            libro.fila("Productos sin costo registrado", r.productosSinCosto());
            libro.hoja("Por día", "Día", "Tickets", "Vendido", "Devoluciones", "Neto");
            for (TotalDia d : r.porDia()) {
                libro.fila(d.dia().toString(), d.tickets(), new Pesos(d.vendidoCentavos()), new Pesos(d.devueltoCentavos()),
                        new Pesos(d.netoCentavos()));
            }
            libro.hoja("Por trabajador", "Trabajador", "Tickets", "Vendido", "Devoluciones", "Neto");
            for (TotalTrabajador t : r.porTrabajador()) {
                libro.fila(t.nombre(), t.tickets(), new Pesos(t.vendidoCentavos()), new Pesos(t.devueltoCentavos()),
                        new Pesos(t.netoCentavos()));
            }
            libro.hoja("Por forma de pago", "Forma de pago", "Monto");
            for (TotalMetodo m : r.porMetodo()) {
                libro.fila(m.metodo(), new Pesos(m.montoCentavos()));
            }
            libro.hoja("Más vendidos", "Producto", "Cantidad", "Unidad", "Importe", "Costo", "Ganancia", "Costo registrado");
            for (ProductoVendido p : r.masVendidos()) {
                libro.fila(p.nombre(), new Cantidad(p.cantidad(), p.unidad()), p.unidad().etiqueta(),
                        new Pesos(p.importeCentavos()), new Pesos(p.costoCentavos()), new Pesos(p.gananciaCentavos()),
                        !p.sinCosto() ? "Sí" : p.conCosto() ? "Parcial" : "No");
            }
        });
        return hecha.conRegistros(r.masVendidos().size());
    }

    /** Historial de cortes del periodo. @return cuántos turnos */
    public Exportacion exportarCortes(Periodo periodo, Destino destino) {
        List<CorteHistorial> cortes = reportes.cortes(periodo);
        Exportacion hecha = exportar(destino, "Cortes " + rango(periodo) + " (" + cortes.size() + " turnos)", libro -> {
            libro.hoja("Cortes", "Abierto", "Abrió", "Cerrado", "Cerró", "Fondo", "Ventas", "Vendido", "Esperado",
                    "Contado", "Diferencia", "Resultado");
            for (CorteHistorial c : cortes) {
                Turno t = c.turno();
                libro.fila(new Momento(t.abiertoEn()), c.abrio(), t.cerradoEn() == null ? null : new Momento(t.cerradoEn()),
                        c.cerro(), new Pesos(t.fondoCentavos()), c.ventas(), new Pesos(c.vendidoCentavos()),
                        t.esperadoCentavos() == null ? null : new Pesos(t.esperadoCentavos()),
                        t.contadoCentavos() == null ? null : new Pesos(t.contadoCentavos()),
                        t.diferenciaCentavos() == null ? null : new Pesos(t.diferenciaCentavos()),
                        t.diferenciaCentavos() == null ? "Abierto" : t.diferenciaCentavos() == 0 ? "Exacto"
                                : t.diferenciaCentavos() < 0 ? "Faltante" : "Sobrante");
            }
        });
        return hecha.conRegistros(cortes.size());
    }

    /** Lo que se ganó e invirtió en el periodo, como lo está viendo el jefe. @return cuántas entradas y salidas */
    public Exportacion exportarDinero(ResumenDinero r, Destino destino) {
        Exportacion hecha = exportar(destino, "Dinero " + rango(r.periodo()), libro -> {
            libro.hoja("Resumen", "Concepto", "Valor");
            libro.fila("Periodo", rango(r.periodo()));
            libro.fila("Ventas (sin devoluciones)", new Pesos(r.ventasNetasCentavos()));
            libro.fila("Costo de lo vendido", new Pesos(r.costoVendidoCentavos()));
            libro.fila("Gastos", new Pesos(r.gastosCentavos()));
            libro.fila("Otros ingresos", new Pesos(r.otrosIngresosCentavos()));
            libro.fila("Ganancia", new Pesos(r.gananciaCentavos()));
            libro.fila("Invertido en mercancía", new Pesos(r.invertidoCentavos()));
            libro.fila("Mercancía que hay hoy en la tienda (a su costo)", new Pesos(r.enMercanciaCentavos()));
            libro.fila("Retiros del jefe", new Pesos(r.retirosCentavos()));
            libro.fila("Se debe hoy a proveedores", new Pesos(r.porPagarCentavos()));
            libro.fila("Deben hoy los clientes (fiado)", new Pesos(r.porCobrarCentavos()));
            libro.fila("Productos vendidos sin costo registrado", r.productosSinCosto());
            libro.hoja("Entradas y salidas", "Fecha", "Motivo", "Detalle", "Entrada", "Salida", "De dónde", "Quién", "Anulado");
            for (MovimientoDinero m : r.movimientos()) {
                boolean entra = m.conSigno() > 0;
                libro.fila(new Momento(m.fecha()), m.concepto().etiqueta(), m.descripcion(),
                        entra ? new Pesos(m.montoCentavos()) : null, entra ? null : new Pesos(m.montoCentavos()),
                        m.deCaja() ? "Caja" : "Otro dinero", m.usuario(), m.anulado());
            }
            libro.hoja("Por proveedor", "Proveedor", "Días que se compró", "Invertido");
            for (TotalPorNombre t : r.porProveedor()) {
                libro.fila(t.nombre(), t.veces(), new Pesos(t.totalCentavos()));
            }
            libro.hoja("Por gasto", "Gasto", "Veces", "Total");
            for (TotalPorNombre t : r.porGasto()) {
                libro.fila(t.nombre(), t.veces(), new Pesos(t.totalCentavos()));
            }
        });
        return hecha.conRegistros(r.movimientos().size());
    }

    // ---------- Apoyo ----------

    @FunctionalInterface
    interface Contenido {
        void llenar(LibroExcel libro);
    }

    /** Mensaje cuando la carpeta elegida no admite publicar de forma segura (memoria USB FAT, algunas de red). */
    static final String CARPETA_INSEGURA = "Esa carpeta (memoria USB o de red) no permite guardar de forma segura. "
            + "Guárdalo en Documentos y luego cópialo a donde lo necesites.";

    /**
     * Escribe un libro sin bitácora (la plantilla vacía, que no lleva datos de la tienda), con la misma publicación
     * que las exportaciones: completa, de un solo paso y sin reemplazar.
     */
    static Path escribirSinDatos(Destino destino, Contenido contenido) {
        Path temporal;
        try (LibroExcel libro = new LibroExcel()) {
            contenido.llenar(libro);
            temporal = libro.prepararTemporal(destino.ruta());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        try {
            String nombre = destino.ruta().getFileName().toString();
            String base = nombre.toLowerCase().endsWith(".xlsx") ? nombre.substring(0, nombre.length() - 5) : nombre;
            Path candidato = destino.ruta();
            for (int n = 2; ; n++) {
                try {
                    LibroExcel.publicarSinReemplazar(temporal, candidato);
                    LibroExcel.permisosDeDocumento(candidato);
                    return candidato;
                } catch (java.nio.file.FileAlreadyExistsException ocupado) {
                    candidato = destino.ruta().resolveSibling(base + " (" + n + ").xlsx");
                }
            }
        } catch (LibroExcel.CarpetaSinPublicacionSegura e) {
            throw new ValidacionException(CARPETA_INSEGURA);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            try {
                java.nio.file.Files.deleteIfExists(temporal);
            } catch (IOException ignorada) {
                // un temporal oculto que quedó: no afecta al jefe
            }
        }
    }

    /**
     * Exporta con constancia, en tres pasos:
     * <ol>
     *   <li>El libro se prepara en un temporal privado (el jefe se comprueba al leer los datos).</li>
     *   <li>Se <b>confirma en la bitácora</b> «Exportación iniciada» (otra vez con el jefe y su sesión vigente).
     *       Si no se puede anotar, el archivo no aparece.</li>
     *   <li>Se publica y se anota el resultado («lista» o «fallida»). Si lo único que falla es anotar el final,
     *       el archivo ya está y el inicio quedó anotado: se le dice al jefe.</li>
     * </ol>
     */
    private Exportacion exportar(Destino destino, String que, Contenido contenido) {
        Path temporal;
        try (LibroExcel libro = new LibroExcel()) {
            contenido.llenar(libro);
            temporal = libro.prepararTemporal(destino.ruta());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        try {
            String sesion = Permisos.sesionDelTrabajo();
            int jefe = bd.enTransaccion(c -> {
                Usuario u = permisos.exigirJefe();
                bitacora.registrar(u.id(), Evento.EXPORTACION_EXCEL, "Iniciada: " + que + " → " + destino.ruta().getFileName());
                return u.id();
            });
            Path publicado;
            try {
                publicado = publicarConSesion(temporal, destino.ruta(), sesion);
            } catch (LibroExcel.CarpetaSinPublicacionSegura e) {
                anotar(jefe, "Fallida (carpeta sin guardado seguro): " + que);
                throw new ValidacionException(CARPETA_INSEGURA);
            } catch (IOException | RuntimeException e) {
                anotar(jefe, "Fallida (no se pudo guardar el archivo): " + que);
                throw e instanceof IOException io ? new UncheckedIOException(io) : (RuntimeException) e;
            }
            if (publicado == null) {
                anotar(jefe, "Cancelada (la sesión se cerró o dejó de valer antes de guardar): " + que);
                throw new ValidacionException("La sesión se cerró o dejó de valer antes de guardar el archivo: "
                        + "no se guardó nada.");
            }
            LibroExcel.permisosDeDocumento(publicado);
            boolean anotado = anotar(jefe, "Lista: " + que + " → " + publicado.getFileName());
            return new Exportacion(publicado, 0, anotado);
        } finally {
            try {
                java.nio.file.Files.deleteIfExists(temporal);
            } catch (IOException ignorada) {
                // un temporal oculto que quedó: no afecta al jefe
            }
        }
    }

    /**
     * Publica sin reemplazar nunca, solo si la sesión sigue siendo la que lo pidió y sigue vigente (el jefe sigue
     * activo y con el mismo acceso: si cambió su contraseña o lo desactivaron, no se publica). Dentro del candado de la sesión
     * (que también usa «Cerrar sesión») va <b>un solo intento</b> de publicar; si el nombre está ocupado, se sale,
     * se elige «nombre (n).xlsx» y se vuelve a intentar. Así cerrar sesión nunca espera más que un intento.
     *
     * @return dónde quedó, o null si la sesión ya no está (no se publicó nada)
     */
    private Path publicarConSesion(Path temporal, Path ruta, String sesion) throws IOException {
        String nombre = ruta.getFileName().toString();
        String base = nombre.toLowerCase().endsWith(".xlsx") ? nombre.substring(0, nombre.length() - 5) : nombre;
        Path candidato = ruta;
        for (int n = 2; ; n++) {
            Path intento = candidato;
            boolean[] ocupado = {false};
            boolean[] cerrada = {false};
            // El jefe se relee (con su versión) sin que una revocación pueda confirmarse hasta publicar; el candado
            // de la sesión envuelve solo la escritura del archivo (es lo único que espera «Cerrar sesión»)
            boolean vigente = permisos.siElJefeSigueVigente(() -> {
                cerrada[0] = !Sesion.siSigueVigente(sesion, () -> {
                    try {
                        LibroExcel.publicarSinReemplazar(temporal, intento);
                    } catch (java.nio.file.FileAlreadyExistsException e) {
                        ocupado[0] = true;
                    }
                });
            });
            if (!vigente || cerrada[0]) {
                return null;
            }
            if (!ocupado[0]) {
                return intento;
            }
            candidato = ruta.resolveSibling(base + " (" + n + ").xlsx");
        }
    }

    /** Anota el resultado de una exportación ya autorizada. @return false si no se pudo anotar */
    private boolean anotar(int jefe, String detalle) {
        try {
            bd.enTransaccion(c -> {
                bitacora.registrar(jefe, Evento.EXPORTACION_EXCEL, detalle);
                return null;
            });
            return true;
        } catch (RuntimeException e) {
            e.printStackTrace();
            return false;
        }
    }

    private static String nombre(Map<Long, String> nombres, Long id) {
        return id == null ? null : nombres.get(id);
    }

    private static String rango(Periodo p) {
        return p.dias() == 1 ? p.desde().toString() : p.desde() + " a " + p.hasta();
    }

    /** "EFECTIVO,TARJETA" → "Efectivo, Tarjeta". */
    private static String formasDePago(String metodos) {
        return Arrays.stream(metodos.split(",")).filter(m -> !m.isBlank())
                .map(m -> MetodoPago.valueOf(m.trim()).etiqueta()).collect(Collectors.joining(", "));
    }
}
