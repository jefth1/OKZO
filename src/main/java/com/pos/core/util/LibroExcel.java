package com.pos.core.util;

import com.pos.core.model.Unidad;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Libro de Excel (.xlsx) para las exportaciones del jefe: cada hoja con encabezados en negritas, fijos y con
 * filtro; dinero con formato de pesos, cantidades con sus decimales y fechas como fechas de Excel (se pueden
 * ordenar y filtrar). Los textos siempre se guardan como texto: un nombre que empiece con "=" nunca se vuelve
 * fórmula.
 *
 * <p>Uso: {@code hoja(...)}, luego {@code fila(...)} por renglón y al final {@link #guardar(Path)}.
 */
public final class LibroExcel implements AutoCloseable {

    /** Dinero en centavos (se escribe en pesos con formato "$#,##0.00"). */
    public record Pesos(long centavos) {
    }

    /** Cantidad en milésimas: pieza sin decimales, kg con tres. */
    public record Cantidad(long milesimas, Unidad unidad) {
    }

    /** Fecha y hora guardada como "yyyy-MM-dd HH:mm:ss" (se escribe como fecha de Excel). */
    public record Momento(String marca) {
    }

    private static final DateTimeFormatter MARCA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final XSSFWorkbook libro = new XSSFWorkbook();
    private final CellStyle encabezado;
    private final CellStyle pesos;
    private final CellStyle piezas;
    private final CellStyle kilos;
    private final CellStyle fecha;
    private final CellStyle texto;
    private Sheet hoja;
    private int columnas;
    private int[] anchos;

    public LibroExcel() {
        Font negritas = libro.createFont();
        negritas.setBold(true);
        encabezado = libro.createCellStyle();
        encabezado.setFont(negritas);
        pesos = estilo("\"$\"#,##0.00");
        piezas = estilo("#,##0");
        kilos = estilo("#,##0.000");
        fecha = estilo("dd/mm/yyyy hh:mm");
        texto = estilo("@");
    }

    private CellStyle estilo(String formato) {
        CellStyle s = libro.createCellStyle();
        s.setDataFormat(libro.createDataFormat().getFormat(formato));
        return s;
    }

    /** Empieza una hoja nueva con sus encabezados. */
    public LibroExcel hoja(String nombre, String... encabezados) {
        terminarHoja();
        hoja = libro.createSheet(nombre);
        columnas = encabezados.length;
        anchos = new int[columnas];
        Row r = hoja.createRow(0);
        for (int i = 0; i < columnas; i++) {
            Cell c = r.createCell(i);
            c.setCellValue(encabezados[i]);
            c.setCellStyle(encabezado);
            anchos[i] = encabezados[i].length();
        }
        hoja.createFreezePane(0, 1);
        return this;
    }

    /**
     * Agrega un renglón. Valores: {@link String}, {@link Number} (entero), {@link Boolean} ("Sí"/"No"),
     * {@link Pesos}, {@link Cantidad}, {@link Momento} o null (celda vacía).
     */
    public LibroExcel fila(Object... valores) {
        Row r = hoja.createRow(hoja.getLastRowNum() + 1);
        for (int i = 0; i < valores.length && i < columnas; i++) {
            Object v = valores[i];
            if (v == null) {
                continue;
            }
            Cell c = r.createCell(i);
            int largo;
            switch (v) {
                case String s -> {
                    c.setCellValue(s); // texto literal: nunca fórmula
                    c.setCellStyle(texto);
                    largo = s.length();
                }
                case Boolean b -> {
                    c.setCellValue(b ? "Sí" : "No");
                    largo = 2;
                }
                case Pesos p -> {
                    c.setCellValue(BigDecimal.valueOf(p.centavos(), 2).doubleValue());
                    c.setCellStyle(pesos);
                    largo = Dinero.formato(p.centavos()).length() + 1;
                }
                case Cantidad q -> {
                    c.setCellValue(BigDecimal.valueOf(q.milesimas(), 3).doubleValue());
                    c.setCellStyle(q.unidad() == Unidad.KG ? kilos : piezas);
                    largo = 10;
                }
                case Momento m -> {
                    c.setCellValue(LocalDateTime.parse(m.marca(), MARCA));
                    c.setCellStyle(fecha);
                    largo = 16;
                }
                case Number n -> {
                    c.setCellValue(n.longValue());
                    largo = n.toString().length();
                }
                default -> throw new IllegalArgumentException("Tipo no soportado en Excel: " + v.getClass());
            }
            anchos[i] = Math.max(anchos[i], largo);
        }
        return this;
    }

    /** Da formato de texto a toda una columna (p. ej. códigos de barras en la plantilla: no se vuelven 7.5E+12). */
    public LibroExcel columnaDeTexto(int columna) {
        hoja.setDefaultColumnStyle(columna, texto);
        return this;
    }

    private void terminarHoja() {
        if (hoja == null) {
            return;
        }
        for (int i = 0; i < columnas; i++) {
            hoja.setColumnWidth(i, Math.min(60, anchos[i] + 3) * 256);
        }
        if (columnas > 0) {
            hoja.setAutoFilter(new CellRangeAddress(0, Math.max(0, hoja.getLastRowNum()), 0, columnas - 1));
        }
    }

    /**
     * Dónde publicar el libro.
     *
     * @param reemplazar true solo si el jefe confirmó ese nombre exacto (el diálogo del sistema ya preguntó si
     *                   reemplazarlo). Un nombre que armó OKZO (le agregó «.xlsx») nunca reemplaza: si existe,
     *                   se publica como «nombre (2).xlsx».
     */
    public record Destino(Path ruta, boolean reemplazar) {
    }

    /** Guarda el libro de una vez (reemplazando: solo pruebas y archivos que el jefe confirmó). */
    public void guardar(Path destino) throws IOException {
        guardar(new Destino(destino, true));
    }

    /** Guarda el libro de una vez: {@link #prepararTemporal} y {@link #publicar}. @return dónde quedó */
    public Path guardar(Destino destino) throws IOException {
        Path temporal = prepararTemporal(destino.ruta());
        try {
            return publicar(temporal, destino);
        } finally {
            Files.deleteIfExists(temporal);
        }
    }

    /**
     * Escribe el libro a un temporal privado en la carpeta del destino (aún no aparece con el nombre elegido).
     * Si la escritura falla, el temporal se borra. Quien llama lo publica con {@link #publicar} o lo borra.
     */
    public Path prepararTemporal(Path destino) throws IOException {
        terminarHoja();
        Path temporal = Files.createTempFile(destino.toAbsolutePath().getParent(), ".okzo-", ".xlsx.tmp");
        try (OutputStream salida = Files.newOutputStream(temporal)) {
            libro.write(salida);
        } catch (IOException | RuntimeException e) {
            Files.deleteIfExists(temporal); // nunca un temporal a medio escribir
            throw e;
        }
        return temporal;
    }

    /**
     * Publica el temporal con el nombre elegido de un solo paso (nunca queda un archivo cortado con ese nombre).
     *
     * @return dónde quedó (puede ser «nombre (2).xlsx» si el nombre no se podía reemplazar)
     */
    public static Path publicar(Path temporal, Destino destino) throws IOException {
        Path ruta = destino.ruta();
        if (destino.reemplazar()) {
            try {
                Files.move(temporal, ruta, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporal, ruta, StandardCopyOption.REPLACE_EXISTING);
            }
        } else {
            String nombre = ruta.getFileName().toString();
            String base = nombre.toLowerCase().endsWith(".xlsx") ? nombre.substring(0, nombre.length() - 5) : nombre;
            for (int n = 2; ; n++) {
                try {
                    publicarSinReemplazar(temporal, ruta);
                    break;
                } catch (java.nio.file.FileAlreadyExistsException ocupado) {
                    ruta = ruta.resolveSibling(base + " (" + n + ").xlsx");
                }
            }
        }
        try {
            // Ya publicado: como cualquier documento del jefe (el temporal nació solo para su dueño)
            Files.setPosixFilePermissions(ruta, java.nio.file.attribute.PosixFilePermissions.fromString("rw-r--r--"));
        } catch (UnsupportedOperationException | IOException sinPermisosPosix) {
            // Windows, memoria USB o carpeta de red: se quedan los permisos que dé ese disco
        }
        return ruta;
    }

    /**
     * Publica sin reemplazar, siempre con una operación que falla <b>de un solo paso</b> si el nombre ya existe:
     * un enlace duro al temporal; o, si el disco no admite enlaces (USB FAT, red), crear el archivo con CREATE_NEW
     * (exclusivo: nadie más puede tenerlo) y copiar ahí el libro. Nunca se pisa un archivo que apareció a la mitad.
     */
    public static void publicarSinReemplazar(Path temporal, Path ruta) throws IOException {
        boolean enlazado;
        try {
            Files.createLink(ruta, temporal);
            enlazado = true;
        } catch (java.nio.file.FileAlreadyExistsException ocupado) {
            throw ocupado;
        } catch (UnsupportedOperationException | IOException sinEnlaces) {
            enlazado = false;
        }
        if (!enlazado) {
            try (OutputStream salida = Files.newOutputStream(ruta, java.nio.file.StandardOpenOption.CREATE_NEW,
                    java.nio.file.StandardOpenOption.WRITE)) {
                Files.copy(temporal, salida);
            } catch (java.nio.file.FileAlreadyExistsException ocupado) {
                throw ocupado;
            } catch (IOException | RuntimeException e) {
                Files.deleteIfExists(ruta); // nuestro (CREATE_NEW): no queda a medias
                throw e;
            }
        }
        try {
            Files.deleteIfExists(temporal);
        } catch (IOException ignorada) {
            // el libro ya está publicado; un temporal oculto que quedó no afecta al jefe
        }
    }

    /** Pone permisos de documento normal (644) a un archivo ya publicado, si el disco los admite. */
    public static void permisosDeDocumento(Path ruta) {
        try {
            Files.setPosixFilePermissions(ruta, java.nio.file.attribute.PosixFilePermissions.fromString("rw-r--r--"));
        } catch (UnsupportedOperationException | IOException sinPermisosPosix) {
            // Windows, memoria USB o carpeta de red: se quedan los permisos que dé ese disco
        }
    }

    @Override
    public void close() throws IOException {
        libro.close();
    }
}
