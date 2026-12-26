package com.pos.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.CajaPrueba;
import com.pos.core.model.Caja.MetodoPago;
import com.pos.core.model.Caja.Pago;
import com.pos.core.model.Evento;
import com.pos.core.model.Inventario.FiltroProductos;
import com.pos.core.model.Producto;
import com.pos.core.service.ImportacionService.Accion;
import com.pos.core.service.ImportacionService.Analisis;
import com.pos.core.session.Sesion;
import com.pos.core.util.LibroExcel;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Exportar a Excel e importar inventario (Módulo 3, sección E2). */
class JefeExcelTest {

    @TempDir
    Path carpeta;

    private CajaPrueba caja;

    @BeforeEach
    void preparar() {
        caja = new CajaPrueba(carpeta);
        Sesion.iniciar(caja.jefe, null);
    }

    @AfterEach
    void cerrarSesion() {
        Sesion.cerrar();
    }

    /** Destino que el jefe confirmó (se puede reemplazar). */
    private static com.pos.core.util.LibroExcel.Destino d(Path p) {
        return new com.pos.core.util.LibroExcel.Destino(p, true);
    }

    @Test
    void siElCambioDeContrasenaSeConfirmaAntesDePublicarElExcelNoAparece() throws Exception {
        Sesion.iniciar(caja.jefe, null, caja.datos.usuarios.versionSesion(caja.jefe.id()));
        Path archivo = carpeta.resolve("productos.xlsx");
        java.util.concurrent.CountDownLatch candadoTomado = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.atomic.AtomicReference<Throwable> resultado = new java.util.concurrent.atomic.AtomicReference<>();
        Thread exportacion = new Thread(() -> {
            try {
                caja.excel.exportarProductos(d(archivo));
            } catch (Throwable t) {
                resultado.set(t);
            }
        });
        // La revocación toma su candado; la exportación anota «Iniciada» y se forma para publicar; entonces la
        // revocación se confirma y suelta el candado
        Thread revocacion = new Thread(() -> Permisos.revocando(caja.datos.bd, () -> {
            candadoTomado.countDown();
            JefeAdministracionTest.esperarHasta(() -> Permisos.esperandoCandado(exportacion),
                    "La exportación llega a publicar");
            caja.datos.usuarios.cambiarSecreto(caja.jefe.id(), Secretos.hashear("jamaica2027"));
            return null;
        }));
        revocacion.start();
        assertTrue(candadoTomado.await(5, java.util.concurrent.TimeUnit.SECONDS));
        exportacion.start();
        revocacion.join(10_000);
        exportacion.join(10_000);
        assertTrue(resultado.get() instanceof ValidacionException, String.valueOf(resultado.get()));
        assertTrue(resultado.get().getMessage().contains("dejó de valer"), resultado.get().getMessage());
        assertFalse(java.nio.file.Files.exists(archivo), "El archivo no aparece");
        try (var l = java.nio.file.Files.list(carpeta)) {
            assertTrue(l.noneMatch(f -> f.getFileName().toString().endsWith(".xlsx")), "Ni con otro nombre");
        }
        assertTrue(caja.datos.bitacora.ultimos(1).get(0).detalle().startsWith("Cancelada"),
                "Queda anotada como cancelada");
    }

    private Evento ultimoEvento() {
        return caja.datos.bitacora.ultimos(1).get(0).evento();
    }

    /** Busca en la hoja la fila cuya columna {@code col} tiene ese texto. */
    private static Row fila(Sheet hoja, int col, String texto) {
        for (Row r : hoja) {
            if (r.getCell(col) != null && r.getCell(col).getCellType() == CellType.STRING
                    && texto.equals(r.getCell(col).getStringCellValue())) {
                return r;
            }
        }
        throw new AssertionError("No está «" + texto + "» en " + hoja.getSheetName());
    }

    /** La celda de ese renglón bajo ese encabezado. */
    private static org.apache.poi.ss.usermodel.Cell columna(Row r, String encabezado) {
        for (org.apache.poi.ss.usermodel.Cell c : r.getSheet().getRow(0)) {
            if (encabezado.equals(c.getStringCellValue())) {
                return r.getCell(c.getColumnIndex());
            }
        }
        throw new AssertionError("No hay columna «" + encabezado + "»");
    }

    // ---------- Exportar ----------

    @Test
    void exportarProductosConNumerosRealesYTextoQueNuncaEsFormula() throws IOException {
        caja.productosJefe.crear(new com.pos.core.model.Inventario.DatosProducto(null, "=SUMA(A1)", null, null,
                com.pos.core.model.Unidad.PIEZA, 1000, 0, 0, false), 0);
        Path archivo = carpeta.resolve("productos.xlsx");
        assertEquals(4, caja.excel.exportarProductos(d(archivo)).registros());
        try (Workbook libro = WorkbookFactory.create(archivo.toFile())) {
            Sheet hoja = libro.getSheet("Productos");
            assertEquals("Código de barras", hoja.getRow(0).getCell(0).getStringCellValue());
            Row leche = fila(hoja, 1, "Leche entera 1 L");
            assertEquals(29.5, leche.getCell(4).getNumericCellValue(), 0.001, "El precio es número, no texto");
            assertEquals("Pieza", leche.getCell(3).getStringCellValue());
            assertEquals(CellType.STRING, fila(hoja, 1, "=SUMA(A1)").getCell(1).getCellType(), "Nunca una fórmula");
        }
        assertEquals(Evento.EXPORTACION_EXCEL, ultimoEvento());
        assertFalse(Files.list(carpeta).anyMatch(p -> p.getFileName().toString().endsWith(".tmp")), "Sin temporales");
    }

    @Test
    void exportarProductosVentasReporteYCortes() throws IOException {
        Sesion.iniciar(caja.ana, null);
        caja.abrirCaja(50_000);
        Ticket t = new Ticket();
        caja.ventas.agregar(t, caja.leche, 2000);
        caja.ventas.cobrar(t, List.of(new Pago(MetodoPago.EFECTIVO, 6_000, "")));
        Sesion.iniciar(caja.jefe, null);

        Path productos = carpeta.resolve("productos.xlsx");
        caja.excel.exportarProductos(d(productos));
        Path ventas = carpeta.resolve("ventas.xlsx");
        assertEquals(1, caja.excel.exportarVentas(caja.reportes.hoy(), d(ventas)).registros());
        Path reporte = carpeta.resolve("reporte.xlsx");
        caja.excel.exportarReporte(caja.reportes.generar(caja.reportes.hoy()), d(reporte));
        Path cortes = carpeta.resolve("cortes.xlsx");
        assertEquals(1, caja.excel.exportarCortes(caja.reportes.hoy(), d(cortes)).registros());

        try (Workbook libro = WorkbookFactory.create(productos.toFile())) {
            Row leche = fila(libro.getSheet("Productos"), 1, "Leche entera 1 L");
            assertEquals(18.0, columna(leche, "Existencia").getNumericCellValue(), 0.001);
            assertEquals(columna(leche, "Costo").getNumericCellValue() * 18, columna(leche, "Valor al costo").getNumericCellValue(),
                    0.001);
            assertTrue(libro.getSheet("Movimientos").getLastRowNum() >= 4, "Entradas iniciales y la venta");
        }
        try (Workbook libro = WorkbookFactory.create(ventas.toFile())) {
            Row ticket = libro.getSheet("Tickets").getRow(1);
            assertEquals(59.0, ticket.getCell(3).getNumericCellValue(), 0.001);
            assertEquals("Efectivo", ticket.getCell(5).getStringCellValue());
            assertEquals("Leche entera 1 L", libro.getSheet("Renglones").getRow(1).getCell(1).getStringCellValue());
        }
        try (Workbook libro = WorkbookFactory.create(reporte.toFile())) {
            assertEquals(59.0, fila(libro.getSheet("Resumen"), 0, "Vendido").getCell(1).getNumericCellValue(), 0.001);
            assertEquals(5, libro.getNumberOfSheets());
        }
        try (Workbook libro = WorkbookFactory.create(cortes.toFile())) {
            assertEquals("Abierto", libro.getSheet("Cortes").getRow(1).getCell(10).getStringCellValue());
        }
    }

    @Test
    void soloElJefeExportaEImporta() {
        Sesion.iniciar(caja.ana, null);
        assertThrows(ValidacionException.class, () -> caja.excel.exportarProductos(d(carpeta.resolve("x.xlsx"))));
        assertThrows(ValidacionException.class, () -> caja.importacion.plantilla(d(carpeta.resolve("p.xlsx"))));
    }

    // ---------- Importar ----------

    private Path archivo(String nombre, Object[]... renglones) throws IOException {
        Path p = carpeta.resolve(nombre);
        try (LibroExcel libro = new LibroExcel()) {
            libro.hoja("Inventario", ImportacionService.COLUMNAS.toArray(String[]::new));
            for (Object[] r : renglones) {
                libro.fila(r);
            }
            libro.guardar(p);
        }
        return p;
    }

    private Producto buscar(String nombre) {
        return caja.productosJefe.listar(new FiltroProductos(nombre, null, true, false)).stream()
                .filter(p -> p.nombre().equals(nombre)).findFirst().orElseThrow();
    }

    @Test
    void laVistaPreviaDiceQuePasaraConCadaRenglonSinGuardarNada() throws IOException {
        Path p = archivo("inventario.xlsx",
                new Object[] {7501000000011L, "Leche entera 1 L", null, "Pieza", "29.50", "15.00", null, "10", null},
                new Object[] {"7509999", "Café molido 250 g", "Abarrotes", "Pieza", "65", "42", "3", "12", "No"},
                new Object[] {"7509999", "Café molido 250 g", null, null, null, null, null, "6", null},
                new Object[] {null, "queso FRESCO", null, null, null, null, null, null, null},
                new Object[] {null, "Tequila", null, "Litro", "300", null, null, "2", "Sí"});
        long lecheAntes = caja.existencia(caja.leche);

        Analisis a = caja.importacion.analizar(p);

        assertEquals(List.of(Accion.ENTRADA, Accion.NUEVO, Accion.ENTRADA, Accion.SIN_CAMBIO, Accion.ERROR),
                a.renglones().stream().map(ImportacionService.Renglon::accion).toList());
        assertTrue(a.renglones().get(0).detalle().contains("queda en 30"), a.renglones().get(0).detalle());
        assertTrue(a.renglones().get(1).detalle().contains("Categoría nueva"), a.renglones().get(1).detalle());
        assertTrue(a.renglones().get(2).detalle().contains("queda en 18"), "Suma al producto del renglón anterior");
        assertTrue(a.renglones().get(4).detalle().contains("Pieza o Kg"), a.renglones().get(4).detalle());
        assertEquals(6, a.renglones().get(4).fila(), "Número de fila de Excel");
        assertFalse(a.sePuedeImportar(), "Hay un error");
        // Nada se guardó
        assertEquals(lecheAntes, caja.existencia(caja.leche));
        assertTrue(caja.productosJefe.listar(new FiltroProductos("Café", null, true, false)).isEmpty());
        assertTrue(caja.categorias.listar(true).stream().noneMatch(c -> c.nombre().equals("Abarrotes")));
        // Con un error, importar no guarda nada
        assertThrows(ValidacionException.class, () -> caja.importacion.importar(p, a));
        assertEquals(lecheAntes, caja.existencia(caja.leche));
    }

    @Test
    void importarEsTodoONadaYQuedaEnLaBitacora() throws IOException {
        Path p = archivo("bueno.xlsx", // el código de la leche, con un cero a la izquierda: es el mismo
                new Object[] {"07501000000011", "Leche entera 1 L", null, "Pieza", null, "15.00", null, 10L, null},
                new Object[] {null, "Frijol a granel", "Granos", "Kg", "36.00", "24.00", "2", "12.5", null});
        Analisis vista = caja.importacion.analizar(p);
        assertTrue(vista.sePuedeImportar());

        Analisis hecho = caja.importacion.importar(p, vista);

        assertEquals(1, hecho.cuantos(Accion.NUEVO));
        assertEquals(30_000, caja.existencia(caja.leche));
        assertEquals(1_500, buscar("Leche entera 1 L").costoCentavos(), "El costo de la entrada pasa a ser su costo");
        Producto frijol = buscar("Frijol a granel");
        assertEquals(12_500, frijol.existencia());
        assertEquals(com.pos.core.model.Unidad.KG, frijol.unidad());
        assertEquals(Evento.IMPORTACION_INVENTARIO, ultimoEvento());
    }

    @Test
    void siElArchivoCambioDespuesDeLaVistaPreviaHayQueVolverACargarlo() throws IOException {
        Path p = archivo("cambia.xlsx", new Object[] {null, "Leche entera 1 L", null, null, null, null, null, "1", null});
        Analisis vista = caja.importacion.analizar(p);
        archivo("cambia.xlsx", new Object[] {null, "Leche entera 1 L", null, null, null, null, null, "100", null});
        ValidacionException e = assertThrows(ValidacionException.class, () -> caja.importacion.importar(p, vista));
        assertTrue(e.getMessage().contains("cambió"), e.getMessage());
        assertEquals(20_000, caja.existencia(caja.leche));
    }

    @Test
    void elMismoArchivoSeReconoceAunqueCambieDeNombre() throws IOException {
        Path lunes = archivo("lunes.xlsx", new Object[] {null, "Leche entera 1 L", null, null, null, null, null, "10", null});
        Analisis primera = caja.importacion.analizar(lunes);
        assertNull(primera.repetido());
        caja.importacion.importar(lunes, primera);

        Path otraVez = Files.copy(lunes, carpeta.resolve("copia de lunes.xlsx"));
        Analisis segunda = caja.importacion.analizar(otraVez);
        assertTrue(segunda.repetido().matches("\\d{2}/\\d{2}/\\d{2} \\d{2}:\\d{2}"), segunda.repetido());
        assertTrue(segunda.duplicaria(), "Entrarían otras 10 piezas que no llegaron");
        // Si de verdad llegó lo mismo otra vez, se puede; otro archivo con lo mismo no se confunde
        caja.importacion.importar(otraVez, segunda);
        assertEquals(40_000, caja.existencia(caja.leche));
        Path martes = archivo("martes.xlsx", new Object[] {null, "Leche entera 1 L", null, null, null, null, null, "11", null});
        assertNull(caja.importacion.analizar(martes).repetido());
    }

    @Test
    void lasColumnasQueNoSonDeLaPlantillaSeDicen() throws IOException {
        // Lo que sale de «Exportar a Excel» trae «Existencia»: nadie debe creer que al importarlo se corrige
        Path exportado = carpeta.resolve("exportado.xlsx");
        caja.excel.exportarProductos(d(exportado));
        String aviso = caja.importacion.analizar(exportado).aviso();
        assertTrue(aviso.startsWith("No se importan las columnas ") && aviso.contains("«Existencia»")
                && aviso.endsWith("Lo que llegó se escribe en «Cantidad que entra»."), aviso);
        assertEquals("", caja.importacion.analizar(archivo("limpio.xlsx",
                new Object[] {null, "Leche entera 1 L", null, null, null, null, null, "1", null})).aviso());
    }

    @Test
    void unArchivoQueNoEsLaPlantillaSeExplica() throws IOException {
        Path otro = carpeta.resolve("otro.xlsx");
        try (LibroExcel libro = new LibroExcel()) {
            libro.hoja("Hoja1", "Artículo", "Piezas");
            libro.fila("Leche", 3L);
            libro.guardar(otro);
        }
        ValidacionException e = assertThrows(ValidacionException.class, () -> caja.importacion.analizar(otro));
        assertTrue(e.getMessage().contains("falta la columna «Nombre»"), e.getMessage());
        Path texto = carpeta.resolve("no-excel.xlsx");
        Files.writeString(texto, "esto no es un Excel");
        assertTrue(assertThrows(ValidacionException.class, () -> caja.importacion.analizar(texto)).getMessage()
                .contains("No se pudo leer como Excel"));
    }

    @Test
    void unaCeldaConErrorDeExcelEsErrorYNoUnVacio() throws IOException {
        Path p = carpeta.resolve("formula.xlsx");
        try (var libro = new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {
            var hoja = libro.createSheet("Inventario");
            var enc = hoja.createRow(0);
            for (int i = 0; i < ImportacionService.COLUMNAS.size(); i++) {
                enc.createCell(i).setCellValue(ImportacionService.COLUMNAS.get(i));
            }
            var r = hoja.createRow(1);
            r.createCell(1).setCellValue("Tequila");
            r.createCell(3).setCellValue("Pieza");
            r.createCell(4).setCellValue(300);
            r.createCell(8).setCellErrorValue(org.apache.poi.ss.usermodel.FormulaError.NA.getCode()); // «Alcohol» = #N/A
            try (var salida = Files.newOutputStream(p)) {
                libro.write(salida);
            }
        }
        ImportacionService.Renglon r = caja.importacion.analizar(p).renglones().get(0);
        assertEquals(Accion.ERROR, r.accion());
        assertTrue(r.detalle().contains("«Alcohol»"), r.detalle());
    }

    @Test
    void sinCodigoYConVariosProductosDelMismoNombreNoSeAdivina() throws IOException {
        caja.productosJefe.crear(new com.pos.core.model.Inventario.DatosProducto("7509876", "Leche entera 1 L", null, null,
                com.pos.core.model.Unidad.PIEZA, 3000, 0, 0, false), 0);
        Path p = archivo("repetido.xlsx", new Object[] {null, "leche entera 1 l", null, null, null, null, null, "5", null});
        ImportacionService.Renglon r = caja.importacion.analizar(p).renglones().get(0);
        assertEquals(Accion.ERROR, r.accion());
        assertTrue(r.detalle().contains("código de barras"), r.detalle());
    }

    @Test
    void siCambiaElDestinoDeUnaFilaDespuesDeLaVistaPreviaNoSeImporta() throws IOException {
        Path p = archivo("destino.xlsx", new Object[] {"7501888", "Galletas", null, "Pieza", "20", null, null, "5", null});
        Analisis vista = caja.importacion.analizar(p); // «Producto nuevo»
        assertEquals(Accion.NUEVO, vista.renglones().get(0).accion());
        // Otra ventana da de alta ese código antes de importar: ahora sería una entrada a otro producto
        caja.productosJefe.crear(new com.pos.core.model.Inventario.DatosProducto("7501888", "Galletas María", null, null,
                com.pos.core.model.Unidad.PIEZA, 2000, 0, 0, false), 0);
        ValidacionException e = assertThrows(ValidacionException.class, () -> caja.importacion.importar(p, vista));
        assertTrue(e.getMessage().contains("cambió desde la vista previa"), e.getMessage());
        assertEquals(0, buscar("Galletas María").existencia(), "No se sumó nada");
    }

    @Test
    void unaCategoriaCreadaEnUnRenglonQueFallaNoQuedaYElSiguienteLaCrea() throws IOException {
        Path p = archivo("categoria.xlsx",
                new Object[] {null, "Atún", "Enlatados", "Pieza", "precio-malo", null, null, "3", null},
                new Object[] {null, "Sardina", "Enlatados", "Pieza", "18.00", null, null, "4", null});
        Analisis a = caja.importacion.analizar(p);
        assertEquals(Accion.ERROR, a.renglones().get(0).accion());
        assertEquals(Accion.NUEVO, a.renglones().get(1).accion());
        assertTrue(a.renglones().get(1).detalle().contains("Categoría nueva «Enlatados»"), a.renglones().get(1).detalle());
    }

    @Test
    void masDeCincoMilRenglonesSeRechazan() throws IOException {
        Object[][] filas = new Object[ImportacionService.MAX_RENGLONES + 1][];
        for (int i = 0; i < filas.length; i++) {
            filas[i] = new Object[] {null, "Producto " + i, null, "Pieza", "10", null, null, "1", null};
        }
        Path p = archivo("enorme.xlsx", filas);
        assertTrue(assertThrows(ValidacionException.class, () -> caja.importacion.analizar(p)).getMessage()
                .contains("5000 renglones"));
    }

    @Test
    void agregarLaExtensionNuncaReemplazaUnArchivoQueNoSeEligio() throws IOException {
        Files.writeString(carpeta.resolve("ventas.xlsx"), "del jefe");
        com.pos.modulos.comun.Archivos.usar(new com.pos.modulos.comun.Archivos.Elector() {
            @Override
            public Path guardar(javafx.stage.Window v, String t, String s) {
                return carpeta.resolve("ventas"); // escribió el nombre sin extensión
            }

            @Override
            public Path abrir(javafx.stage.Window v, String t) {
                return null;
            }
        });
        try {
            var destino = com.pos.modulos.comun.Archivos.guardarExcel(null, "x", "x");
            assertFalse(destino.reemplazar(), "Ese nombre nadie lo confirmó");
            var hecha = caja.excel.exportarProductos(destino);
            assertEquals(carpeta.resolve("ventas (2).xlsx"), hecha.archivo());
            assertEquals("del jefe", Files.readString(carpeta.resolve("ventas.xlsx")), "El archivo del jefe sigue igual");
            assertTrue(hecha.constanciaCompleta());
        } finally {
            com.pos.modulos.comun.Archivos.usar(null);
        }
    }

    @Test
    void unTrabajoDeOtraSesionNoPublicaNada() {
        Path archivo = carpeta.resolve("ajeno.xlsx");
        ValidacionException e = assertThrows(ValidacionException.class, () ->
                Permisos.enSesion("sesion-anterior", () -> caja.excel.exportarProductos(d(archivo))));
        assertTrue(e.getMessage().contains("Se cerró la sesión"), e.getMessage());
        assertFalse(Files.exists(archivo), "Sin constancia no hay archivo");
        Path hecho = Permisos.enSesion(Sesion.id(), () -> caja.excel.exportarProductos(d(archivo))).archivo();
        assertEquals(archivo, hecho, "Con la suya, sí");
        assertTrue(Files.exists(archivo));
    }

    @Test
    void unaColumnaRepetidaSeRechaza() throws IOException {
        Path p = carpeta.resolve("doble.xlsx");
        try (LibroExcel libro = new LibroExcel()) {
            libro.hoja("Inventario", "Nombre", "Unidad", "Precio", "Alcohol", "alcohol");
            libro.fila("Tequila", "Pieza", "300", "Sí", "");
            libro.guardar(p);
        }
        assertTrue(assertThrows(ValidacionException.class, () -> caja.importacion.analizar(p)).getMessage()
                .contains("«Alcohol» aparece dos veces"));
    }

    @Test
    void siCambiaLaUnidadDelProductoDespuesDeLaVistaPreviaNoSeImporta() throws IOException {
        Producto nuevo = caja.productosJefe.crear(new com.pos.core.model.Inventario.DatosProducto("7502222", "Azúcar",
                null, null, com.pos.core.model.Unidad.PIEZA, 3000, 0, 0, false), 0);
        Path p = archivo("unidad.xlsx", new Object[] {"7502222", "Azúcar", null, null, null, null, null, "5", null});
        Analisis vista = caja.importacion.analizar(p); // 5 piezas
        caja.datos.bd.usar(c -> c.createStatement().executeUpdate("UPDATE productos SET unidad = 'KG' WHERE id = " + nuevo.id()));
        assertThrows(ValidacionException.class, () -> caja.importacion.importar(p, vista), "5 piezas no se vuelven 5 kg");
        assertEquals(0, buscar("Azúcar").existencia());
    }

    @Test
    void unCostoDeCeroNoPrometeCambiarElCosto() throws IOException {
        Path p = archivo("cero.xlsx", new Object[] {7501000000011L, "Leche entera 1 L", null, null, null, "0", null, "2", null});
        ImportacionService.Renglon r = caja.importacion.analizar(p).renglones().get(0);
        assertEquals(Accion.ENTRADA, r.accion());
        assertTrue(r.detalle().contains("se conserva el del producto ($14.75)"), r.detalle());
        assertFalse(r.detalle().contains("→ $0.00"), r.detalle());
    }

    @Test
    void unCodigoConCerosPorFormatoNoSeRecorta() throws IOException {
        caja.productosJefe.crear(new com.pos.core.model.Inventario.DatosProducto("00123", "Chicle", null, null,
                com.pos.core.model.Unidad.PIEZA, 100, 0, 0, false), 0);
        caja.productosJefe.crear(new com.pos.core.model.Inventario.DatosProducto("123", "Otro", null, null,
                com.pos.core.model.Unidad.PIEZA, 100, 0, 0, false), 0);
        Path p = carpeta.resolve("ceros.xlsx");
        try (var libro = new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {
            var hoja = libro.createSheet("Inventario");
            var enc = hoja.createRow(0);
            for (int i = 0; i < ImportacionService.COLUMNAS.size(); i++) {
                enc.createCell(i).setCellValue(ImportacionService.COLUMNAS.get(i));
            }
            var estilo = libro.createCellStyle();
            estilo.setDataFormat(libro.createDataFormat().getFormat("00000"));
            var r = hoja.createRow(1);
            var codigo = r.createCell(0);
            codigo.setCellValue(123); // Excel lo muestra como 00123
            codigo.setCellStyle(estilo);
            r.createCell(1).setCellValue("Chicle");
            r.createCell(7).setCellValue(10);
            try (var salida = Files.newOutputStream(p)) {
                libro.write(salida);
            }
        }
        ImportacionService.Renglon r = caja.importacion.analizar(p).renglones().get(0);
        assertEquals(Accion.ENTRADA, r.accion());
        assertEquals("Chicle", r.nombre(), "Va al 00123, no al 123");
        assertEquals("00123", r.codigo());
    }

    @Test
    void siOtraVentanaCambiaElCostoDespuesDeLaVistaPreviaNoSeImporta() throws IOException {
        Path p = archivo("costo.xlsx", new Object[] {7501000000011L, "Leche entera 1 L", null, null, null, "16.00", null, "2", null});
        Analisis vista = caja.importacion.analizar(p); // $14.75 → $16.00
        caja.inventario.entrada(caja.leche.id(), com.pos.core.model.Unidad.PIEZA, 1000, 1_800L, null, "otra ventana");
        assertThrows(ValidacionException.class, () -> caja.importacion.importar(p, vista), "El costo previo ya no es el revisado");
        assertEquals(1_800, buscar("Leche entera 1 L").costoCentavos());
    }

    @Test
    void unNombreLibreAlElegirNoReemplazaSiAparecioAntesDeGuardar() throws IOException {
        Path elegido = carpeta.resolve("cortes.xlsx");
        com.pos.modulos.comun.Archivos.usar(new com.pos.modulos.comun.Archivos.Elector() {
            @Override
            public Path guardar(javafx.stage.Window v, String t, String s) {
                return elegido;
            }

            @Override
            public Path abrir(javafx.stage.Window v, String t) {
                return null;
            }
        });
        try {
            var destino = com.pos.modulos.comun.Archivos.guardarExcel(null, "x", "x");
            assertFalse(destino.reemplazar(), "Estaba libre: nadie confirmó reemplazar");
            Files.writeString(elegido, "otra exportación llegó antes");
            assertEquals(carpeta.resolve("cortes (2).xlsx"), caja.excel.exportarProductos(destino).archivo());
            assertEquals("otra exportación llegó antes", Files.readString(elegido));
        } finally {
            com.pos.modulos.comun.Archivos.usar(null);
        }
    }

    @Test
    void elPasoFinalSoloOcurreConLaMismaSesion() throws IOException {
        boolean[] hecho = {false};
        assertFalse(Sesion.siSigueVigente("otra", () -> hecho[0] = true));
        assertFalse(hecho[0]);
        assertTrue(Sesion.siSigueVigente(Sesion.id(), () -> hecho[0] = true));
        assertTrue(hecho[0]);
    }

    @Test
    void okzoNuncaSobrescribeAunqueElArchivoYaExistieraAlElegirlo() throws IOException {
        Path elegido = carpeta.resolve("productos.xlsx");
        Files.writeString(elegido, "libro anterior del jefe");
        com.pos.modulos.comun.Archivos.usar(new com.pos.modulos.comun.Archivos.Elector() {
            @Override
            public Path guardar(javafx.stage.Window v, String t, String s) {
                return elegido;
            }

            @Override
            public Path abrir(javafx.stage.Window v, String t) {
                return null;
            }
        });
        try {
            var hecha = caja.excel.exportarProductos(com.pos.modulos.comun.Archivos.guardarExcel(null, "x", "x"));
            assertEquals(carpeta.resolve("productos (2).xlsx"), hecha.archivo());
            assertEquals("libro anterior del jefe", Files.readString(elegido));
        } finally {
            com.pos.modulos.comun.Archivos.usar(null);
        }
    }

    private Path codigoNumerico(String nombreArchivo, java.util.function.Consumer<org.apache.poi.ss.usermodel.Cell> llenar,
                                String nombre) throws IOException {
        Path p = carpeta.resolve(nombreArchivo);
        try (var libro = new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {
            var hoja = libro.createSheet("Inventario");
            var enc = hoja.createRow(0);
            for (int i = 0; i < ImportacionService.COLUMNAS.size(); i++) {
                enc.createCell(i).setCellValue(ImportacionService.COLUMNAS.get(i));
            }
            var estilo = libro.createCellStyle();
            estilo.setDataFormat(libro.createDataFormat().getFormat("00000"));
            var r = hoja.createRow(1);
            var codigo = r.createCell(0);
            llenar.accept(codigo);
            codigo.setCellStyle(estilo);
            r.createCell(1).setCellValue(nombre);
            r.createCell(7).setCellValue(10);
            libro.getCreationHelper().createFormulaEvaluator().evaluateAll(); // guarda el resultado de las fórmulas
            try (var salida = Files.newOutputStream(p)) {
                libro.write(salida);
            }
        }
        return p;
    }

    @Test
    void unCodigoDeFormulaConFormatoYUnoDePurosCerosSeRespetan() throws IOException {
        caja.productosJefe.crear(new com.pos.core.model.Inventario.DatosProducto("00123", "Chicle", null, null,
                com.pos.core.model.Unidad.PIEZA, 100, 0, 0, false), 0);
        caja.productosJefe.crear(new com.pos.core.model.Inventario.DatosProducto("00000", "Bolsa", null, null,
                com.pos.core.model.Unidad.PIEZA, 100, 0, 0, false), 0);
        ImportacionService.Renglon formula = caja.importacion.analizar(
                codigoNumerico("formula-codigo.xlsx", c -> c.setCellFormula("100+23"), "Chicle")).renglones().get(0);
        assertEquals("00123", formula.codigo());
        assertEquals("Chicle", formula.nombre());
        ImportacionService.Renglon ceros = caja.importacion.analizar(
                codigoNumerico("ceros-puros.xlsx", c -> c.setCellValue(0), "Bolsa")).renglones().get(0);
        assertEquals("00000", ceros.codigo());
        assertEquals(Accion.ENTRADA, ceros.accion());
    }

    @Test
    void laPlantillaSeLeeDeVuelta() throws IOException {
        Path p = carpeta.resolve("plantilla.xlsx");
        caja.importacion.plantilla(d(p));
        try (Workbook libro = WorkbookFactory.create(p.toFile())) {
            assertEquals("Nombre", libro.getSheet("Inventario").getRow(0).getCell(1).getStringCellValue());
            assertTrue(libro.getSheet("Instrucciones").getLastRowNum() >= 9);
        }
        // La plantilla vacía no trae productos: se explica
        assertTrue(assertThrows(ValidacionException.class, () -> caja.importacion.analizar(p)).getMessage()
                .contains("no trae renglones"));
    }
}
