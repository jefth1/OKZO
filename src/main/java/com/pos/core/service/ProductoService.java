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
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Catálogo de productos que administra el jefe: alta, edición, activar y desactivar.
 *
 * <p>La existencia nunca se edita aquí: la inicial entra como movimiento ENTRADA y después solo
 * cambia con entradas, ajustes, ventas y devoluciones ({@link InventarioService}). Los cambios de
 * precio y de costo quedan en la bitácora.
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

    /** Productos para el jefe o para un cajero con «Ver productos e inventario» (sin costos si no le tocan). */
    public List<Producto> listar(FiltroProductos filtro) {
        return bd.enLectura(c -> {
            Usuario u = permisos.exigir(com.pos.core.model.Permiso.VER_INVENTARIO);
            List<Producto> lista = productos.listar(filtro == null ? FiltroProductos.TODOS : filtro);
            return permisos.veCostos(u) ? lista : lista.stream().map(Permisos::sinCosto).toList();
        });
    }

    /** El producto tal como está guardado ahora (p. ej. para refrescar un diálogo). */
    public Producto buscar(long id) {
        return bd.enLectura(c -> {
            Usuario u = permisos.exigir(com.pos.core.model.Permiso.VER_INVENTARIO);
            return permisos.paraVer(exigir(id), u);
        });
    }

    /** Proveedores activos para elegir en el producto (su directorio llega en la sección D). */
    public List<Proveedor> proveedores() {
        permisos.exigirJefe();
        return proveedores.listar(false);
    }

    /** ¿Ya no se le puede cambiar la unidad? (Tiene movimientos o está en una venta pausada o reanudada.) */
    public boolean unidadFija(long id) {
        permisos.exigirJefe();
        return productos.tieneMovimientos(id) || productos.enVentasAbiertas(id);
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
                // Costo 0 = no se sabe (mismo criterio que las entradas)
                productos.moverExistencia(id, existenciaInicial, TipoMovimiento.ENTRADA, "Alta del producto",
                        jefe.id(), Fechas.marca(reloj), d.costoCentavos() > 0 ? d.costoCentavos() : null,
                        d.proveedorId());
            }
            bitacora.registrar(jefe.id(), Evento.ALTA_PRODUCTO,
                    d.nombre() + " a " + Dinero.formato(d.precioCentavos()) + " por " + d.unidad().abreviatura());
            return productos.buscarPorId(id).orElseThrow();
        });
    }

    /**
     * Cambia los datos del producto (no su existencia ni si está activo).
     *
     * @param original los datos con los que se abrió el formulario ({@link DatosProducto#de}). Si otra
     *                 ventana los cambió mientras tanto, no se guarda nada: se avisa qué cambió para que
     *                 el jefe lo revise (si no, su copia vieja deshacería el otro cambio, p. ej. la marca
     *                 de alcohol).
     * @throws ProductoDesactualizadoException si el producto cambió desde que se abrió el formulario
     */
    public Producto editar(long id, DatosProducto original, DatosProducto datos) {
        DatosProducto d = normalizar(datos);
        Objects.requireNonNull(original, "original");
        return bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            Producto actual = exigir(id);
            DatosProducto vigente = DatosProducto.de(actual);
            List<String> cambios = diferencias(original, vigente);
            if (!cambios.isEmpty()) {
                // Lleva la MISMA versión que se comparó: el formulario se pone al día con ella
                throw new ProductoDesactualizadoException(actual.nombre(), cambios, vigente);
            }
            if (actual.unidad() != d.unidad() && (productos.tieneMovimientos(id) || productos.enVentasAbiertas(id))) {
                // Las cantidades guardadas (ventas, entradas, tickets en pausa) se leerían en otra unidad
                throw new ValidacionException("«" + actual.nombre() + "» ya tiene movimientos o está en una venta en "
                        + "pausa: no se puede cambiar de " + nombreUnidad(actual.unidad()) + " a "
                        + nombreUnidad(d.unidad()) + ". Desactívalo y da de alta uno nuevo con otro código.");
            }
            validarReferencias(d, actual);
            productos.actualizar(id, d);
            if (actual.precioCentavos() != d.precioCentavos()) {
                bitacora.registrar(jefe.id(), Evento.CAMBIO_PRECIO, d.nombre() + ": "
                        + Dinero.formato(actual.precioCentavos()) + " → " + Dinero.formato(d.precioCentavos()));
            }
            if (actual.costoCentavos() != d.costoCentavos()) {
                bitacora.registrar(jefe.id(), Evento.CAMBIO_COSTO, d.nombre() + ": "
                        + Dinero.formato(actual.costoCentavos()) + " → " + Dinero.formato(d.costoCentavos()));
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

    /**
     * El producto cambió en otra ventana desde que se abrió el formulario. Trae la versión guardada con
     * la que se comparó ({@link #vigente}) para que el formulario se ponga al día exactamente con ella.
     */
    public static class ProductoDesactualizadoException extends ValidacionException {

        private final transient DatosProducto vigente;

        public ProductoDesactualizadoException(String nombre, List<String> cambios, DatosProducto vigente) {
            super("Mientras editabas, alguien más cambió «" + nombre + "»: " + String.join(", ", cambios) + ".");
            this.vigente = vigente;
        }

        public DatosProducto vigente() {
            return vigente;
        }
    }

    private Producto exigir(long id) {
        return productos.buscarPorId(id)
                .orElseThrow(() -> new ValidacionException("Ese producto ya no existe. Vuelve a abrir la lista."));
    }

    /** Qué datos cambiaron entre dos versiones, en palabras del jefe ("precio $29.50 → $31.00"). */
    private static List<String> diferencias(DatosProducto antes, DatosProducto ahora) {
        List<String> cambios = new ArrayList<>();
        if (!Objects.equals(antes.codigoBarras(), ahora.codigoBarras())) {
            cambios.add("código");
        }
        if (!Objects.equals(antes.nombre(), ahora.nombre())) {
            cambios.add("nombre (ahora «" + ahora.nombre() + "»)");
        }
        if (!Objects.equals(antes.categoriaId(), ahora.categoriaId())) {
            cambios.add("categoría");
        }
        if (!Objects.equals(antes.proveedorId(), ahora.proveedorId())) {
            cambios.add("proveedor");
        }
        if (antes.unidad() != ahora.unidad()) {
            cambios.add("unidad (ahora por " + nombreUnidad(ahora.unidad()) + ")");
        }
        if (antes.precioCentavos() != ahora.precioCentavos()) {
            cambios.add("precio " + Dinero.formato(antes.precioCentavos()) + " → " + Dinero.formato(ahora.precioCentavos()));
        }
        if (antes.costoCentavos() != ahora.costoCentavos()) {
            cambios.add("costo " + Dinero.formato(antes.costoCentavos()) + " → " + Dinero.formato(ahora.costoCentavos()));
        }
        if (antes.stockMinimo() != ahora.stockMinimo()) {
            cambios.add("stock mínimo");
        }
        if (antes.esAlcohol() != ahora.esAlcohol()) {
            cambios.add(ahora.esAlcohol() ? "ahora es bebida alcohólica" : "ya no es bebida alcohólica");
        }
        return cambios;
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
