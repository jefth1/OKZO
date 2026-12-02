package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.dao.CategoriaDAO;
import com.pos.core.dao.ProductoDAO;
import com.pos.core.dao.ProveedorDAO;
import com.pos.core.dao.ReporteDAO.RenglonTicketFila;
import com.pos.core.dao.ReporteDAO.TicketFila;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.Turno;
import com.pos.core.model.Evento;
import com.pos.core.model.Inventario.Categoria;
import com.pos.core.model.Inventario.FiltroProductos;
import com.pos.core.model.Inventario.Movimiento;
import com.pos.core.model.Inventario.Proveedor;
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
import com.pos.core.util.LibroExcel;
import com.pos.core.util.LibroExcel.Cantidad;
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

    /** Cuántos movimientos de inventario (los más recientes) entran en la exportación. */
    public static final int MAX_MOVIMIENTOS = 20_000;

    private final ConexionBD bd;
    private final ProductoDAO productos;
    private final CategoriaDAO categorias;
    private final ProveedorDAO proveedores;
    private final ReporteService reportes;
    private final Permisos permisos;
    private final BitacoraDAO bitacora;

    public ExcelService(ConexionBD bd, ProductoDAO productos, CategoriaDAO categorias, ProveedorDAO proveedores,
                        ReporteService reportes, Permisos permisos, BitacoraDAO bitacora) {
        this.bd = bd;
        this.productos = productos;
        this.categorias = categorias;
        this.proveedores = proveedores;
        this.reportes = reportes;
        this.permisos = permisos;
        this.bitacora = bitacora;
    }

    // ---------- Productos e inventario ----------

    private record Catalogo(List<Producto> productos, Map<Long, String> categorias, Map<Long, String> proveedores) {
    }

    private Catalogo catalogo() {
        return bd.enLectura(c -> {
            permisos.exigirJefe();
            return new Catalogo(productos.listar(new FiltroProductos("", null, true, false)),
                    categorias.listar(true).stream().collect(Collectors.toMap(Categoria::id, Categoria::nombre)),
                    proveedores.listar(true).stream().collect(Collectors.toMap(Proveedor::id, Proveedor::nombre)));
        });
    }

    /** Todos los productos (activos y desactivados) con sus datos. @return cuántos se exportaron */
    public int exportarProductos(Path destino) {
        Catalogo cat = catalogo();
        exportar(destino, "Productos (" + cat.productos().size() + ")", libro -> {
            libro.hoja("Productos", "Código de barras", "Nombre", "Categoría", "Unidad", "Precio", "Costo",
                    "Existencia", "Stock mínimo", "Alcohol", "Proveedor", "Activo");
            for (Producto p : cat.productos()) {
                libro.fila(p.codigoBarras(), p.nombre(), nombre(cat.categorias(), p.categoriaId()), p.unidad().etiqueta(),
                        new Pesos(p.precioCentavos()), p.costoCentavos() == 0 ? null : new Pesos(p.costoCentavos()),
                        new Cantidad(p.existencia(), p.unidad()), new Cantidad(p.stockMinimo(), p.unidad()),
                        p.esAlcohol(), nombre(cat.proveedores(), p.proveedorId()), p.activo());
            }
        });
        return cat.productos().size();
    }

    /** Existencias con su estado y valor, y los movimientos más recientes. @return cuántos productos */
    public int exportarInventario(Path destino) {
        record Datos(List<Producto> productos, List<Movimiento> movimientos) {
        }
        Datos d = bd.enLectura(c -> {
            permisos.exigirJefe();
            return new Datos(productos.listar(new FiltroProductos("", null, false, false)),
                    productos.movimientos(null, MAX_MOVIMIENTOS, null));
        });
        exportar(destino, "Inventario (" + d.productos().size() + " productos, " + d.movimientos().size() + " movimientos)", libro -> {
            libro.hoja("Existencias", "Producto", "Unidad", "Existencia", "Stock mínimo", "Estado", "Costo",
                    "Valor al costo");
            for (Producto p : d.productos()) {
                String estado = p.existencia() < 0 ? "Negativo" : p.requiereResurtir() ? "Bajo" : "Bien";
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
        return d.productos().size();
    }

    // ---------- Ventas, reporte y cortes ----------

    /** Tickets del periodo y sus renglones, en dos hojas. @return cuántos tickets */
    public int exportarVentas(Periodo periodo, Path destino) {
        VentasDetalladas v = reportes.ventasDetalladas(periodo);
        exportar(destino, "Ventas " + rango(periodo) + " (" + v.tickets().size() + " tickets)", libro -> {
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
        return v.tickets().size();
    }

    /** El reporte que el jefe está viendo, una hoja por lista. */
    public void exportarReporte(Reporte r, Path destino) {
        permisos.exigirJefe(); // el reporte ya lo leyó el jefe; se confirma antes de escribirlo a disco
        exportar(destino, "Reporte " + rango(r.periodo()), libro -> {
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
    }

    /** Historial de cortes del periodo. @return cuántos turnos */
    public int exportarCortes(Periodo periodo, Path destino) {
        List<CorteHistorial> cortes = reportes.cortes(periodo);
        exportar(destino, "Cortes " + rango(periodo) + " (" + cortes.size() + " turnos)", libro -> {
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
        return cortes.size();
    }

    // ---------- Apoyo ----------

    @FunctionalInterface
    interface Contenido {
        void llenar(LibroExcel libro);
    }

    /** Escribe un libro sin bitácora (la plantilla vacía, que no lleva datos de la tienda). */
    static void escribir(Path destino, Contenido contenido) {
        try (LibroExcel libro = new LibroExcel()) {
            contenido.llenar(libro);
            libro.guardar(destino);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Exporta con constancia: el libro se prepara en un temporal y se <b>publica dentro de la misma
     * transacción</b> que registra la bitácora (y vuelve a exigir al jefe). Si la bitácora no se puede escribir,
     * el archivo no aparece; si no se puede mover, la bitácora se revierte. Nunca salen datos sin registro.
     */
    private void exportar(Path destino, String que, Contenido contenido) {
        Path temporal;
        try (LibroExcel libro = new LibroExcel()) {
            contenido.llenar(libro);
            temporal = libro.prepararTemporal(destino);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        try {
            bd.enTransaccion(c -> {
                Usuario jefe = permisos.exigirJefe();
                bitacora.registrar(jefe.id(), Evento.EXPORTACION_EXCEL, que + " → " + destino.getFileName());
                try {
                    LibroExcel.publicar(temporal, destino);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
                return null;
            });
        } finally {
            try {
                java.nio.file.Files.deleteIfExists(temporal);
            } catch (IOException ignorada) {
                // un temporal oculto que quedó: no afecta al jefe
            }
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
