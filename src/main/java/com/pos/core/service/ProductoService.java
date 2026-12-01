package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.dao.CategoriaDAO;
import com.pos.core.dao.ProductoDAO;
import com.pos.core.dao.ProductoDAO.TipoMovimiento;
import com.pos.core.dao.ProveedorDAO;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.Evento;
import com.pos.core.model.Inventario.Categoria;
import com.pos.core.model.Inventario.DatosProducto;
import com.pos.core.model.Inventario.FiltroProductos;
import com.pos.core.model.Inventario.Proveedor;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.model.Usuario;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import java.time.Clock;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Catálogo de productos que administra el jefe: alta, edición, activar y desactivar.
 *
 * <p>La existencia nunca se edita aquí: la inicial entra como movimiento ENTRADA y después solo
 * cambia con entradas, ajustes, ventas y devoluciones ({@link InventarioService}). Los cambios de
 * precio quedan en la bitácora.
 */
public class ProductoService {

    public static final int MAX_NOMBRE = 80;
    public static final int MAX_CODIGO = 32;
    /** Precio y costo máximos por unidad: $100,000.00. */
    public static final long MAX_PRECIO_CENTAVOS = 10_000_000L;
    /** Cantidad máxima en un movimiento o mínimo de stock: 999,999 unidades (en milésimas). */
    public static final long MAX_CANTIDAD = 999_999L * Unidad.MIL;

    /** Códigos de barras o internos: letras, números, guion y punto (sin espacios). */
    private static final Pattern CODIGO = Pattern.compile("[\\p{Alnum}.\\-]{1," + MAX_CODIGO + "}");

    private final ConexionBD bd;
    private final ProductoDAO productos;
    private final CategoriaDAO categorias;
    private final ProveedorDAO proveedores;
    private final Permisos permisos;
    private final BitacoraDAO bitacora;
    private final Clock reloj;

    public ProductoService(ConexionBD bd, ProductoDAO productos, CategoriaDAO categorias, ProveedorDAO proveedores,
                           Permisos permisos, BitacoraDAO bitacora, Clock reloj) {
        this.bd = bd;
        this.productos = productos;
        this.categorias = categorias;
        this.proveedores = proveedores;
        this.permisos = permisos;
        this.bitacora = bitacora;
        this.reloj = reloj;
    }

    public List<Producto> listar(FiltroProductos filtro) {
        permisos.exigirJefe();
        return productos.listar(filtro == null ? FiltroProductos.TODOS : filtro);
    }

    /** Proveedores activos para elegir en el producto (su directorio llega en la sección D). */
    public List<Proveedor> proveedores() {
        permisos.exigirJefe();
        return proveedores.listar(false);
    }

    /** ¿Ya no se le puede cambiar la unidad? (Tiene movimientos de inventario.) */
    public boolean unidadFija(long id) {
        permisos.exigirJefe();
        return productos.tieneMovimientos(id);
    }

    /**
     * Da de alta un producto activo.
     *
     * @param existenciaInicial en milésimas (0 si aún no hay mercancía); entra como movimiento ENTRADA
     */
    public Producto crear(DatosProducto datos, long existenciaInicial) {
        DatosProducto d = normalizar(datos);
        validarCantidad(existenciaInicial, d.unidad(), "La existencia inicial", true);
        return bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            validarReferencias(d, null);
            long id = productos.insertar(new Producto(0, d.codigoBarras(), d.nombre(), d.categoriaId(),
                    d.proveedorId(), d.unidad(), d.precioCentavos(), d.costoCentavos(), 0, d.stockMinimo(),
                    d.esAlcohol(), true));
            if (existenciaInicial > 0) {
                productos.moverExistencia(id, existenciaInicial, TipoMovimiento.ENTRADA, "Alta del producto",
                        jefe.id(), Fechas.marca(reloj), d.costoCentavos() > 0 ? d.costoCentavos() : null,
                        d.proveedorId());
            }
            bitacora.registrar(jefe.id(), Evento.ALTA_PRODUCTO,
                    d.nombre() + " a " + Dinero.formato(d.precioCentavos()) + " por " + d.unidad().abreviatura());
            return productos.buscarPorId(id).orElseThrow();
        });
    }

    /** Cambia los datos del producto (no su existencia ni si está activo). */
    public Producto editar(long id, DatosProducto datos) {
        DatosProducto d = normalizar(datos);
        return bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            Producto actual = exigir(id);
            if (actual.unidad() != d.unidad() && productos.tieneMovimientos(id)) {
                // Las cantidades guardadas (ventas, entradas) se leerían en otra unidad: 5 piezas pasarían a 5 kg
                throw new ValidacionException("«" + actual.nombre() + "» ya tiene movimientos de inventario: no se puede "
                        + "cambiar de " + nombreUnidad(actual.unidad()) + " a " + nombreUnidad(d.unidad())
                        + ". Desactívalo y da de alta uno nuevo con otro código.");
            }
            validarReferencias(d, actual);
            productos.actualizar(id, d);
            if (actual.precioCentavos() != d.precioCentavos()) {
                bitacora.registrar(jefe.id(), Evento.CAMBIO_PRECIO, d.nombre() + ": "
                        + Dinero.formato(actual.precioCentavos()) + " → " + Dinero.formato(d.precioCentavos()));
            }
            return exigir(id);
        });
    }

    /** Desactivado ya no aparece en Caja (ni por código ni en la búsqueda); su historial se conserva. */
    public Producto cambiarActivo(long id, boolean activo) {
        return bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            Producto actual = exigir(id);
            if (actual.activo() == activo) {
                return actual;
            }
            productos.cambiarActivo(id, activo);
            bitacora.registrar(jefe.id(), activo ? Evento.PRODUCTO_REACTIVADO : Evento.PRODUCTO_DESACTIVADO,
                    actual.nombre());
            return exigir(id);
        });
    }

    private Producto exigir(long id) {
        return productos.buscarPorId(id)
                .orElseThrow(() -> new ValidacionException("Ese producto ya no existe. Vuelve a abrir la lista."));
    }

    /**
     * Código único (también contra desactivados), categoría y proveedor existentes y activos. Si el
     * producto ya tenía una categoría o proveedor que después se desactivó, puede conservarlo.
     */
    private void validarReferencias(DatosProducto d, Producto actual) {
        if (d.codigoBarras() != null) {
            productos.buscarPorCodigoCualquiera(d.codigoBarras())
                    .filter(otro -> actual == null || otro.id() != actual.id())
                    .ifPresent(otro -> {
                        throw new ValidacionException("El código " + d.codigoBarras() + " ya es de «" + otro.nombre() + "»"
                                + (otro.activo() ? "." : " (desactivado): reactívalo en lugar de darlo de alta otra vez."));
                    });
        }
        if (d.categoriaId() != null) {
            Categoria categoria = categorias.buscarPorId(d.categoriaId())
                    .orElseThrow(() -> new ValidacionException("Esa categoría ya no existe. Elige otra."));
            boolean conservada = actual != null && d.categoriaId().equals(actual.categoriaId());
            if (!categoria.activa() && !conservada) {
                throw new ValidacionException("La categoría «" + categoria.nombre() + "» está desactivada. Elige otra.");
            }
        }
        if (d.proveedorId() != null) {
            Proveedor proveedor = proveedores.buscarPorId(d.proveedorId())
                    .orElseThrow(() -> new ValidacionException("Ese proveedor ya no existe. Elige otro."));
            boolean conservado = actual != null && d.proveedorId().equals(actual.proveedorId());
            if (!proveedor.activo() && !conservado) {
                throw new ValidacionException("El proveedor «" + proveedor.nombre() + "» está desactivado. Elige otro.");
            }
        }
    }

    /** Limpia y valida lo capturado; devuelve los datos listos para guardar. */
    static DatosProducto normalizar(DatosProducto d) {
        if (d == null) {
            throw new ValidacionException("Faltan los datos del producto.");
        }
        String nombre = d.nombre() == null ? "" : d.nombre().trim().replaceAll("\\s+", " ");
        if (nombre.isEmpty()) {
            throw new ValidacionException("Escribe el nombre del producto.");
        }
        if (nombre.length() > MAX_NOMBRE) {
            throw new ValidacionException("El nombre puede tener hasta " + MAX_NOMBRE + " letras.");
        }
        String codigo = d.codigoBarras() == null ? "" : d.codigoBarras().trim();
        if (!codigo.isEmpty() && !CODIGO.matcher(codigo).matches()) {
            throw new ValidacionException("El código puede tener hasta " + MAX_CODIGO
                    + " letras o números, sin espacios. Si no tiene, déjalo vacío.");
        }
        if (d.unidad() == null) {
            throw new ValidacionException("Elige si se vende por pieza o por kilo.");
        }
        if (d.precioCentavos() <= 0) {
            throw new ValidacionException("Escribe el precio de venta (mayor a $0.00).");
        }
        if (d.precioCentavos() > MAX_PRECIO_CENTAVOS || d.costoCentavos() > MAX_PRECIO_CENTAVOS) {
            throw new ValidacionException("El precio y el costo pueden ser hasta " + Dinero.formato(MAX_PRECIO_CENTAVOS) + ".");
        }
        if (d.costoCentavos() < 0) {
            throw new ValidacionException("El costo no puede ser negativo.");
        }
        validarCantidad(d.stockMinimo(), d.unidad(), "El stock mínimo", true);
        return new DatosProducto(codigo.isEmpty() ? null : codigo, nombre, d.categoriaId(), d.proveedorId(), d.unidad(),
                d.precioCentavos(), d.costoCentavos(), d.stockMinimo(), d.esAlcohol());
    }

    /**
     * Cantidad en milésimas: no negativa (ni cero si no se permite), hasta {@link #MAX_CANTIDAD} y, en
     * piezas, completa.
     */
    static void validarCantidad(long milesimas, Unidad unidad, String que, boolean ceroPermitido) {
        if (milesimas < 0 || (milesimas == 0 && !ceroPermitido)) {
            throw new ValidacionException(que + " debe ser mayor a cero.");
        }
        if (milesimas > MAX_CANTIDAD) {
            throw new ValidacionException(que + " puede ser hasta " + unidad.formato(MAX_CANTIDAD) + ".");
        }
        if (unidad == Unidad.PIEZA && milesimas % Unidad.MIL != 0) {
            throw new ValidacionException(que + " va en piezas completas.");
        }
    }

    static String nombreUnidad(Unidad unidad) {
        return unidad == Unidad.PIEZA ? "pieza" : "kilo";
    }
}
