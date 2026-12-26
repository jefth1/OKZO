package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.dao.CategoriaDAO;
import com.pos.core.dao.ProductoDAO;
import com.pos.core.db.ConexionBD;
import com.pos.core.firebird.LectorFirebird;
import com.pos.core.model.Evento;
import com.pos.core.model.Inventario.Categoria;
import com.pos.core.model.Inventario.DatosProducto;
import com.pos.core.model.Inventario.FiltroProductos;
import com.pos.core.model.Producto;
import com.pos.core.model.Unidad;
import com.pos.core.model.Usuario;
import com.pos.core.util.Codigos;
import com.pos.core.util.Dinero;
import com.pos.core.util.Fechas;
import com.pos.core.util.Textos;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

/**
 * Importar inventario desde Excel con la plantilla de OKZO. Cada renglón es un producto: si ya existe (por
 * código de barras o, sin código, por nombre) se le suma la cantidad como <b>entrada</b> (con su costo, si
 * viene); si no existe, se <b>da de alta</b> con esa existencia inicial. El precio de un producto existente
 * no se cambia desde aquí.
 *
 * <p>También lee el catálogo de «Abarrotes Punto de Venta» (pdvdata.fdb, {@link CatalogoAbarrotes}): da de alta lo que
 * falta y no toca lo que ya existe, así se puede repetir sin duplicar existencias.
 *
 * <p>Se usa en dos pasos: {@link #analizar} (vista previa: no guarda nada) e {@link #importar} (todo o nada).
 * Los dos corren exactamente lo mismo: los servicios de siempre (mismas validaciones, permisos y bitácora),
 * con un punto de guardado por renglón para anotar su error sin afectar a los demás. La vista previa revierte
 * todo al final; la importación confirma solo si ningún renglón tuvo error.
 */
public class ImportacionService {

    /** Archivo de hasta 5 MB y 5,000 renglones: de sobra para una tienda, y nunca un archivo que trabe la app. */
    public static final long MAX_BYTES = 5L * 1024 * 1024;
    public static final int MAX_RENGLONES = 5_000;
    /** Columnas de la plantilla, en orden. */
    public static final List<String> COLUMNAS = List.of("Código de barras", "Nombre", "Categoría", "Unidad",
            "Precio", "Costo", "Stock mínimo", "Cantidad que entra", "Alcohol");
    private static final String NOTA = "Importación desde Excel";
    /** Celda con un error de Excel (#N/A, #¡VALOR!…): nunca se lee como vacía (un vacío en «Alcohol» sería «No»). */
    private static final String ERROR_EXCEL = "#ERROR-DE-EXCEL#";

    /** Qué pasará (o pasó) con un renglón. */
    public enum Accion {
        NUEVO("Nuevo"), ENTRADA("Entrada"), SIN_CAMBIO("Sin cambios"),
        /** De otro punto de venta: OKZO no lo acepta y ese archivo no se puede corregir. Lo demás sí se importa. */
        OMITIDO("No se importa"), ERROR("Error");

        private final String etiqueta;

        Accion(String etiqueta) {
            this.etiqueta = etiqueta;
        }

        public String etiqueta() {
            return etiqueta;
        }
    }

    /**
     * Un renglón del archivo: número de fila de Excel (desde 2), producto, acción y explicación.
     *
     * @param productoId a qué producto existente va (entrada o sin cambios); null en altas y errores
     * @param unidad     en qué unidad se cuenta la cantidad (la del producto); null en errores
     * @param costoPrevio costo del producto que vio la vista previa (entradas); al confirmar debe seguir igual
     */
    public record Renglon(int fila, String codigo, String nombre, Accion accion, String detalle, Long productoId,
                          Unidad unidad, Long costoPrevio) {
    }

    /**
     * Resultado de leer el archivo.
     *
     * @param huella SHA-256 del archivo: {@link #importar} exige el mismo (si se editó después de la vista
     *               previa, hay que volver a cargarlo)
     * @param deOtroPunto    viene de otro punto de venta y no de la plantilla de Excel
     * @param conExistencias si de ese otro punto de venta también se traen las existencias
     * @param aviso          lo que conviene saber de todo el archivo, o vacío
     * @param repetido       cuándo se importó ya este mismo archivo («24/12/2026 18:30»), o null
     */
    public record Analisis(String archivo, String huella, List<Renglon> renglones, boolean deOtroPunto,
                           boolean conExistencias, String aviso, String repetido) {

        public Analisis {
            renglones = List.copyOf(renglones);
        }

        public long cuantos(Accion a) {
            return renglones.stream().filter(r -> r.accion() == a).count();
        }

        /** Hay algo que importar y ningún error. */
        public boolean sePuedeImportar() {
            return cuantos(Accion.ERROR) == 0 && cuantos(Accion.NUEVO) + cuantos(Accion.ENTRADA) > 0;
        }

        /** Importarlo otra vez sumaría la misma mercancía. */
        public boolean duplicaria() {
            return repetido != null && cuantos(Accion.ENTRADA) > 0;
        }
    }

    private final ConexionBD bd;
    private final ProductoDAO productosDAO;
    private final CategoriaDAO categoriasDAO;
    private final ProductoService productos;
    private final InventarioService inventario;
    private final CategoriaService categorias;
    private final Permisos permisos;
    private final BitacoraDAO bitacora;

    public ImportacionService(ConexionBD bd, ProductoDAO productosDAO, CategoriaDAO categoriasDAO,
                              ProductoService productos, InventarioService inventario, CategoriaService categorias,
                              Permisos permisos, BitacoraDAO bitacora) {
        this.bd = bd;
        this.productosDAO = productosDAO;
        this.categoriasDAO = categoriasDAO;
        this.productos = productos;
        this.inventario = inventario;
        this.categorias = categorias;
        this.permisos = permisos;
        this.bitacora = bitacora;
    }

    // ---------- Plantilla ----------

    /** Plantilla vacía con sus columnas y una hoja de instrucciones con un ejemplo. @return dónde quedó */
    public Path plantilla(com.pos.core.util.LibroExcel.Destino destino) {
        permisos.exigirJefe();
        return ExcelService.escribirSinDatos(destino, libro -> {
            libro.hoja("Inventario", COLUMNAS.toArray(String[]::new)).columnaDeTexto(0);
            libro.hoja("Instrucciones", "Columna", "Qué escribir");
            libro.fila("Código de barras", "Opcional. Si ya existe un producto con ese código, se le suma la cantidad.");
            libro.fila("Nombre", "Obligatorio. Sin código, se busca el producto por su nombre (sin importar acentos).");
            libro.fila("Categoría", "Opcional. Si no existe, se crea.");
            libro.fila("Unidad", "Pieza o Kg. Obligatoria para un producto nuevo.");
            libro.fila("Precio", "Precio de venta, p. ej. 29.50. Obligatorio para un producto nuevo; no cambia el de uno existente.");
            libro.fila("Costo", "Opcional. A cuánto lo compraste (pasa a ser su costo).");
            libro.fila("Stock mínimo", "Opcional, solo para productos nuevos.");
            libro.fila("Cantidad que entra", "Piezas enteras o kg con hasta 3 decimales (0.350). Vacío o 0: no suma nada.");
            libro.fila("Alcohol", "Sí o No (vacío = No). Solo para productos nuevos.");
            libro.fila("Ejemplo", "7501000000011 | Leche entera 1 L | Lácteos | Pieza | 29.50 | 22.00 | 6 | 24 | No");
        });
    }

    // ---------- Vista previa e importación ----------

    /** Lee el archivo y dice qué pasará con cada renglón. <b>No guarda nada.</b> */
    public Analisis analizar(Path archivo) {
        return analizar(archivo, true);
    }

    /** @param conExistencias en un archivo de otro punto de venta, traer también cuánto había de cada producto */
    public Analisis analizar(Path archivo, boolean conExistencias) {
        permisos.exigirJefe();
        Contenido leido = contenido(archivo, conExistencias);
        List<Fila> filas = leido.filas();
        try {
            bd.enTransaccion(c -> {
                permisos.exigirJefe();
                throw new Simulacro(procesar(c, filas));
            });
            throw new IllegalStateException("La vista previa nunca confirma");
        } catch (Simulacro s) {
            return new Analisis(archivo.getFileName().toString(), leido.huella(), s.renglones, leido.deOtroPunto(),
                    conExistencias, leido.aviso(), importadoEl(leido.huella()));
        }
    }

    /** La bitácora guarda la huella de lo que se importa: el mismo archivo se reconoce aunque cambie de nombre. */
    private String importadoEl(String huella) {
        return bitacora.desde(Evento.IMPORTACION_INVENTARIO, 0).stream().filter(r -> r.detalle().endsWith(marca(huella)))
                .reduce((antes, despues) -> despues).map(r -> Fechas.diaYHora(r.fecha())).orElse(null);
    }

    private static String marca(String huella) {
        return " · huella " + huella.substring(0, 16);
    }

    /**
     * Importa el archivo de la vista previa: todo o nada.
     *
     * @param vista la vista previa que aprobó el jefe
     * @return los renglones como quedaron
     * @throws ValidacionException si el archivo cambió o, al volver a revisarlo, algún renglón tiene error o va
     *                             a otro destino que el aprobado (otro producto, o alta en vez de entrada)
     */
    public Analisis importar(Path archivo, Analisis vista) {
        Contenido leido = contenido(archivo, vista.conExistencias());
        String huella = leido.huella();
        if (!huella.equals(vista.huella())) {
            throw new ValidacionException("El archivo cambió desde la vista previa. Vuelve a cargarlo para revisarlo.");
        }
        List<Fila> filas = leido.filas();
        List<Renglon> renglones = bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            List<Renglon> r = procesar(c, filas);
            long errores = r.stream().filter(x -> x.accion() == Accion.ERROR).count();
            if (errores > 0) {
                // El inventario cambió desde la vista previa (otra ventana): no se guarda nada
                throw new ValidacionException("No se importó nada: " + errores + (errores == 1 ? " renglón tiene" : " renglones tienen")
                        + " error al volver a revisarlos (el inventario cambió desde la vista previa).");
            }
            // Cada fila debe hacer lo mismo y al mismo producto que en la vista aprobada
            for (int i = 0; i < r.size(); i++) {
                Renglon ahora = r.get(i);
                Renglon antes = i < vista.renglones().size() ? vista.renglones().get(i) : null;
                if (antes == null || antes.fila() != ahora.fila() || antes.accion() != ahora.accion()
                        || !java.util.Objects.equals(antes.productoId(), ahora.productoId())
                        || antes.unidad() != ahora.unidad() // 5 piezas aprobadas nunca se vuelven 5 kg
                        || !java.util.Objects.equals(antes.costoPrevio(), ahora.costoPrevio())) { // ni otro "costo antes"
                    throw new ValidacionException("No se importó nada: el inventario cambió desde la vista previa (fila "
                            + ahora.fila() + ": ahora sería «" + ahora.accion().etiqueta() + "» para «" + ahora.nombre() + "»).");
                }
            }
            long nuevos = r.stream().filter(x -> x.accion() == Accion.NUEVO).count();
            long entradas = r.stream().filter(x -> x.accion() == Accion.ENTRADA).count();
            if (nuevos + entradas == 0) {
                throw new ValidacionException("El archivo no trae nada que importar.");
            }
            bitacora.registrar(jefe.id(), Evento.IMPORTACION_INVENTARIO, archivo.getFileName() + ": " + nuevos
                    + " productos nuevos, " + entradas + " entradas" + marca(huella));
            return r;
        });
        return new Analisis(archivo.getFileName().toString(), huella, renglones, vista.deOtroPunto(),
                vista.conExistencias(), vista.aviso(), vista.repetido());
    }

    /** Para que la vista previa revierta todo llevándose el resultado. */
    private static final class Simulacro extends RuntimeException {

        private final transient List<Renglon> renglones;

        Simulacro(List<Renglon> renglones) {
            super(null, null, false, false);
            this.renglones = renglones;
        }
    }

    // ---------- Cada renglón ----------

    /**
     * Una fila leída del archivo, con sus celdas como texto.
     *
     * @param nota        lo que se le acomodó al leerla, o vacío
     * @param motivo      por qué no se importa, o null
     * @param mayoreo     precio de mayoreo en centavos, o null
     * @param deOtroPunto viene de otro punto de venta: solo da de alta lo que no existe
     */
    record Fila(int numero, Map<String, String> celdas, String nota, String motivo, Long mayoreo, boolean deOtroPunto) {

        Fila(int numero, Map<String, String> celdas) {
            this(numero, celdas, "", null, null, false);
        }

        String valor(String columna) {
            String v = celdas.get(columna);
            return v == null ? "" : v.trim();
        }
    }

    private List<Renglon> procesar(Connection c, List<Fila> filas) throws SQLException {
        // Índices de lo que ya existe; se actualizan con lo que se va creando (dos renglones del mismo producto)
        Map<String, Producto> porCodigo = new HashMap<>();
        Map<String, Producto> porNombre = new HashMap<>();
        java.util.Set<String> repetidos = new java.util.HashSet<>();
        for (Producto p : productosDAO.listar(new FiltroProductos("", null, true, false))) {
            indexar(p, porCodigo, porNombre, repetidos);
        }
        Map<String, Long> categoriasPorNombre = new HashMap<>();
        for (Categoria cat : categoriasDAO.listar(true)) {
            categoriasPorNombre.put(Textos.normalizar(cat.nombre()), cat.id());
        }
        List<Renglon> renglones = new ArrayList<>();
        for (Fila f : filas) {
            Savepoint punto = c.setSavepoint();
            try {
                Renglon r = renglon(f, porCodigo, porNombre, repetidos, categoriasPorNombre);
                c.releaseSavepoint(punto);
                renglones.add(r);
            } catch (ValidacionException | IllegalArgumentException e) {
                c.rollback(punto); // solo este renglón: los anteriores siguen
                // Lo que se haya creado en este renglón (una categoría) se deshizo: se vuelve a leer
                categoriasPorNombre.clear();
                for (Categoria cat : categoriasDAO.listar(true)) {
                    categoriasPorNombre.put(Textos.normalizar(cat.nombre()), cat.id());
                }
                String nombre = ERROR_EXCEL.equals(f.valor("Nombre")) ? "(celda con error)" : f.valor("Nombre");
                String codigo = ERROR_EXCEL.equals(f.valor("Código de barras")) ? "" : f.valor("Código de barras");
                renglones.add(new Renglon(f.numero(), codigo, nombre, f.deOtroPunto() ? Accion.OMITIDO : Accion.ERROR,
                        e instanceof ValidacionException ? e.getMessage() : "Revisa este renglón: " + e.getMessage(), null, null, null));
            }
        }
        return renglones;
    }

    /** Índices por código y por nombre; un nombre que ya tenía OTRO producto queda como repetido. */
    private static void indexar(Producto p, Map<String, Producto> porCodigo, Map<String, Producto> porNombre,
                                java.util.Set<String> repetidos) {
        if (p.codigoBarras() != null && !p.codigoBarras().isBlank()) {
            porCodigo.put(Codigos.sinCeros(p.codigoBarras()), p);
        }
        String clave = Textos.normalizar(p.nombre());
        Producto previo = porNombre.putIfAbsent(clave, p);
        if (previo != null && previo.id() != p.id()) {
            repetidos.add(clave);
        } else if (previo != null) {
            porNombre.put(clave, p); // el mismo producto, actualizado
        }
    }

    private Renglon renglon(Fila f, Map<String, Producto> porCodigo, Map<String, Producto> porNombre,
                            java.util.Set<String> repetidos, Map<String, Long> categoriasPorNombre) {
        for (Map.Entry<String, String> celda : f.celdas().entrySet()) {
            if (ERROR_EXCEL.equals(celda.getValue())) {
                throw new ValidacionException("La columna «" + celda.getKey()
                        + "» tiene un error de Excel (#N/A, #¡VALOR!…): corrígela y vuelve a cargar el archivo.");
            }
        }
        String codigo = f.valor("Código de barras");
        String nombre = f.valor("Nombre");
        if (nombre.isEmpty()) {
            throw new ValidacionException("Falta el nombre del producto.");
        }
        if (f.motivo() != null) {
            throw new ValidacionException("No se importa: " + f.motivo() + ".");
        }
        if (!f.deOtroPunto() && codigo.isEmpty() && repetidos.contains(Textos.normalizar(nombre))) {
            // Sin código no se sabe a cuál de los productos con ese nombre sumarle: no se adivina
            throw new ValidacionException("Hay varios productos llamados «" + nombre + "»: escribe su código de barras "
                    + "(o renombra uno en Productos) para saber a cuál sumarle.");
        }
        Producto existente = !codigo.isEmpty() ? porCodigo.get(Codigos.sinCeros(codigo))
                : porNombre.get(Textos.normalizar(nombre));
        Unidad unidad = unidad(f.valor("Unidad"));
        String textoCantidad = f.valor("Cantidad que entra");
        String textoCosto = f.valor("Costo");
        Long costo = textoCosto.isEmpty() ? null : dinero(textoCosto, "El costo");
        // Un costo de 0 es "no se sabe" (como en Entradas): no cambia el costo del producto
        boolean costoCero = costo != null && costo == 0;
        if (costoCero) {
            costo = null;
        }

        if (existente != null && f.deOtroPunto()) {
            return new Renglon(f.numero(), codigo, existente.nombre(), Accion.SIN_CAMBIO,
                    "Ya está en OKZO: se queda como lo tienes, con su precio y su existencia." + notaNombre(nombre, existente),
                    existente.id(), existente.unidad(), null);
        }
        if (existente != null) {
            if (!existente.activo()) {
                throw new ValidacionException("«" + existente.nombre() + "» está desactivado: reactívalo en Productos o quítalo del archivo.");
            }
            if (existente.porAprobar()) {
                throw new ValidacionException("«" + existente.nombre() + "» está por aprobar: apruébalo en Productos "
                        + "(con lo que llegó) o quítalo del archivo.");
            }
            if (unidad != null && unidad != existente.unidad()) {
                throw new ValidacionException("«" + existente.nombre() + "» se vende por " + existente.unidad().etiqueta()
                        + " y el archivo dice " + unidad.etiqueta() + ".");
            }
            long cantidad = textoCantidad.isEmpty() ? 0 : cantidad(textoCantidad, existente.unidad());
            String precio = f.valor("Precio");
            String notaPrecio = !precio.isEmpty() && dinero(precio, "El precio") != existente.precioCentavos()
                    ? " El precio no se cambia (sigue en " + Dinero.formato(existente.precioCentavos()) + ")." : "";
            if (cantidad == 0) {
                return new Renglon(f.numero(), codigo, existente.nombre(), Accion.SIN_CAMBIO,
                        "Ya existe y no trae cantidad: no se hace nada." + notaPrecio + notaNombre(nombre, existente),
                        existente.id(), existente.unidad(), null); // sin entrada: su costo no importa
            }
            var cambio = inventario.entrada(existente.id(), existente.unidad(), cantidad, costo, null, NOTA);
            Producto actualizado = productos.buscar(existente.id());
            indexar(actualizado, porCodigo, porNombre, repetidos);
            String notaCosto = costo != null && costo != existente.costoCentavos()
                    ? " Costo: " + Dinero.formato(existente.costoCentavos()) + " → " + Dinero.formato(costo) + "."
                    : costoCero ? " Costo 0: se conserva el del producto (" + Dinero.formato(existente.costoCentavos()) + ")." : "";
            return new Renglon(f.numero(), codigo, existente.nombre(), Accion.ENTRADA,
                    "Suma " + existente.unidad().formato(cantidad) + " (queda en " + cambio.unidad().formato(cambio.despues()) + ")."
                            + notaCosto + notaPrecio + notaNombre(nombre, existente), existente.id(), existente.unidad(),
                    existente.costoCentavos());
        }

        // Producto nuevo
        if (unidad == null) {
            throw new ValidacionException("Producto nuevo: escribe la unidad (Pieza o Kg).");
        }
        String precio = f.valor("Precio");
        if (precio.isEmpty()) {
            throw new ValidacionException("Producto nuevo: escribe el precio de venta.");
        }
        long cantidad = textoCantidad.isEmpty() ? 0 : cantidad(textoCantidad, unidad);
        String minimo = f.valor("Stock mínimo");
        String nombreCategoria = f.valor("Categoría");
        String notaCategoria = "";
        Long categoriaId = null;
        if (!nombreCategoria.isEmpty()) {
            categoriaId = categoriasPorNombre.get(Textos.normalizar(nombreCategoria));
            if (categoriaId == null) {
                categoriaId = categorias.crear(nombreCategoria).id();
                categoriasPorNombre.put(Textos.normalizar(nombreCategoria), categoriaId);
                notaCategoria = " Categoría nueva «" + nombreCategoria + "».";
            }
        }
        Producto creado = productos.crear(new DatosProducto(codigo.isEmpty() ? null : codigo, nombre, categoriaId, null,
                unidad, dinero(precio, "El precio"), costo == null ? 0 : costo,
                minimo.isEmpty() ? 0 : cantidad(minimo, unidad), alcohol(f.valor("Alcohol")), f.mayoreo()), cantidad);
        indexar(creado, porCodigo, porNombre, repetidos);
        return new Renglon(f.numero(), codigo, creado.nombre(), Accion.NUEVO,
                "A " + Dinero.formato(creado.precioCentavos()) + " por " + unidad.abreviatura()
                        + (cantidad > 0 ? ", con " + unidad.formato(cantidad) + " en existencia." : ", sin existencia.")
                        + (creado.costoCentavos() > 0 ? " Costo: " + Dinero.formato(creado.costoCentavos()) + "." : " Sin costo.")
                        + " Alcohol: " + (creado.esAlcohol() ? "Sí." : "No.") + notaCategoria
                        + (codigo.isEmpty() ? "" : " Código " + codigo + ".")
                        + (f.mayoreo() == null ? "" : " Mayoreo: " + Dinero.formato(f.mayoreo()) + ".")
                        + (f.nota().isEmpty() ? "" : " " + f.nota()), null, unidad, null);
    }

    /** Si el archivo nombra distinto al producto encontrado por su código, se dice (y se muestra el código leído). */
    private static String notaNombre(String nombreArchivo, Producto existente) {
        if (Textos.normalizar(nombreArchivo).equals(Textos.normalizar(existente.nombre()))) {
            return "";
        }
        return " Ojo: el código " + existente.codigoBarras() + " es de «" + existente.nombre() + "»; en el archivo dice «"
                + nombreArchivo + "».";
    }

    // ---------- Lectura de valores ----------

    private static Unidad unidad(String texto) {
        String t = Textos.normalizar(texto);
        if (t.isEmpty()) {
            return null;
        }
        return switch (t) {
            case "pieza", "piezas", "pza", "pz" -> Unidad.PIEZA;
            case "kg", "kilo", "kilos", "kilogramo", "kilogramos", "granel" -> Unidad.KG;
            default -> throw new ValidacionException("Unidad «" + texto + "»: escribe Pieza o Kg.");
        };
    }

    private static long dinero(String texto, String que) {
        try {
            long centavos = Dinero.aCentavos(texto);
            if (centavos < 0 || centavos > ProductoService.MAX_PRECIO_CENTAVOS) {
                throw new IllegalArgumentException("fuera de rango");
            }
            return centavos;
        } catch (IllegalArgumentException e) {
            throw new ValidacionException(que + " «" + texto + "» no es válido: escríbelo como 29.50.");
        }
    }

    private static long cantidad(String texto, Unidad unidad) {
        try {
            return unidad.leer(texto);
        } catch (IllegalArgumentException e) {
            throw new ValidacionException("Cantidad «" + texto + "»: " + (unidad == Unidad.PIEZA
                    ? "en piezas va sin decimales (p. ej. 12)." : "en kg, hasta 3 decimales (p. ej. 0.350)."));
        }
    }

    private static boolean alcohol(String texto) {
        String t = Textos.normalizar(texto);
        return switch (t) {
            case "", "no", "n", "0", "false" -> false;
            case "si", "s", "x", "1", "true" -> true;
            default -> throw new ValidacionException("Alcohol «" + texto + "»: escribe Sí o No.");
        };
    }

    // ---------- Archivo ----------

    /** Lo que trae el archivo, sea la plantilla de Excel o la base de otro punto de venta. */
    private record Contenido(String huella, List<Fila> filas, boolean deOtroPunto, String aviso) {
    }

    private static Contenido contenido(Path archivo, boolean conExistencias) {
        if (esFirebird(archivo)) {
            String huella = huella(archivo);
            CatalogoAbarrotes.Leido leido = CatalogoAbarrotes.leer(archivo, conExistencias);
            return new Contenido(huella, leido.filas(), true, leido.aviso());
        }
        byte[] bytes = leer(archivo);
        List<String> sinUsar = new ArrayList<>();
        List<Fila> filas = filas(bytes, sinUsar);
        return new Contenido(huella(bytes), filas, false, sinUsar.isEmpty() ? "" : "No se importa"
                + (sinUsar.size() == 1 ? " la columna " : "n las columnas ") + String.join(", ", sinUsar)
                + ". Lo que llegó se escribe en «Cantidad que entra».");
    }

    /** Se reconoce por lo que trae dentro, no por su nombre. */
    private static boolean esFirebird(Path archivo) {
        try (InputStream in = Files.newInputStream(archivo)) {
            return LectorFirebird.esFirebird(in.readNBytes(32));
        } catch (IOException e) {
            throw new ValidacionException("No se pudo leer el archivo. Revisa que exista y que no esté abierto en otro programa.");
        }
    }

    /** Sin cargarlo entero en memoria: una base puede pesar mucho más que un Excel. */
    private static String huella(Path archivo) {
        try (InputStream in = Files.newInputStream(archivo)) {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            byte[] parte = new byte[1 << 16];
            for (int n = in.read(parte); n >= 0; n = in.read(parte)) {
                d.update(parte, 0, n);
            }
            return HexFormat.of().formatHex(d.digest());
        } catch (IOException e) {
            throw new ValidacionException("No se pudo leer el archivo. Revisa que exista y que no esté abierto en otro programa.");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] leer(Path archivo) {
        try {
            if (Files.size(archivo) > MAX_BYTES) {
                throw new ValidacionException("El archivo pasa de 5 MB. Divide el inventario en varios archivos.");
            }
            return Files.readAllBytes(archivo);
        } catch (IOException e) {
            throw new ValidacionException("No se pudo leer el archivo. Revisa que exista y que no esté abierto en otro programa.");
        }
    }

    private static String huella(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Las filas con datos de la primera hoja; las columnas se reconocen por su encabezado (sin importar acentos).
     *
     * @param sinUsar aquí se anotan las columnas que no son de la plantilla: nadie debe creer que se importaron
     */
    private static List<Fila> filas(byte[] bytes, List<String> sinUsar) {
        try (Workbook libro = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            Sheet hoja = libro.getSheetAt(0);
            Row encabezados = hoja.getRow(hoja.getFirstRowNum());
            if (encabezados == null) {
                throw new ValidacionException("El archivo está vacío. Usa la plantilla de OKZO (botón «Descargar plantilla»).");
            }
            DataFormatter formato = new DataFormatter();
            Map<Integer, String> columnas = new HashMap<>();
            for (Cell c : encabezados) {
                String titulo = Textos.normalizar(formato.formatCellValue(c));
                for (String nombre : COLUMNAS) {
                    if (Textos.normalizar(nombre).equals(titulo)) {
                        if (columnas.containsValue(nombre)) {
                            // Dos «Alcohol»: una podría tapar a la otra con un vacío. No se adivina cuál vale
                            throw new ValidacionException("La columna «" + nombre + "» aparece dos veces en el archivo: deja solo una.");
                        }
                        columnas.put(c.getColumnIndex(), nombre);
                    }
                }
                if (!titulo.isBlank() && !columnas.containsKey(c.getColumnIndex())) {
                    sinUsar.add("«" + formato.formatCellValue(c).trim() + "»");
                }
            }
            if (!columnas.containsValue("Nombre")) {
                throw new ValidacionException("No es la plantilla de OKZO: falta la columna «Nombre». Usa «Descargar plantilla».");
            }
            List<Fila> filas = new ArrayList<>();
            for (int i = encabezados.getRowNum() + 1; i <= hoja.getLastRowNum(); i++) {
                Row r = hoja.getRow(i);
                if (r == null) {
                    continue;
                }
                Map<String, String> celdas = new HashMap<>();
                columnas.forEach((indice, nombre) -> celdas.put(nombre, "Código de barras".equals(nombre)
                        ? codigo(r.getCell(indice), formato) : texto(r.getCell(indice), formato)));
                if (celdas.values().stream().allMatch(String::isBlank)) {
                    continue; // renglón vacío
                }
                if (filas.size() == MAX_RENGLONES) {
                    throw new ValidacionException("El archivo pasa de " + MAX_RENGLONES + " renglones. Divídelo en varios archivos.");
                }
                filas.add(new Fila(i + 1, celdas));
            }
            if (filas.isEmpty()) {
                throw new ValidacionException("El archivo no trae renglones con productos.");
            }
            return filas;
        } catch (IOException | RuntimeException e) {
            if (e instanceof ValidacionException v) {
                throw v;
            }
            throw new ValidacionException("No se pudo leer como Excel (.xlsx). Guárdalo como «Libro de Excel» y vuelve a intentar.");
        }
    }

    /**
     * Código de barras: si es número, se respeta lo que Excel muestra cuando trae ceros a la izquierda por formato
     * ("00123"); si Excel lo muestra en notación científica, se usa el número completo (7501000000011). Así un
     * código nunca se busca recortado.
     */
    private static String codigo(Cell c, DataFormatter formato) {
        String crudo = texto(c, formato);
        if (c == null || ERROR_EXCEL.equals(crudo)) {
            return crudo;
        }
        CellType tipo = c.getCellType() == CellType.FORMULA ? c.getCachedFormulaResultType() : c.getCellType();
        if (tipo == CellType.NUMERIC) {
            // El formato de la celda aplicado al número guardado (también el resultado de una fórmula)
            String mostrado = formato.formatRawCellContents(c.getNumericCellValue(), c.getCellStyle().getDataFormat(),
                    c.getCellStyle().getDataFormatString()).trim();
            if (mostrado.matches("\\d+") && mostrado.length() > crudo.length() && crudo.matches("\\d+")
                    && new BigDecimal(mostrado).compareTo(new BigDecimal(crudo)) == 0) {
                return mostrado; // "00123" o "00000": los ceros son parte del código
            }
        }
        return crudo;
    }

    /** Valor de la celda como texto; los números sin notación científica ni ".0" (un código no se vuelve 7.5E+12). */
    private static String texto(Cell c, DataFormatter formato) {
        if (c == null) {
            return "";
        }
        CellType tipo = c.getCellType() == CellType.FORMULA ? c.getCachedFormulaResultType() : c.getCellType();
        if (tipo == CellType.ERROR) {
            return ERROR_EXCEL;
        }
        if (tipo == CellType.NUMERIC && !org.apache.poi.ss.usermodel.DateUtil.isCellDateFormatted(c)) {
            BigDecimal numero = BigDecimal.valueOf(c.getNumericCellValue()).stripTrailingZeros();
            return numero.scale() < 0 ? numero.setScale(0).toPlainString() : numero.toPlainString();
        }
        if (tipo == CellType.BOOLEAN) {
            return c.getBooleanCellValue() ? "Sí" : "No";
        }
        if (tipo == CellType.STRING) {
            return c.getStringCellValue().trim();
        }
        return c.getCellType() == CellType.FORMULA ? "" : formato.formatCellValue(c).trim();
    }
}
