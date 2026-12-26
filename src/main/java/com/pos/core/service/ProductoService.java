package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.dao.CategoriaDAO;
import com.pos.core.dao.PaqueteDAO;
import com.pos.core.dao.ProductoDAO;
import com.pos.core.dao.ProductoDAO.TipoMovimiento;
import com.pos.core.dao.ProveedorDAO;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.Evento;
import com.pos.core.model.Permiso;
import com.pos.core.model.Inventario.AltaPendiente;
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
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Catálogo de productos: alta, edición, activar y desactivar.
 *
 * <p>El jefe lo puede todo. Un cajero, lo que el jefe le permite (G3c): con «Alta y edición de productos» propone
 * productos nuevos, que quedan por aprobar (Caja no los vende hasta que el jefe los apruebe), y cambia nombre, código,
 * categoría, proveedor y mínimo; con «Cambiar precios y costos», precio, costo y unidad. El servicio valida cada campo
 * con el permiso, aunque la pantalla lo oculte. Puede marcar un producto como alcohol, nunca quitar la marca.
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

    /** Un código escaneado en el campo del nombre. */
    private static final Pattern PARECE_CODIGO = Pattern.compile("\\d{8,}");

    private final ConexionBD bd;
    private final ProductoDAO productos;
    private final PaqueteDAO paquetes;
    private final CategoriaDAO categorias;
    private final ProveedorDAO proveedores;
    private final Permisos permisos;
    private final BitacoraDAO bitacora;
    private final Clock reloj;

    public ProductoService(ConexionBD bd, ProductoDAO productos, PaqueteDAO paquetes, CategoriaDAO categorias,
                           ProveedorDAO proveedores, Permisos permisos, BitacoraDAO bitacora, Clock reloj) {
        this.bd = bd;
        this.productos = productos;
        this.paquetes = paquetes;
        this.categorias = categorias;
        this.proveedores = proveedores;
        this.permisos = permisos;
        this.bitacora = bitacora;
        this.reloj = reloj;
    }

    /** Productos para el jefe o para un cajero con «Ver productos e inventario» (sin costos si no le tocan). */
    public List<Producto> listar(FiltroProductos filtro) {
        return bd.enLectura(c -> {
            Usuario u = permisos.exigir(Permiso.VER_INVENTARIO);
            List<Producto> lista = productos.listar(filtro == null ? FiltroProductos.TODOS : filtro);
            return permisos.veCostos(u) ? lista : lista.stream().map(Permisos::sinCosto).toList();
        });
    }

    /** El producto tal como está guardado ahora (p. ej. para refrescar un diálogo). */
    public Producto buscar(long id) {
        return bd.enLectura(c -> {
            Usuario u = permisos.exigir(Permiso.VER_INVENTARIO);
            return permisos.paraVer(exigir(id), u);
        });
    }

    /** Otro producto que ya se llama así: el mismo dado de alta dos veces parte en dos su existencia. */
    public Optional<Producto> conNombre(String nombre, Long menosEste) {
        return bd.enLectura(c -> {
            Usuario u = permisos.exigir(Permiso.ALTA_PRODUCTOS);
            return productos.conNombre(limpiarNombre(nombre)).stream()
                    .filter(p -> menosEste == null || p.id() != menosEste)
                    .findFirst().map(p -> permisos.paraVer(p, u));
        });
    }

    /** Proveedores activos para elegir en el producto (el jefe o quien puede dar de alta o editar productos). */
    public List<Proveedor> proveedores() {
        return bd.enLectura(c -> {
            permisos.exigirAlguno(Permiso.ALTA_PRODUCTOS, Permiso.PRECIOS_Y_COSTOS);
            return proveedores.listar(false);
        });
    }

    /** ¿Ya no se le puede cambiar la unidad? (Tiene movimientos o está en una venta pausada o reanudada.) */
    public boolean unidadFija(long id) {
        return bd.enLectura(c -> {
            permisos.exigirAlguno(Permiso.ALTA_PRODUCTOS, Permiso.PRECIOS_Y_COSTOS);
            return productos.tieneMovimientos(id) || productos.enVentasAbiertas(id);
        });
    }

    /** Lo que propuso el cajero en un producto por aprobar (para que el jefe lo revise), si sigue por aprobar. */
    public Optional<AltaPendiente> altaPendiente(long id) {
        return bd.enLectura(c -> {
            permisos.exigirJefe();
            return productos.altaPendiente(id);
        });
    }

    /** Cuántos productos activos esperan la aprobación del jefe (para Inicio). */
    public int porAprobar() {
        return bd.enLectura(c -> {
            permisos.exigirJefe();
            return productos.contarPorAprobar();
        });
    }

    /**
     * Da de alta un producto activo. Si lo da de alta un cajero (con «Alta y edición de productos»), queda por
     * aprobar: lo que llegó queda pendiente, sin movimiento, hasta que el jefe lo apruebe ({@link #aprobar}).
     *
     * @param existenciaInicial en milésimas (0 si aún no hay mercancía). Del jefe, entra como movimiento ENTRADA; de
     *                          un cajero, exige «Registrar entradas» y queda pendiente
     */
    public Producto crear(DatosProducto datos, long existenciaInicial) {
        DatosProducto d = normalizar(datos);
        validarCantidad(existenciaInicial, d.unidad(), "La existencia inicial", true);
        return bd.enTransaccion(c -> {
            Usuario u = permisos.exigir(Permiso.ALTA_PRODUCTOS);
            if (d.costoCentavos() != 0 && !permisos.veCostos(u)) {
                permisos.exigir(Permiso.PRECIOS_Y_COSTOS); // el costo del catálogo es de quien cambia costos
            }
            if (d.mayoreoCentavos() != null) {
                permisos.exigir(Permiso.PRECIOS_Y_COSTOS);
            }
            if (existenciaInicial > 0 && !u.esJefe()) {
                permisos.exigir(Permiso.REGISTRAR_ENTRADAS);
            }
            validarReferencias(d, null);
            String fecha = Fechas.marca(reloj);
            long id = productos.insertar(new Producto(0, d.codigoBarras(), d.nombre(), d.categoriaId(),
                    d.proveedorId(), d.unidad(), d.precioCentavos(), d.costoCentavos(), 0, d.stockMinimo(),
                    d.esAlcohol(), true, false, d.mayoreoCentavos()));
            Long costo = d.costoCentavos() > 0 ? d.costoCentavos() : null; // 0 = no se sabe (igual que las entradas)
            String detalle = d.nombre() + " a " + Dinero.formato(d.precioCentavos()) + " por " + d.unidad().abreviatura();
            if (u.esJefe()) {
                if (existenciaInicial > 0) {
                    productos.moverExistencia(id, existenciaInicial, TipoMovimiento.ENTRADA, "Alta del producto",
                            u.id(), fecha, costo, d.proveedorId());
                }
            } else {
                productos.guardarAltaPendiente(new AltaPendiente(id, u.id(), u.nombre(), fecha, d.unidad(),
                        existenciaInicial, costo, d.proveedorId()));
                detalle += ", por aprobar" + (existenciaInicial > 0
                        ? "; llegaron " + conUnidad(d.unidad(), existenciaInicial) : "");
            }
            bitacora.registrar(u.id(), Evento.ALTA_PRODUCTO, detalle);
            return permisos.paraVer(productos.buscarPorId(id).orElseThrow(), u);
        });
    }

    /**
     * El jefe revisa un producto que propuso un cajero y lo aprueba: guarda los datos revisados, registra como ENTRADA
     * lo que llegó con el alta y Caja ya lo puede vender. Todo o nada.
     *
     * @param original lo que el jefe vio al abrir la revisión; si otra ventana lo cambió, no se aprueba
     * @param cantidad lo que llegó, en milésimas de la unidad que se guarda (el jefe la revisa si cambió la unidad);
     *                 0 si no llegó nada
     */
    public Producto aprobar(long id, DatosProducto original, DatosProducto datos, long cantidad) {
        DatosProducto d = normalizar(datos);
        Objects.requireNonNull(original, "original");
        validarCantidad(cantidad, d.unidad(), "La cantidad que llegó", true);
        return bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            Producto actual = exigir(id);
            if (!actual.activo()) {
                // Desactivarlo fue rechazar la propuesta: para aprobarlo, primero se reactiva (con su aviso)
                throw new ValidacionException("«" + actual.nombre() + "» está desactivado: reactívalo antes de "
                        + "aprobarlo.");
            }
            AltaPendiente alta = productos.altaPendiente(id).orElseThrow(() -> new ValidacionException(
                    "«" + actual.nombre() + "» ya no está por aprobar: alguien más lo revisó. Vuelve a abrir la lista."));
            Producto guardado = guardarCambios(jefe, actual, original, d);
            if (cantidad > 0) {
                // El costo que confirmó el jefe (el formulario le muestra el del alta); vacío: la entrada va sin costo
                Long costo = d.costoCentavos() > 0 ? Long.valueOf(d.costoCentavos()) : null;
                productos.moverExistencia(id, cantidad, TipoMovimiento.ENTRADA, "Alta del producto (la registró "
                        + alta.propuestoPor() + ")", alta.usuarioId(), Fechas.marca(reloj), costo, d.proveedorId(),
                        costo == null ? null : pagado(d.unidad().importe(costo, cantidad)), null);
            }
            productos.aprobar(id);
            bitacora.registrar(jefe.id(), Evento.PRODUCTO_APROBADO, guardado.nombre() + " a "
                    + Dinero.formato(d.precioCentavos()) + " por " + d.unidad().abreviatura() + " (lo dio de alta "
                    + alta.propuestoPor() + (cantidad > 0 ? "; entraron " + conUnidad(d.unidad(), cantidad) : "") + ")");
            return exigir(id);
        });
    }

    /** Lo que llegó con el alta de un cajero fue una compra (no inventario que ya había); 0 = no se sabe. */
    private static Long pagado(long importe) {
        return importe > 0 ? Long.valueOf(importe) : null;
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
            Usuario u = permisos.exigirAlguno(Permiso.ALTA_PRODUCTOS, Permiso.PRECIOS_Y_COSTOS);
            Producto guardado = guardarCambios(u, exigir(id), original, d);
            return permisos.paraVer(guardado, u);
        });
    }

    /**
     * Valida y guarda la edición dentro de la transacción de quien llama. Un cajero solo cambia los campos que le
     * permite el jefe, y sin «Cambiar precios y costos» no ve el costo: se compara y se conserva el guardado.
     */
    private Producto guardarCambios(Usuario u, Producto actual, DatosProducto original, DatosProducto capturado) {
        long id = actual.id();
        boolean veCostos = permisos.veCostos(u);
        // Sin costos, el formulario trae 0: se compara contra lo que puede ver y se guarda el costo que ya tenía
        DatosProducto vigente = DatosProducto.de(veCostos ? actual : Permisos.sinCosto(actual));
        DatosProducto d = veCostos ? capturado : conCosto(capturado, actual.costoCentavos());
        List<String> cambios = diferencias(original, vigente);
        if (!cambios.isEmpty()) {
            // Lleva la MISMA versión que se comparó: el formulario se pone al día con ella
            throw new ProductoDesactualizadoException(actual.nombre(), cambios, vigente);
        }
        if (!u.esJefe()) {
            exigirPermisosDeCampos(u, actual, d);
        }
        if (actual.unidad() != d.unidad() && (productos.tieneMovimientos(id) || productos.enVentasAbiertas(id))) {
            // Las cantidades guardadas (ventas, entradas, tickets en pausa) se leerían en otra unidad
            throw new ValidacionException("«" + actual.nombre() + "» ya tiene movimientos o está en una venta en "
                    + "pausa: no se puede cambiar de " + nombreUnidad(actual.unidad()) + " a "
                    + nombreUnidad(d.unidad()) + ". Desactívalo y da de alta uno nuevo con otro código.");
        }
        if (d.unidad() == Unidad.KG && !paquetes.deProducto(id).isEmpty()) {
            throw new ValidacionException("«" + actual.nombre() + "» se vende también en paquete, y los paquetes van por "
                    + "pieza: quítalos antes de cambiarlo a kilo.");
        }
        validarReferencias(d, actual);
        productos.actualizar(id, d);
        if (actual.precioCentavos() != d.precioCentavos()) {
            bitacora.registrar(u.id(), Evento.CAMBIO_PRECIO, d.nombre() + ": "
                    + Dinero.formato(actual.precioCentavos()) + " → " + Dinero.formato(d.precioCentavos()));
        }
        if (actual.costoCentavos() != d.costoCentavos()) {
            bitacora.registrar(u.id(), Evento.CAMBIO_COSTO, d.nombre() + ": "
                    + Dinero.formato(actual.costoCentavos()) + " → " + Dinero.formato(d.costoCentavos()));
        }
        if (!Objects.equals(actual.mayoreoCentavos(), d.mayoreoCentavos())) {
            bitacora.registrar(u.id(), Evento.CAMBIO_PRECIO, d.nombre() + ", mayoreo: "
                    + mayoreo(actual.mayoreoCentavos()) + " → " + mayoreo(d.mayoreoCentavos()));
        }
        if (!u.esJefe()) {
            // Lo delegado queda en la bitácora con el cajero (los precios y el costo ya van arriba)
            List<String> otros = diferencias(DatosProducto.de(actual), conSusPrecios(d, actual));
            if (!otros.isEmpty()) {
                bitacora.registrar(u.id(), Evento.PRODUCTO_EDITADO, actual.nombre() + ": " + String.join(", ", otros));
            }
        }
        return exigir(id);
    }

    /**
     * Cada campo que cambia, con su permiso. Datos (nombre, código, categoría, proveedor, mínimo): «Alta y edición de
     * productos». Precio y unidad: «Cambiar precios y costos», salvo en un producto por aprobar (es una propuesta que
     * el jefe revisa). Costo y mayoreo: siempre «Cambiar precios y costos». Alcohol: se puede marcar (con «Alta y
     * edición»), no quitar.
     */
    private void exigirPermisosDeCampos(Usuario u, Producto actual, DatosProducto d) {
        if (!Objects.equals(actual.codigoBarras(), d.codigoBarras()) || !Objects.equals(actual.nombre(), d.nombre())
                || !Objects.equals(actual.categoriaId(), d.categoriaId())
                || !Objects.equals(actual.proveedorId(), d.proveedorId()) || actual.stockMinimo() != d.stockMinimo()) {
            permisos.exigir(Permiso.ALTA_PRODUCTOS);
        }
        if (actual.precioCentavos() != d.precioCentavos() || actual.unidad() != d.unidad()) {
            if (!(actual.porAprobar() && permisos.puede(u, Permiso.ALTA_PRODUCTOS))) {
                permisos.exigir(Permiso.PRECIOS_Y_COSTOS);
            }
        }
        if (actual.costoCentavos() != d.costoCentavos()
                || !Objects.equals(actual.mayoreoCentavos(), d.mayoreoCentavos())) {
            permisos.exigir(Permiso.PRECIOS_Y_COSTOS);
        }
        if (actual.esAlcohol() && !d.esAlcohol()) {
            throw new ValidacionException("Solo el jefe puede quitar la marca de bebida alcohólica.");
        }
        if (!actual.esAlcohol() && d.esAlcohol()) {
            permisos.exigir(Permiso.ALTA_PRODUCTOS); // clasificar el producto es dato del producto
        }
    }

    private static DatosProducto conCosto(DatosProducto d, long costo) {
        return new DatosProducto(d.codigoBarras(), d.nombre(), d.categoriaId(), d.proveedorId(), d.unidad(),
                d.precioCentavos(), costo, d.stockMinimo(), d.esAlcohol(), d.mayoreoCentavos());
    }

    /** Los datos de {@code d} con los precios y el costo de {@code p} (para listar los demás cambios). */
    private static DatosProducto conSusPrecios(DatosProducto d, Producto p) {
        return new DatosProducto(d.codigoBarras(), d.nombre(), d.categoriaId(), d.proveedorId(), d.unidad(),
                p.precioCentavos(), p.costoCentavos(), d.stockMinimo(), d.esAlcohol(), p.mayoreoCentavos());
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
        if (!Objects.equals(antes.mayoreoCentavos(), ahora.mayoreoCentavos())) {
            cambios.add("mayoreo " + mayoreo(antes.mayoreoCentavos()) + " → " + mayoreo(ahora.mayoreoCentavos()));
        }
        if (antes.stockMinimo() != ahora.stockMinimo()) {
            cambios.add("stock mínimo");
        }
        if (antes.esAlcohol() != ahora.esAlcohol()) {
            cambios.add(ahora.esAlcohol() ? "ahora es bebida alcohólica" : "ya no es bebida alcohólica");
        }
        return cambios;
    }

    private static String mayoreo(Long centavos) {
        return centavos == null ? "sin precio" : Dinero.formato(centavos);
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
        if (d.codigoBarras() != null) {
            exigirQueNoSeaDePaquete(paquetes, productos, d.codigoBarras(), null);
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

    /** Un código es de un solo artículo: tampoco puede ser el de un paquete. @param propio el paquete que se edita, o null */
    static void exigirQueNoSeaDePaquete(PaqueteDAO paquetes, ProductoDAO productos, String codigo, Long propio) {
        paquetes.buscarPorCodigo(codigo).filter(k -> propio == null || k.id() != propio).ifPresent(k -> {
            throw new ValidacionException("El código " + codigo + " ya es de «" + k.nombre() + "» de «"
                    + productos.buscarPorId(k.productoId()).map(Producto::nombre).orElse("otro producto") + "».");
        });
    }

    /** El código sin espacios a los lados, o null si está vacío. */
    static String limpiarCodigo(String capturado) {
        String codigo = capturado == null ? "" : capturado.trim();
        if (!codigo.isEmpty() && !CODIGO.matcher(codigo).matches()) {
            throw new ValidacionException("El código puede tener hasta " + MAX_CODIGO
                    + " letras o números, sin espacios. Si no tiene, déjalo vacío.");
        }
        return codigo.isEmpty() ? null : codigo;
    }

    private static String limpiarNombre(String capturado) {
        return capturado == null ? "" : capturado.trim().replaceAll("\\s+", " ");
    }

    /** Limpia y valida lo capturado; devuelve los datos listos para guardar. */
    static DatosProducto normalizar(DatosProducto d) {
        if (d == null) {
            throw new ValidacionException("Faltan los datos del producto.");
        }
        String nombre = limpiarNombre(d.nombre());
        if (nombre.isEmpty()) {
            throw new ValidacionException("Escribe el nombre del producto.");
        }
        if (nombre.length() > MAX_NOMBRE) {
            throw new ValidacionException("El nombre puede tener hasta " + MAX_NOMBRE + " letras.");
        }
        if (PARECE_CODIGO.matcher(nombre).matches()) {
            throw new ValidacionException("«" + nombre + "» parece un código de barras, no un nombre. Escribe cómo se llama "
                    + "el producto.");
        }
        String codigo = limpiarCodigo(d.codigoBarras());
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
        if (d.mayoreoCentavos() != null && d.mayoreoCentavos() <= 0) {
            throw new ValidacionException("El precio de mayoreo debe ser mayor a $0.00. Si no tiene, déjalo vacío.");
        }
        if (d.mayoreoCentavos() != null && d.mayoreoCentavos() >= d.precioCentavos()) {
            throw new ValidacionException("El precio de mayoreo (" + Dinero.formato(d.mayoreoCentavos())
                    + ") debe ser menor que el normal (" + Dinero.formato(d.precioCentavos()) + ").");
        }
        validarCantidad(d.stockMinimo(), d.unidad(), "El stock mínimo", true);
        return new DatosProducto(codigo, nombre, d.categoriaId(), d.proveedorId(), d.unidad(),
                d.precioCentavos(), d.costoCentavos(), d.stockMinimo(), d.esAlcohol(), d.mayoreoCentavos());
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

    /** "12 pza" o "4.500 kg" (para la bitácora: sin la unidad, "12" no dice de qué). */
    private static String conUnidad(Unidad unidad, long milesimas) {
        return unidad.formato(milesimas) + (unidad == Unidad.PIEZA ? " " + unidad.abreviatura() : "");
    }

    static String nombreUnidad(Unidad unidad) {
        return unidad == Unidad.PIEZA ? "pieza" : "kilo";
    }
}
